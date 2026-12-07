# Keycloak (shared by all PharmaFlow services)

One Keycloak, one realm `pharmaflow`, used by every microservice, the Gateway and the Angular app.
Local development only: the passwords below are test values.

> Keycloak runs in Docker with its own Java (21). It does **not** change the project's Java version:
> every PharmaFlow service stays on **Java 17**.

## Start

```bash
cd Backend/keycloak
docker compose up -d
```

- Admin console: <http://localhost:8180> (bootstrap admin `admin` / `admin`)
- Issuer: `http://localhost:8180/realms/pharmaflow`
- Discovery: <http://localhost:8180/realms/pharmaflow/.well-known/openid-configuration>

The realm is imported from `realm/pharmaflow-realm.json` on the **first** start only. After editing that file:
`docker compose down -v && docker compose up -d`. If you change the realm from the admin console, export it
again so the team gets the change (Realm settings → Action → Partial export, or `kc.sh export`).

## What the realm contains

**Realm roles** (in the token under `realm_access.roles`):
`PHARMACIEN`, `FOURNISSEUR`, `LIVREUR`, `ADMIN`, `ORGANISATEUR`, `PARTICIPANT`.

**Token claims** added to every token (user attributes, editable by an admin only):

| Claim | Meaning |
|---|---|
| `sub` | Keycloak user id, store it as `keycloakUserId` |
| `pharmacie_id` | UUID of the pharmacy the user works for (pharmacists) |
| `fournisseur_id` | UUID of the supplier the user works for (suppliers) |

**Clients**

| Client | Type | Use |
|---|---|---|
| `pharmaflow-frontend` | public, Authorization Code + PKCE | Angular (`http://localhost:4200`) |
| `pharmaflow-dev` | public, password grant | get a token by hand (Postman, `.http` files, curl). Dev only |

**Test users** (password `pharmaflow` for all):

| User | `sub` (keycloakUserId) | Role | Attribute |
|---|---|---|---|
| `pharmacien1` | `eeeeeeee-0000-0000-0000-000000000001` | PHARMACIEN | `pharmacie_id` = `aaaaaaaa-0000-0000-0000-000000000001` |
| `pharmacien2` | `eeeeeeee-0000-0000-0000-000000000002` | PHARMACIEN | `pharmacie_id` = `aaaaaaaa-0000-0000-0000-000000000002` (other pharmacy, to test 403) |
| `fournisseur1` | `eeeeeeee-0000-0000-0000-000000000003` | FOURNISSEUR | `fournisseur_id` = `bbbbbbbb-0000-0000-0000-000000000001` |
| `livreur1` | `eeeeeeee-0000-0000-0000-000000000004` | LIVREUR | |
| `admin1` | `eeeeeeee-0000-0000-0000-000000000005` | ADMIN | |
| `organisateur1` | `eeeeeeee-0000-0000-0000-000000000006` | ORGANISATEUR | |
| `participant1` | `eeeeeeee-0000-0000-0000-000000000007` | PARTICIPANT | |

The user ids are fixed in the realm file, so a user's `sub` is the same on every machine: use them in your
test data (for example `Livreur.keycloakUserId`). The pharmacy and supplier ids match the WireMock stubs of
claims-returns-service.

## Rules for the team

- There is **one** realm file: `realm/pharmaflow-realm.json`. Do not create another realm or another Keycloak.
- Need a new role, user or claim? Ask for it and change this file through a pull request, so everyone gets it.
- A change made only in the admin console stays on your machine.

## Get a token

```bash
curl -s -X POST http://localhost:8180/realms/pharmaflow/protocol/openid-connect/token \
  -d grant_type=password -d client_id=pharmaflow-dev -d username=pharmacien1 -d password=pharmaflow
```

Or run `keycloak-tokens.http` in IntelliJ: it stores `token_pharmacien`, `token_fournisseur` and `token_admin`.

## Secure your service (each member)

`pom.xml`:

```xml
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-oauth2-resource-server</artifactId>
</dependency>
```

`application.properties`:

```properties
spring.security.oauth2.resourceserver.jwt.issuer-uri=${KEYCLOAK_ISSUER:http://localhost:8180/realms/pharmaflow}
```

Then map `realm_access.roles` to `ROLE_*` authorities in your `SecurityFilterChain`
(example: `claims-returns-service/.../config/SecurityConfig.java`) and check business rights in your services
(a pharmacist only touches its own pharmacy's data, using the `pharmacie_id` claim).

The Gateway forwards the `Authorization` header unchanged; each service validates the token itself.
