# Module Supplier (offres fournisseurs) — frontend Angular

Ce module ajoute les écrans de Supplier Service dans l'application Angular existante.
Tout le code est dans `src/app/features/supplier/`. Il ne touche le reste de l'application qu'à trois endroits :

- `app.routes.ts` : une route `/supplier`, chargée seulement quand on l'ouvre ;
- `angular.json` : `proxyConfig` dans la configuration `development` de `ng serve` ;
- `proxy.conf.json` : le proxy de développement vers Supplier.

## Écrans

| Route | Rôle | Contenu |
|---|---|---|
| `/supplier` | tous | Redirige vers Keycloak si besoin, puis vers l'écran adapté au rôle |
| `/supplier/mes-offres` | FOURNISSEUR | Ses offres (trouvées grâce au `fournisseur_id` du token) : disponibilité, activation/désactivation, suppression |
| `/supplier/offres/nouvelle` | FOURNISSEUR | Création d'une offre. Supplier vérifie que le médicament existe dans Inventory |
| `/supplier/offres/:id/modifier` | FOURNISSEUR | Modification du prix, de la devise et de la quantité, avec `If-Match` (ETag). Un 412 propose de recharger l'offre |
| `/supplier/catalogue` | PHARMACIEN, ADMIN, FOURNISSEUR | Consultation des offres et de leur disponibilité, en lecture seule |

- **Aucune réservation depuis le navigateur.** La réservation de stock est le rôle d'Order Service, avec son propre token de service. Le catalogue l'explique à l'utilisateur.
- **Les droits sont contrôlés par Supplier.** Les contrôles de l'interface (rôle, avertissement « offre d'un autre fournisseur ») servent seulement au confort. Par exemple, modifier l'offre d'un autre fournisseur renvoie 403, et ce message est affiché.
- **Erreurs affichées en clair :** 400, 401, 403, 404, 409, 412, 502 et 503, ainsi que Supplier injoignable. Le message métier du serveur est affiché quand il existe.

## Authentification (Keycloak)

- Le module utilise le flux Authorization Code + PKCE S256, codé dans le module (`auth/`), sans nouvelle dépendance npm.
- Le client `pharmaflow-frontend` est **public** : il n'y a **aucun client_secret** dans Angular.
- Le token reste **en mémoire**. Il n'est jamais écrit dans localStorage. Seuls `state` et `code_verifier`, à usage unique, passent par sessionStorage le temps de la redirection.
- Recharger la page relance la connexion. Avec la session SSO Keycloak, c'est immédiat.
- La déconnexion envoie `id_token_hint`, ce qui évite la page de confirmation de Keycloak.
- Le contenu du token est lu seulement pour l'affichage (nom, rôles, `fournisseur_id`). Sa signature est vérifiée par Supplier à chaque appel.

**PROVISOIRE :** le realm `pharmaflow`, le client `pharmaflow-frontend` et les noms de rôles (`supplier.config.ts`) viennent du Keycloak local de test. Ils restent à valider avec le groupe.

## Lancement local

1. Démarrer Keycloak (8180), Eureka, Pharmacy Inventory, puis Supplier (8081).
   - Dans le `.env` de Supplier, mettre `SUPPLIER_CORS_ALLOWED_ORIGINS=http://localhost:4200`, car le proxy transmet l'en-tête Origin.
2. Dans ce dossier, lancer :
   - `npm ci`
   - `npm start`
3. Ouvrir http://localhost:4200/supplier.

## Gateway

Le proxy `proxy.conf.json` (`/api/offres` → `http://localhost:8081`) **remplace temporairement la Gateway**. En effet :

- la route actuelle de la Gateway, `/api/suppliers/**`, ne correspond pas aux chemins réels de Supplier (`/api/offres`) ;
- le port 8080 est déjà occupé sur certains postes.

Quand la route Gateway sera validée, il suffira de renseigner `apiBaseUrl` dans `supplier.config.ts` et de retirer le proxy.

## Tests

- `npm test` lance les tests unitaires, avec un serveur HTTP simulé. Ils couvrent :
  - le client HTTP (ETag, If-Match, routes réelles) ;
  - la traduction des erreurs ;
  - PKCE (vecteur de la RFC 7636).
- L'intégration réelle a été vérifiée à part, dans un navigateur, avec Supplier, Keycloak et Inventory réels. Le compte rendu est dans `Backend/supplier-service/PHASE13_RAPPORT.txt`.

## Limite connue

`app.html` contient encore la page d'accueil générée par Angular. Les écrans Supplier s'affichent donc sous ce contenu. Remplacer cette page par la mise en page commune de l'application revient à l'équipe.
