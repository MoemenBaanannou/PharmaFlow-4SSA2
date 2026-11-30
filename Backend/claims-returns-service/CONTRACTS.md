# Contracts with the other PharmaFlow services

These are the endpoints and events the **Claims & Returns service** relies on. None of these endpoints
exists yet in the repo, so they are **proposals**: paths follow each service's gateway prefix, and field
names follow the class diagrams in `Documentation/Diagrams`. Please tell me if you name or shape
something differently and I will adapt my Feign client.

General rules for all synchronous calls:

- Called through Eureka by service name (OpenFeign), with the caller's `Authorization: Bearer <JWT>` forwarded.
- JSON, ids as **UUID strings** (Delivery: String ids), dates ISO-8601 (`2026-03-10T10:00:00`, `2026-03-10`).
- Unknown extra fields in your responses are fine (ignored).
- Error codes I handle: **404** = resource does not exist (shown as 404 to my caller), **409** = business
  conflict, **5xx / timeout** = you are down → my API answers 503 and my circuit breaker opens.
  Please do not answer 500 for "not found".

---

## Aziz — Order Service (`order-service`)

### 1. Get an order — `GET /api/orders/{id}`

Used to check that the claimed order belongs to the pharmacy and to copy each line's medicine and agreed price.

```json
200
{
  "id": "cccccccc-0000-0000-0000-000000000001",
  "pharmacieIdExterne": "aaaaaaaa-0000-0000-0000-000000000001",
  "fournisseurIdExterne": "bbbbbbbb-0000-0000-0000-000000000001",
  "statut": "LIVREE",
  "dateCreation": "2026-03-06T09:00:00",
  "lignes": [
    {
      "id": "dddddddd-0000-0000-0000-000000000001",
      "medicamentIdExterne": "11111111-aaaa-0000-0000-000000000001",
      "designationSnapshot": "Doliprane 1000mg, box of 8",
      "quantiteCommandee": 20,
      "prixUnitaireConvenu": 4.200
    }
  ]
}
```

| Status | Meaning for me |
|---|---|
| 200 | ok |
| 404 | order does not exist → claim refused (404) |
| 5xx / timeout (5 s) | retried 3 times, then 503 |

### 2. Create a replacement order — `POST /api/orders/replacement`

Called when a claim line is accepted with a replacement outcome.

```json
Request
{
  "reclamationId": "7f0c...-uuid",
  "pharmacieId": "aaaaaaaa-0000-0000-0000-000000000001",
  "fournisseurId": "bbbbbbbb-0000-0000-0000-000000000001",
  "lignes": [ { "medicamentId": "11111111-aaaa-0000-0000-000000000002", "quantite": 2 } ]
}

201 Created
{ "commandeId": "eeeeeeee-0000-0000-0000-000000000001", "statut": "CREEE" }
```

**Requirement: idempotency on `reclamationId`.** If I call twice with the same `reclamationId` (after a
timeout, for example), you must return the order created the first time (201, same `commandeId`) and not
create a second one. My scheduler retries this call up to 10 times while you are down.

| Status | Meaning for me |
|---|---|
| 201 | replacement order created (or already existing) |
| 409 | the supplier has no stock → I mark the replacement as failed and give a credit note instead |
| 5xx / timeout | kept "pending", retried every 2 minutes (not retried immediately: it is a POST) |

---

## Rayen M. — Delivery Service (`delivery-service`)

### 1. Delivery of an order — `GET /api/deliveries/order/{orderId}`

Used to check that the order was received before a claim, and to start the 7-day claim deadline.

```json
200
{
  "id": "LIV-2026-0042",
  "commandeIdExterne": "cccccccc-0000-0000-0000-000000000001",
  "statut": "LIVREE",
  "dateReception": "2026-03-09T14:30:00"
}
```

`statut` must be `LIVREE` and `dateReception` filled once the pharmacy received the goods; any other status
means "not received yet" (my API answers 409).

| Status | Meaning for me |
|---|---|
| 200 | ok |
| 404 | no delivery for this order → 404 |
| 5xx / timeout (3 s) | retried 3 times, then 503 |

### 2. Event I consume — `LivraisonReceptionnee`

Exchange `pharmaflow.events`, routing key **`delivery.livraison.receptionnee`**:

```json
{ "eventId": "uuid", "occurredAt": "2026-03-12T10:00:00Z",
  "livraisonId": "LIV-2026-0050", "commandeId": "eeeeeeee-0000-0000-0000-000000000001",
  "dateReception": "2026-03-12T09:55:00" }
```

If `commandeId` is one of my replacement orders, I record its delivery (idempotent: duplicates are ignored).

### 3. Return pickups (events you may consume)

`claims.retour.accepte` gives the return authorization (`autorisationRetourId`, reference `RET-yyyy-nnnn`,
mode, deadline, lines). If you plan the pickup, your `Livraison.autorisationRetourIdExterne` should hold this id.
`ECHANGE_AVEC_REMPLACEMENT` means the driver brings the replacement and takes the bad boxes back on the same trip.

---

## Moemen — Inventory Service (`inventory-service`)

### 1. Lot details — `GET /api/inventory/lots/{lotNumber}`

Used when a claim line is added: the lot must exist, and its expiry date drives the "near expiry" rule.

```json
200
{
  "id": "22222222-bbbb-0000-0000-000000000001",
  "numeroLot": "LOT-DOL-01",
  "dateExpiration": "2027-03-10",
  "quantitePhysique": 120,
  "statut": "DISPONIBLE"
}
```

| Status | Meaning for me |
|---|---|
| 200 | ok |
| 404 | unknown lot → 404 |
| 5xx / timeout (3 s) | retried 3 times, then 503 |

### 2. Events you should consume (stock movements)

| Routing key | What to do |
|---|---|
| `claims.retour.accepte` | put `quantite` of each line's lot **in quarantine** (still on the shelf, not sellable) |
| `claims.retour.expedie` | remove those quantities from the pharmacy stock (handed to the driver) |

Payload of both (inside the envelope described below):

```json
{ "autorisationRetourId": "uuid", "reference": "RET-2026-0001", "reclamationId": "uuid",
  "pharmacieId": "uuid",
  "lignes": [ { "ligneRetourId": "uuid", "medicamentId": "uuid", "numeroLot": "LOT-DOL-01", "quantite": 5 } ] }
```

Use `eventId` as your idempotency key (your `MouvementStock.cleIdempotence`).

---

## Rayen K. — Supplier Service (`supplier-service`)

### 1. Supplier verification — `GET /api/suppliers/{id}/verification`

Used when a claim is submitted: a claim cannot be sent to an inactive supplier.

```json
200
{ "id": "bbbbbbbb-0000-0000-0000-000000000001", "nom": "MedSupply Tunisie", "statut": "ACTIF" }
```

Only `statut = "ACTIF"` is accepted; any other value → 409.

| Status | Meaning for me |
|---|---|
| 200 | ok |
| 404 | unknown supplier → 404 |
| 5xx / timeout (3 s) | retried 3 times, then 503 |

### 2. Supplier accounts

The supplier users who answer claims need a `fournisseur_id` claim (their supplier UUID) in their Keycloak
token, and the realm role `FOURNISSEUR`.

---

## Events I publish (everyone, Notification service)

Exchange **`pharmaflow.events`** (topic, durable). Every message is an envelope:

```json
{
  "eventId": "5b1d...-uuid",
  "eventType": "ReclamationSoumise",
  "producteur": "claims-returns-service",
  "schemaVersion": 1,
  "occurredAt": "2026-03-10T10:00:00Z",
  "payload": { "reclamationId": "uuid", "reference": "REC-2026-0001", "...": "..." }
}
```

| Routing key | eventType | Payload fields |
|---|---|---|
| `claims.reclamation.soumise` | ReclamationSoumise | reclamationId, reference, commandeId, pharmacieId, fournisseurId |
| `claims.reclamation.traitee` | ReclamationTraitee | reclamationId, reference, pharmacieId, fournisseurId, statut, decisionAdmin |
| `claims.reclamation.en-litige` | ReclamationEnLitige | reclamationId, reference, pharmacieId, fournisseurId, motif |
| `claims.reclamation.cloturee` | ReclamationCloturee | reclamationId, reference, pharmacieId, fournisseurId |
| `claims.retour.accepte` | RetourAccepte | autorisationRetourId, reference, reclamationId, pharmacieId, modeRetour, dateLimite, lignes[] |
| `claims.retour.expedie` | RetourExpedie | autorisationRetourId, reference, reclamationId, pharmacieId, lignes[] |
| `claims.remplacement.echec` | RemplacementEchec | reclamationId, reference, nombreTentatives, raison |
| `claims.retour.en-retard` | RetourEnRetard | autorisationRetourId, reference, reclamationId, pharmacieId, dateLimite |

Events are sent only after my database transaction commits. Consumers should store `eventId` to ignore
duplicates (at-least-once delivery).
