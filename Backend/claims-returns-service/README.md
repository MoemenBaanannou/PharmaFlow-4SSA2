# Claims & Returns Service (PharmaFlow)

Microservice that handles **pharmacy claims after a delivery** (damaged, missing, wrong product, near expiry,
lot recall) and everything that follows: supplier review, dispute, admin arbitration, **credit notes**,
**replacement orders** and **physical returns**.

| | |
|---|---|
| Port | `8087` (`spring.application.name=claims-returns-service`) |
| Gateway prefix | `/api/claims/**` |
| Database | PostgreSQL `claims_db` (default profile), H2 in memory (`local` profile) |
| Stack | Spring Boot 4.2, Spring Cloud 2026.0 (OpenFeign, Eureka, Resilience4j), Spring AMQP, JPA, Java 17 |

The two things this service is built to show:

1. **Business logic**: a state machine, 15+ named business rules, automatic decisions and schedulers.
2. **Synchronous calls with OpenFeign**: 4 clients, error decoding, timeouts, circuit breakers, retries,
   fallbacks, JWT forwarding, an idempotent POST, all tested with WireMock.

---

## 1. Run it

### Local profile (no other service needed)

Uses H2, no Eureka, no RabbitMQ (events are logged), no Keycloak (the caller is given by headers).
The other services are simulated by the WireMock stub in `stubs/` (one pharmacy, one supplier,
one delivered order with 2 lines, 2 lots).

```bash
# 1. Start the stub on :8089 (WireMock standalone jar: https://wiremock.org/docs/download-and-installation/)
java -jar wiremock-standalone-3.13.1.jar --port 8089 --root-dir stubs
#    or with Docker:  docker compose up -d wiremock

# 2. Start the service (from Backend/claims-returns-service)
./mvnw spring-boot:run -Dspring-boot.run.profiles=local
```

Then run [`http/claims-scenario.http`](http/claims-scenario.http) top to bottom (IntelliJ HTTP client):
create → lines → submit → supplier partial decision → contest → admin arbitration → return hand-over →
supplier reception → credit issued → `CLOTUREE`.

Caller headers in the local profile:

| Header | Example |
|---|---|
| `X-User-Role` | `PHARMACIEN`, `FOURNISSEUR` or `ADMIN` (required) |
| `X-User-Id` | `pharmacien-1` |
| `X-Pharmacie-Id` | `aaaaaaaa-0000-0000-0000-000000000001` (pharmacist) |
| `X-Fournisseur-Id` | `bbbbbbbb-0000-0000-0000-000000000001` (supplier) |

### Full profile (PostgreSQL + RabbitMQ + Eureka)

```bash
docker compose up -d                 # claims-postgres, rabbitmq, wiremock
# start eureka-server first (Backend/eureka-server), then:
./mvnw spring-boot:run
```

While the teammates' services are not ready, point the Feign clients at the stub instead of Eureka:

```bash
CLIENTS_ORDER_URL=http://localhost:8089 CLIENTS_DELIVERY_URL=http://localhost:8089 \
CLIENTS_INVENTORY_URL=http://localhost:8089 CLIENTS_SUPPLIER_URL=http://localhost:8089 ./mvnw spring-boot:run
```

Environment variables: `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `RABBITMQ_HOST`, `EUREKA_SERVER_URL`,
`CLAIMS_SECURITY_ENABLED`, `KEYCLOAK_ISSUER`.

### Tests

```bash
./mvnw test      # 95 tests: unit (Mockito), Feign + WireMock, end-to-end MockMvc, security
```

---

## 2. Claim state machine

Defined in one place: `StatutReclamation.transitionsAutorisees()`. Any other transition throws
`TransitionIllegaleException` → **HTTP 409**. Every transition writes a `HistoriqueStatut` row
(author = role:userId from the JWT/headers, or `SYSTEME`).

```mermaid
stateDiagram-v2
    [*] --> BROUILLON : create (pharmacy)
    BROUILLON --> SOUMISE : submit
    BROUILLON --> ANNULEE : cancel
    SOUMISE --> ANNULEE : cancel (before the supplier starts)
    SOUMISE --> EN_COURS : supplier takes over
    SOUMISE --> ACCEPTEE : every line auto-accepted
    SOUMISE --> EN_LITIGE : supplier did not answer in time (scheduler)
    EN_COURS --> EN_LITIGE : supplier did not answer in time (scheduler)
    EN_COURS --> ACCEPTEE : supplier decision
    EN_COURS --> PARTIELLEMENT_ACCEPTEE : supplier decision
    EN_COURS --> REFUSEE : supplier decision
    PARTIELLEMENT_ACCEPTEE --> EN_LITIGE : pharmacy contests (once, within 3 days)
    REFUSEE --> EN_LITIGE : pharmacy contests (once, within 3 days)
    EN_LITIGE --> ACCEPTEE : admin decision (final)
    EN_LITIGE --> PARTIELLEMENT_ACCEPTEE : admin decision (final)
    EN_LITIGE --> REFUSEE : admin decision (final)
    ACCEPTEE --> CLOTUREE : all outcomes finished
    PARTIELLEMENT_ACCEPTEE --> CLOTUREE : all outcomes finished
    REFUSEE --> CLOTUREE : decision final, nothing to execute
    CLOTUREE --> [*]
    ANNULEE --> [*]
```

**When does a decision become final?** Immediately for `ACCEPTEE` (nothing to contest) and for any admin
decision; for a supplier `PARTIELLEMENT_ACCEPTEE`/`REFUSEE`, when the 3-day contest window ends without a
contest (scheduler). Only then are the outcomes (credits, return, replacement) executed, so the pharmacy can
still change a line's outcome until that moment.

Return authorization life cycle: `RETOUR_ACCEPTE → REMIS_AU_LIVREUR → RECU_FOURNISSEUR → VERIFIE_CONFORME | VERIFIE_NON_CONFORME`,
or `DETRUIT` when every line was destroyed on site.

---

## 3. Business rules

| # | Rule | Where |
|---|---|---|
| UC1 | Only a `PHARMACIEN`, only for an order of **its** pharmacy (else 403) | `ReclamationService.creer` |
| UC1 | The order must exist (Order 404 → our 404) and be **received** (`LIVREE`, else 409 "cannot claim before reception") | idem |
| UC1 | **One open claim per order** (open = not `CLOTUREE`/`ANNULEE`; a non-final `REFUSEE` is still open) | idem |
| UC2 | Lines only in `BROUILLON`; the line must reference a line of the order; `medicamentId` and `prixUnitaire` are **copied from Order**, never typed | `ajouterLigne` |
| UC2 | **Quantity cap**: sum claimed on an order line over all non-cancelled claims ≤ ordered quantity | `verifierPlafondQuantite` |
| UC2 | The lot must exist in Inventory; its expiry date is stored | `ajouterLigne` |
| UC3 | At least one line; **deadline** 7 days after reception, except when every line is `RAPPEL_LOT` | `verifierDelaiReclamation` |
| UC3 | Supplier must be active (`statut=ACTIF`); supplier answer deadline = now + 48 h | `soumettre` |
| UC3 | **Auto-acceptance**: `RAPPEL_LOT` always; `PEREMPTION_PROCHE` if the lot expired < 3 months after reception. All auto → `ACCEPTEE` | `estAcceptableAutomatiquement` |
| UC4 | Supplier acts only on claims of **its** `fournisseurId`; per line: accepted / partial (`0 < qa < claimed`) / refused (reason mandatory); global status computed from the lines | `DecisionService` |
| UC5 | `SOUMISE`/`EN_COURS` past the supplier deadline → `EN_LITIGE` ("Supplier did not answer in time") | scheduler |
| UC6 | Contest only from `REFUSEE`/`PARTIELLEMENT_ACCEPTEE`, **once**, within **3 days**, reason mandatory | `contester` |
| UC7 | Admin decides from `EN_LITIGE`, justification mandatory, decision **final** | `arbitrer` |
| UC8 | Default outcome by type (below); a missing product cannot have a return outcome | `TypeLigne` |
| UC8 | **Credit** = accepted quantity × order price; with a return it stays `EN_ATTENTE` until the supplier counts the goods | `IssueService` |
| UC8 | **Replacement**: Feign POST to Order, `reclamationId` = idempotency key. Order down → stays `EN_ATTENTE`, retried by a scheduler (max 10, then `ECHEC_DEFINITIF` + admin event). Order 409 (no stock) → `ECHEC_DEFINITIF` and the line switches to a credit note | `tenterRemplacement` |
| UC9 | One **return authorization** per claim; mode `ECHANGE_AVEC_REMPLACEMENT` if a replacement is coming, else `ENLEVEMENT_PROCHAINE_LIVRAISON` | `creerAutorisationRetour` |
| UC9 | Supplier reception: each line counted, ≤ authorized; **credit only for the received quantity**; conforme / non conforme | `RetourService.receptionner` |
| UC9 | Destruction on site only for `PEREMPTION_PROCHE`/`RAPPEL_LOT`, with a certificate reference; full credit | `detruire` |
| UC9 | Hand-over deadline 15 days; overdue returns flagged once (admin event) | scheduler |
| UC10 | Claim → `CLOTUREE` automatically when every accepted line is finished (credit `EMIS`, replacement `CREEE`, return verified/destroyed); closed claims are read-only | `ClotureService` |
| UC11 | Listing filtered by role: pharmacy = own, supplier = its claims (no drafts), admin = all | `ReclamationQueryService` |

| Type | Default outcome |
|---|---|
| ENDOMMAGE | RETOUR_REMPLACEMENT |
| MANQUANT | REMPLACEMENT (AVOIR allowed) |
| ERREUR_PRODUIT | RETOUR_REMPLACEMENT |
| PEREMPTION_PROCHE | AVOIR |
| RAPPEL_LOT | RETOUR_AVOIR |

All delays are in `application.properties` (`claims.*`, bound to `ClaimsProperties`).

---

## 4. REST API (everything under `/api/claims`)

| Method | Path | Who | Purpose |
|---|---|---|---|
| POST | `/api/claims` | pharmacy | create (`BROUILLON`) |
| POST | `/api/claims/{id}/lignes` | pharmacy | add a line |
| DELETE | `/api/claims/{id}/lignes/{ligneId}` | pharmacy | remove a line |
| PUT | `/api/claims/{id}/lignes/{ligneId}/issue` | pharmacy | change the outcome (before execution) |
| POST | `/api/claims/{id}/soumettre` | pharmacy | submit |
| POST | `/api/claims/{id}/annuler` | pharmacy | cancel |
| POST | `/api/claims/{id}/prise-en-charge` | supplier | take over |
| POST | `/api/claims/{id}/decision` | supplier | decide per line |
| POST | `/api/claims/{id}/contester` | pharmacy | contest |
| POST | `/api/claims/{id}/arbitrer` | admin | final decision |
| GET | `/api/claims?statut=&type=&page=&size=` | all | paginated list (filtered by role) |
| GET | `/api/claims/{id}` | all | detail: lines, history, decisions, return, credits, replacement |
| POST | `/api/claims/returns/{id}/remise` | pharmacy | goods handed to the driver |
| POST | `/api/claims/returns/{id}/reception` | supplier | goods counted (per line) |
| POST | `/api/claims/returns/{id}/destruction` | pharmacy | one line destroyed on site |
| GET | `/api/claims/credits?pharmacieId=` | all | credit notes |

Errors are RFC 7807 `ProblemDetail`: **400** validation, **403** not your resource / wrong role,
**404** not found (here or in a remote service), **409** illegal transition or business rule,
**503** a dependency is unavailable (never silently skipped).

---

## 5. OpenFeign and resilience

```
ReclamationService ──> OrderGateway ──(@Retry GET, @CircuitBreaker)──> OrderClient (Feign) ──> order-service
                       DeliveryGateway / InventoryGateway / SupplierGateway  (same pattern)
```

- **Clients** (`client/`): one interface per service, own DTOs in `client/dto`. `url = "${clients.x.url:}"`:
  empty → Eureka (`lb://`), set → direct call (stub).
- **`RemoteErrorDecoder`**: 404 → `CommandeIntrouvable` / `LivraisonIntrouvable` / `LotIntrouvable` /
  `FournisseurIntrouvable` (→ 404), 409 → `ConflitDistantException` (→ 409), 5xx → `ServiceIndisponibleException` (→ 503).
- **Timeouts** per client (`spring.cloud.openfeign.client.config.<service>.*-timeout`).
- **Gateways** (`*Gateway`): `@CircuitBreaker` on every call; `@Retry` (3 attempts) on GETs only. 404/409 are
  business answers: ignored by the circuit breaker, never retried. Fallback for GETs = 503
  "service X unavailable, try again later". Fallback for the replacement POST = "pending", retried by the scheduler.
- **`JwtForwardingInterceptor`**: forwards the caller's `Authorization` header.
- Feign logging `BASIC`; circuit breaker states at `/actuator/circuitbreakers`.

**Why Resilience4j with Boot 4.2:** Spring Cloud 2026.0.0 ships `spring-cloud-starter-circuitbreaker-resilience4j`
5.1.0 on `resilience4j-spring-boot4` 2.4.0, so the annotation-based circuit breaker/retry is fully supported.

**Requirement for Order (Aziz):** `POST /api/orders/replacement` must be **idempotent on `reclamationId`**:
called twice with the same `reclamationId`, it must return the order created the first time (201) instead
of creating a second one. Our retry scheduler relies on it. See [CONTRACTS.md](CONTRACTS.md).

---

## 6. Events (RabbitMQ, topic exchange `pharmaflow.events`)

Published **after commit** (`@TransactionalEventListener(AFTER_COMMIT)`), in an envelope matching the
Notification service's `EvenementTraite`:

```json
{ "eventId": "uuid", "eventType": "RetourAccepte", "producteur": "claims-returns-service",
  "schemaVersion": 1, "occurredAt": "2026-03-10T10:00:00Z", "payload": { ... } }
```

| Routing key | Event | Typical consumer |
|---|---|---|
| `claims.reclamation.soumise` | ReclamationSoumise | notification (supplier) |
| `claims.reclamation.traitee` | ReclamationTraitee | notification (pharmacy) |
| `claims.reclamation.en-litige` | ReclamationEnLitige | notification (admin) |
| `claims.reclamation.cloturee` | ReclamationCloturee | notification |
| `claims.retour.accepte` | RetourAccepte | inventory (quarantine) |
| `claims.retour.expedie` | RetourExpedie | inventory (remove from stock) |
| `claims.remplacement.echec` | RemplacementEchec | notification (admin alert) |
| `claims.retour.en-retard` | RetourEnRetard | notification (admin alert) |

Consumed: `delivery.livraison.receptionnee` (queue `claims.livraison-receptionnee`): if the delivered order is one
of our replacement orders, its delivery date is recorded. In the `local` profile events are only logged.

---

## 7. Security

Keycloak is not wired in PharmaFlow yet, so security sits behind `claims.security.enabled` (default `false`):

- `false`: open API, the caller comes from the `X-User-*` headers (local/dev).
- `true`: OAuth2 resource server (Keycloak JWT, `KEYCLOAK_ISSUER`). Roles come from `realm_access.roles`, and the
  pharmacy/supplier ids from the claims `pharmacie_id`/`fournisseur_id` (configurable).

In both modes, **business authorization is checked inside the service** (`AccessGuard`): a pharmacy only touches
its own claims, a supplier only those of its `fournisseurId`, only an admin arbitrates.

---

## 8. Alignment with the class diagram

- All ids are UUIDs, like the other services (Delivery's ids are Strings).
- `AutorisationRetour` + `LigneRetour` from the diagram are the return model: one authorization per claim,
  one line per returned claim line. Delivery can reference it through `autorisationRetourIdExterne`.
- `DecisionReclamation` records every decision (supplier, admin, automatic) with `decideurKeycloakId`.
- `Justificatif` (file upload) is **not** implemented: a claim carries a `preuveUrl` (photo link) instead.
