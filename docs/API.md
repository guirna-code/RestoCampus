# RestoCampus HTTP API

Use `http://127.0.0.1:8080/api` for local development and HTTPS at the deployment boundary. All examples below include the `/api` prefix. IDs and timestamps illustrate an individual request. Read fresh IDs from the server.

After configuring the environment in the [README](../README.md), run the server from the project root. Running without `--api` opens the interactive console.

```powershell
mvn -f backend/pom.xml -q compile exec:java "-Dexec.args=--api"
```

## Try the complete workflow in Postman

1. Load the database and start the server as described in the [README](../README.md). Use an isolated development database with a menu for today. The examples create and change records.
2. Import [RestoCampus.postman_collection.json](RestoCampus.postman_collection.json). Select a private environment. Set `managerEmail` and `managerPassword` to the bootstrap account. Define distinct `clientPassword`, `chefPassword` and `cookPassword` values in that environment. Keep secret values local and never commit or share an exported environment.
3. Folder 01 registers a student, signs in the student and manager, creates a chef and an authorised cook, then signs them in. Skip account creation for existing users. The sample emails are collection variables and can be overridden. Successful sign-ins save each role’s token and ID separately, such as `clientToken` and `cookId`.
4. Run folder 02 in sequence. It saves the first available menu and product IDs, creates a reservation, pays, fetches the QR secret, advances the kitchen workflow and redeems the ticket once. Resending redemption should give 409. That request expects 200 on its first run. Use Send and Download for files.
5. Use folders 03–07 individually. For cancellation, place a separate order, copy its ID to `unpaidOrderId`, then cancel before paying. Only run cleanup requests for disposable records you created. A retired product can still reference a category. Movements can keep their supplier in use.
6. Folder 08 revokes the sessions. Remove confidential values from the environment when finished.

The collection uses `baseUrl` and optional `jour`. Without a date override its scripts use the current Casablanca date. User passwords, tokens and ticket codes have no saved values. The login requests encode passwords as JSON strings before sending them. Never supply card numbers, CVVs or real payment credentials.

## Wire format

- **Public** routes work without credentials. **Any account** accepts any active role. Otherwise the listed roles are alternatives. Send `Authorization: Bearer <token>` on every protected request.
- Supply UTF-8 JSON with `Content-Type: application/json` for requests with JSON bodies. The limit is 65,536 bytes. Omit the body when no example body appears. The import routes require raw `text/csv` up to 1 MiB.
- Dates use `YYYY-MM-DD`. The optional `jour` query defaults to the server’s current campus date. Timestamps are UTC instants. A campus day runs from local midnight up to but excluding the next local midnight. Money is in MAD. Use positive numeric IDs with no leading zeros. Each query key may appear once.
- The server sets `Cache-Control: no-store`. A browser origin must match the configured CORS origin exactly. An `OPTIONS` preflight from an allowed origin returns 204 without a body.
- Tokens expire after eight hours and are invalid after logout, account deactivation or process restart. Login limits are five attempts per email and 60 per source IP in a one-minute window. A successful login resets the email counter.
- CSV columns must match the example headers exactly. The reader accepts UTF-8 with an optional initial BOM, LF or CRLF, quoted commas and doubled quotes. Use a single line per record, at most 1,024 characters per line and 1,000 data rows. Decimal separators are periods. Names must be unique ignoring case.

For example, this protected request uses the bearer token returned by the sign-in endpoint.

```sh
curl --fail-with-body -H "Authorization: Bearer $RESTO_TOKEN" \
  "http://127.0.0.1:8080/api/commandes?page=0&size=10"
```

Ordinary success responses wrap the payload in `data`.

```json
{"success":true,"data":{"status":"UP"},"error":null}
```

The same error shape applies to failed download requests.

```json
{"success":false,"data":null,"error":{"status":409,"message":"Stock insuffisant"}}
```

| Status | Meaning |
| --- | --- |
| 200, 201 | Successful operation or creation as specified below |
| 204 | CORS preflight |
| 400 | Invalid JSON, field, CSV, query, date or malformed ticket code |
| 401 | Invalid credentials, inactive account or missing, expired or revoked bearer token |
| 403 | Origin, role, owner, assignment or distribution permission check failed |
| 404 | Unknown route, unavailable record or order product absent from the selected menu |
| 405 | Wrong method for a known path. See `Allow` |
| 409 | Bad state transition, insufficient stock, declined or expired payment, used or expired ticket, write conflict or database integrity violation |
| 413, 415 | Request body too large or unsupported content type |
| 429 | Login throttled. Respect `Retry-After: 60` |
| 500, 503 | Internal failure or database unavailability |

## Endpoint examples

Each block gives an example request and the successful **data field**. Attachment examples show the raw response instead. The path parameter `{id}` in each heading is replaced by an example ID in the request. Values in double braces are local inputs. The student’s cart stays on the device until checkout.

## Sign in and provision staff

### GET /api/health · Check HTTP server

**Public** · **200** data

Liveness of the Java HTTP process. This call does not query PostgreSQL.

```text
GET /api/health

{"status":"UP"}
```

### POST /api/auth/register · Register student

**Public** · **201** data

Creates only a CLIENT. Passwords must be nonblank, 12–128 characters long. Sign in separately.

```text
POST /api/auth/register
{"nom":"Salma","email":"{{clientEmail}}","password":"{{clientPassword}}"}

{"id":2,"nom":"Salma","email":"salma@example.org","role":"CLIENT","actif":true,"distribution":false}
```

### POST /api/auth/login · Sign in as CLIENT

**Public** · **200** data

Returns a new opaque bearer token valid for eight hours. Inactive accounts and incorrect credentials yield 401.

```text
POST /api/auth/login
{"email":"{{clientEmail}}","password":"{{clientPassword}}"}

{"token":"<redacted>","user":{"id":2,"nom":"Salma","email":"salma@example.org","role":"CLIENT","actif":true,"distribution":false}}
```

### POST /api/utilisateurs · Create CUISINIER

**MANAGER** · **201** data

A manager can create any of the four roles. Only CUISINIER may have distribution enabled.

```text
POST /api/utilisateurs
{"nom":"Leïla","email":"{{cookEmail}}","password":"{{cookPassword}}","role":"CUISINIER","distribution":true}

{"id":4,"nom":"Leïla","email":"cook@example.org","role":"CUISINIER","actif":true,"distribution":true}
```

## Place and collect an order

### GET /api/menus · Find a menu for today

**Any account** · **200** data

Optional jour filters one campus day. Students see available products only. The menu identifies the restaurant.

```text
GET /api/menus

[{"id":1,"jour":"2026-12-28","restaurantId":1,"restaurant":"Le Patio","produits":[{"id":1,"nom":"Couscous aux légumes","prix":18,"disponible":true,"categorieId":1,"categorie":"Plats"}]}]
```

### POST /api/commandes · Place order

**CLIENT** · **201** data

Choose 1–50 distinct products from today’s menu with 1–100 units each. Omit promo for 5% student savings. CAMPUS10 gives 10% instead. Inventory is reserved for 15 minutes.

```text
POST /api/commandes
{"menuId":1,"lignes":[{"produitId":1,"quantite":1}],"promo":"CAMPUS10"}

{"id":42,"clientId":2,"restaurantId":1,"cuisinierId":null,"statut":"EN_ATTENTE_PAIEMENT","date":"2026-12-28T11:10:00Z","expiration":"2026-12-28T11:25:00Z","priorite":0,"validee":false,"total":16.2,"lignes":[{"produitId":1,"nom":"Couscous aux légumes","prix":18,"quantite":1}]}
```

### POST /api/paiements · Pay in the simulator

**CLIENT** · **201** data

Own pending order only. Use APPLICATION up to 500 MAD, CASH up to 1,000 or TPE up to 2,000. An over-limit attempt leaves the order pending. Expiry releases stock. A duplicate payment returns 409.

```text
POST /api/paiements
{"commandeId":42,"mode":"APPLICATION"}

{"id":8,"commandeId":42,"montant":16.2,"mode":"APPLICATION","statut":"ACCEPTE","date":"2026-12-28T11:12:00Z","reference":"SIM-APPLICATION-b9ed6cb2-3955-4c07-90d6-03b2f8e3d7d4"}
```

### GET /api/tickets/{id} · Fetch pickup ticket

**CLIENT** · **200** data

Use the student’s order ID. A 32-character secret code expires after eight hours. Status is VALIDE, UTILISE or EXPIRE.

```text
GET /api/tickets/42

{"commandeId":42,"code":"<redacted>","expiration":"2026-12-28T19:12:00Z","statut":"VALIDE"}
```

### GET /api/tickets/{id}/qr · Download ticket QR

**CLIENT** · **200** attachment, image/png

The PNG encodes the ticket secret. Check ticket status before presentation.

```text
GET /api/tickets/42/qr

ticket-42.png • 396 × 396 pixels
```

### GET /api/commandes/{id}/recu · Download receipt

**CLIENT** · **200** attachment, text/plain

Only the owner of a paid order can download its UTF-8 receipt.

```text
GET /api/commandes/42/recu

RestoCampus • Reçu de paiement simulé
Commande #42
Référence : SIM-APPLICATION-b9ed6cb2-3955-4c07-90d6-03b2f8e3d7d4
Date : 2026-12-28T11:12:00Z
Mode : APPLICATION

1 × Couscous aux légumes : 18.00

Sous-total : 18.00
Remise : 1.80
Total payé : 16.20 MAD
```

### GET /api/cuisiniers · List active cooks

**CHEF, MANAGER** · **200** data

Lists active cooks in name order. Use an ID from this list for assignment.

```text
GET /api/cuisiniers

[{"id":4,"nom":"Leïla","detail":null}]
```

### POST /api/commandes/{id}/affectation · Assign paid order

**CHEF** · **200** data

Assign or reassign while PAYEE. Priority is an integer from 0 to 9, highest first.

```text
POST /api/commandes/42/affectation
{"cuisinierId":4,"priorite":7}

{"id":42,"clientId":2,"restaurantId":1,"cuisinierId":4,"statut":"PAYEE","date":"2026-12-28T11:10:00Z","expiration":"2026-12-28T11:25:00Z","priorite":7,"validee":false,"total":16.2,"lignes":[{"produitId":1,"nom":"Couscous aux légumes","prix":18,"quantite":1}]}
```

### PATCH /api/commandes/{id}/statut · Start preparation

**CUISINIER** · **200** data

The assigned cook sends EN_PREPARATION first and PRETE second. Other target states are rejected.

```text
PATCH /api/commandes/42/statut
{"statut":"EN_PREPARATION"}

{"id":42,"clientId":2,"restaurantId":1,"cuisinierId":4,"statut":"EN_PREPARATION","date":"2026-12-28T11:10:00Z","expiration":"2026-12-28T11:25:00Z","priorite":7,"validee":false,"total":16.2,"lignes":[{"produitId":1,"nom":"Couscous aux légumes","prix":18,"quantite":1}]}
```

### PATCH /api/commandes/{id}/statut · Mark ready

**CUISINIER** · **200** data

The assigned cook sends EN_PREPARATION first and PRETE second. Other target states are rejected.

```text
PATCH /api/commandes/42/statut
{"statut":"PRETE"}

{"id":42,"clientId":2,"restaurantId":1,"cuisinierId":4,"statut":"PRETE","date":"2026-12-28T11:10:00Z","expiration":"2026-12-28T11:25:00Z","priorite":7,"validee":false,"total":16.2,"lignes":[{"produitId":1,"nom":"Couscous aux légumes","prix":18,"quantite":1}]}
```

### POST /api/commandes/{id}/validation · Approve meal

**CHEF** · **200** data

Approve once while PRETE. This unlocks pickup and notifies the student.

```text
POST /api/commandes/42/validation

{"id":42,"clientId":2,"restaurantId":1,"cuisinierId":4,"statut":"PRETE","date":"2026-12-28T11:10:00Z","expiration":"2026-12-28T11:25:00Z","priorite":7,"validee":true,"total":16.2,"lignes":[{"produitId":1,"nom":"Couscous aux légumes","prix":18,"quantite":1}]}
```

### POST /api/tickets/validation · Redeem once

**CUISINIER with distribution, CHEF** · **200** data

Submit the scanned code. An authorised cook or a chef can redeem it after approval. An expired, unknown or reused well-formed code returns 409.

```text
POST /api/tickets/validation
{"code":"{{ticketCode}}"}

{"id":42,"clientId":2,"restaurantId":1,"cuisinierId":4,"statut":"RETIREE","date":"2026-12-28T11:10:00Z","expiration":"2026-12-28T11:25:00Z","priorite":7,"validee":true,"total":16.2,"lignes":[{"produitId":1,"nom":"Couscous aux légumes","prix":18,"quantite":1}]}
```

### GET /api/commandes/{id} · View an order

**Any account** · **200** data

Students can view their own orders. Cooks can view those assigned to them. Chefs cannot access pending or cancelled orders. Managers see all.

```text
GET /api/commandes/42

{"id":42,"clientId":2,"restaurantId":1,"cuisinierId":4,"statut":"RETIREE","date":"2026-12-28T11:10:00Z","expiration":"2026-12-28T11:25:00Z","priorite":7,"validee":true,"total":16.2,"lignes":[{"produitId":1,"nom":"Couscous aux légumes","prix":18,"quantite":1}]}
```

### GET /api/notifications · Read notifications

**Any account** · **200** data

Latest 100 notifications for the signed-in account, newest first.

```text
GET /api/notifications

[{"id":7,"message":"Commande #42 • RETIREE","date":"2026-12-28T11:45:00Z"}]
```

### GET /api/commandes · List orders

**Any account** · **200** data

Students see their own history. Managers see all. Chefs and cooks see PAYEE, EN_PREPARATION and PRETE by priority, then age. Cooks see only assignments to them. Page ranges from 0 to 100000 and size from 1 to 100.

```text
GET /api/commandes?page=0&size=50

{"page":0,"size":50,"items":[{"id":42,"clientId":2,"restaurantId":1,"cuisinierId":4,"statut":"RETIREE","date":"2026-12-28T11:10:00Z","expiration":"2026-12-28T11:25:00Z","priorite":7,"validee":true,"total":16.2,"lignes":[{"produitId":1,"nom":"Couscous aux légumes","prix":18,"quantite":1}]}]}
```

### GET /api/paiements · Monitor payments

**MANAGER** · **200** data

Latest 200 payments, newest first.

```text
GET /api/paiements

[{"id":8,"commandeId":42,"montant":16.2,"mode":"APPLICATION","statut":"ACCEPTE","date":"2026-12-28T11:12:00Z","reference":"SIM-APPLICATION-b9ed6cb2-3955-4c07-90d6-03b2f8e3d7d4"}]
```

## Accounts and cancellation

### GET /api/profil · View own profile

**Any account** · **200** data

Always uses the signed-in account.

```text
GET /api/profil

{"id":2,"nom":"Salma","email":"salma@example.org","role":"CLIENT","actif":true,"distribution":false}
```

### PUT /api/profil · Edit own name

**Any account** · **200** data

Supply nom or email or both. Other account flags are reserved for managers.

```text
PUT /api/profil
{"nom":"Salma B."}

{"id":2,"nom":"Salma B.","email":"salma@example.org","role":"CLIENT","actif":true,"distribution":false}
```

### GET /api/utilisateurs · List campus users

**MANAGER** · **200** data

Includes inactive accounts. Password hashes are never returned.

```text
GET /api/utilisateurs

[{"id":2,"nom":"Salma","email":"salma@example.org","role":"CLIENT","actif":true,"distribution":false},{"id":4,"nom":"Leïla","email":"cook@example.org","role":"CUISINIER","actif":true,"distribution":true}]
```

### PUT /api/utilisateurs/{id} · Edit cook permissions

**MANAGER** · **200** data

Optional nom, email, actif and distribution. Deactivation revokes active sessions. Managers cannot deactivate their own accounts.

```text
PUT /api/utilisateurs/4
{"distribution":true,"actif":true}

{"id":4,"nom":"Leïla","email":"cook@example.org","role":"CUISINIER","actif":true,"distribution":true}
```

### POST /api/commandes/{id}/annulation · Cancel unpaid order

**CLIENT owner, MANAGER** · **200** data

Only EN_ATTENTE_PAIEMENT is cancellable. The recorded reservation is restored. Select a separate unpaid order for this example.

```text
POST /api/commandes/42/annulation

{"id":42,"clientId":2,"restaurantId":1,"cuisinierId":null,"statut":"ANNULEE","date":"2026-12-28T11:10:00Z","expiration":"2026-12-28T11:25:00Z","priorite":0,"validee":false,"total":16.2,"lignes":[{"produitId":1,"nom":"Couscous aux légumes","prix":18,"quantite":1}]}
```

## Catalogue and menus

### GET /api/categories · List categories

**Any account** · **200** data

Read category records in ID order.

```text
GET /api/categories

[{"id":8,"nom":"Desserts","detail":""}]
```

### POST /api/categories · Create category

**MANAGER** · **201** data

Use a unique category name. The detail field can be omitted.

```text
POST /api/categories
{"nom":"Desserts","detail":""}

{"id":8,"nom":"Desserts","detail":""}
```

### PUT /api/categories/{id} · Edit category

**MANAGER** · **200** data

Send the replacement values for this record.

```text
PUT /api/categories/8
{"nom":"Pâtisseries","detail":""}

{"id":8,"nom":"Pâtisseries","detail":""}
```

### DELETE /api/categories/{id} · Delete category

**MANAGER** · **200** data

An existing dependency can prevent deletion with 409.

```text
DELETE /api/categories/8

true
```

### GET /api/restaurants · List restaurants

**Any account** · **200** data

Read restaurant records in ID order.

```text
GET /api/restaurants

[{"id":8,"nom":"La Terrasse","detail":"Campus sud"}]
```

### POST /api/restaurants · Create restaurant

**MANAGER** · **201** data

Supply a unique name and the address in detail.

```text
POST /api/restaurants
{"nom":"La Terrasse","detail":"Campus sud"}

{"id":8,"nom":"La Terrasse","detail":"Campus sud"}
```

### PUT /api/restaurants/{id} · Edit restaurant

**MANAGER** · **200** data

Send the replacement values for this record.

```text
PUT /api/restaurants/8
{"nom":"La Cour","detail":"Campus sud"}

{"id":8,"nom":"La Cour","detail":"Campus sud"}
```

### DELETE /api/restaurants/{id} · Delete restaurant

**MANAGER** · **200** data

An existing dependency can prevent deletion with 409.

```text
DELETE /api/restaurants/8

true
```

### GET /api/fournisseurs · List fournisseurs

**MANAGER** · **200** data

Read supplier records in ID order.

```text
GET /api/fournisseurs

[{"id":8,"nom":"Ferme Atlas","detail":"vente@example.org"}]
```

### POST /api/fournisseurs · Create supplier

**MANAGER** · **201** data

Supply a unique name and the contact in detail.

```text
POST /api/fournisseurs
{"nom":"Ferme Atlas","detail":"vente@example.org"}

{"id":8,"nom":"Ferme Atlas","detail":"vente@example.org"}
```

### PUT /api/fournisseurs/{id} · Edit supplier

**MANAGER** · **200** data

Send the replacement values for this record.

```text
PUT /api/fournisseurs/8
{"nom":"Ferme Atlas Bio","detail":"vente@example.org"}

{"id":8,"nom":"Ferme Atlas Bio","detail":"vente@example.org"}
```

### DELETE /api/fournisseurs/{id} · Delete supplier

**MANAGER** · **200** data

An existing dependency can prevent deletion with 409.

```text
DELETE /api/fournisseurs/8

true
```

### GET /api/produits · Search by price and category

**Any account** · **200** data

All filters are optional. q is a case-insensitive substring of the name. tri defaults to asc by price. Only managers see unavailable products here.

```text
GET /api/produits?q=couscous&categorieId=1&tri=desc

[{"id":1,"nom":"Couscous aux légumes","prix":18,"disponible":true,"categorieId":1,"categorie":"Plats"}]
```

### POST /api/produits · Create product

**MANAGER** · **201** data

Use an existing category and positive price with at most two decimals. Availability defaults to true.

```text
POST /api/produits
{"nom":"Salade de fruits","prix":9.5,"categorieId":1,"disponible":true}

{"id":8,"nom":"Salade de fruits","prix":9.5,"categorieId":1,"disponible":true,"categorie":"Plats"}
```

### PUT /api/produits/{id} · Edit product

**MANAGER** · **200** data

Send the complete editable product. Omitting disponible keeps the previous value.

```text
PUT /api/produits/8
{"nom":"Salade de fruits","prix":10,"categorieId":1,"disponible":true}

{"id":8,"nom":"Salade de fruits","prix":10,"categorieId":1,"disponible":true,"categorie":"Plats"}
```

### PUT /api/produits/{id}/recette · Replace recipe

**MANAGER, CHEF** · **200** data

Use 1–100 distinct ingredient IDs with positive amounts and up to 2000 characters of instructions.

```text
PUT /api/produits/8/recette
{"instructions":"Mélanger et servir frais.","ingredients":[{"ingredientId":1,"quantite":25}]}

{"instructions":"Mélanger et servir frais.","ingredients":[{"ingredientId":1,"nom":"Semoule","unite":"g","quantite":25}]}
```

### GET /api/produits/{id}/recette · Read recipe

**MANAGER, CHEF, CUISINIER** · **200** data

A product with no kitchen recipe returns 404.

```text
GET /api/produits/8/recette

{"instructions":"Mélanger et servir frais.","ingredients":[{"ingredientId":1,"nom":"Semoule","unite":"g","quantite":25}]}
```

### DELETE /api/produits/{id} · Retire product

**MANAGER** · **200** data

Marks the product unavailable and preserves previous order lines.

```text
DELETE /api/produits/8

true
```

### POST /api/menus · Publish menu

**MANAGER, CHEF** · **201** data

One menu per restaurant and day. Use today or a future date, with 1–200 products. The Postman example uses the new restaurant.

```text
POST /api/menus
{"jour":"2026-12-28","restaurantId":8,"produitIds":[1]}

{"id":6,"jour":"2026-12-28","restaurantId":8,"restaurant":"La Cour","produits":[{"id":1,"nom":"Couscous aux légumes","prix":18,"disponible":true,"categorieId":1,"categorie":"Plats"}]}
```

### PUT /api/menus/{id} · Replace menu

**MANAGER, CHEF** · **200** data

Provide the complete menu. The same date and product rules apply.

```text
PUT /api/menus/6
{"jour":"2026-12-28","restaurantId":8,"produitIds":[1]}

{"id":6,"jour":"2026-12-28","restaurantId":8,"restaurant":"La Cour","produits":[{"id":1,"nom":"Couscous aux légumes","prix":18,"disponible":true,"categorieId":1,"categorie":"Plats"}]}
```

### DELETE /api/menus/{id} · Delete menu

**MANAGER, CHEF** · **200** data

Removes the menu and its product links.

```text
DELETE /api/menus/6

true
```

## Inventory

### GET /api/stocks · Show low stock

**MANAGER, CHEF, CUISINIER** · **200** data

Omit bas to see every ingredient. Low stock includes equality with the threshold. Stock is shared across restaurants.

```text
GET /api/stocks?bas=true

[{"ingredientId":6,"nom":"Menthe","unite":"g","quantite":20,"seuil":30,"bas":true}]
```

### POST /api/ingredients · Create ingredient and stock

**MANAGER** · **201** data

Use a short unit and nonnegative opening quantity and threshold. Stock quantities allow three decimals.

```text
POST /api/ingredients
{"nom":"Menthe","unite":"g","quantite":20,"seuil":30}

{"ingredientId":6,"nom":"Menthe","unite":"g","quantite":20,"seuil":30,"bas":true}
```

### PUT /api/ingredients/{id} · Rename or set threshold

**MANAGER** · **200** data

The ID is the ingredient ID. Send both nom and seuil. Adjust quantity using a stock movement.

```text
PUT /api/ingredients/6
{"nom":"Menthe","seuil":25}

{"ingredientId":6,"nom":"Menthe","unite":"g","quantite":20,"seuil":25,"bas":true}
```

### POST /api/stocks/mouvements · Record delivery

**MANAGER** · **201** data

A positive delta adds stock. A negative one removes it. Zero and overdrafts are rejected. fournisseurId is optional.

```text
POST /api/stocks/mouvements
{"ingredientId":6,"delta":100,"fournisseurId":8}

{"ingredientId":6,"nom":"Menthe","unite":"g","quantite":120,"seuil":25,"bas":false}
```

### POST /api/stocks/{id}/rupture · Report a shortage

**CHEF, CUISINIER** · **200** data

The ID is the ingredient ID. The response counts managers notified.

```text
POST /api/stocks/6/rupture

{"notifies":1}
```

## Reports and imports

### GET /api/statistiques · Daily financial report

**MANAGER** · **200** data

Totals, average and bestselling products follow accepted payments on jour. Status counts follow order creation on that day.

```text
GET /api/statistiques?jour=2026-12-28

{"jour":"2026-12-28","total":16.2,"moyenne":16.2,"nombre":1,"parMode":{"APPLICATION":16.2},"meilleuresVentes":{"Couscous aux légumes":1},"parStatut":{"RETIREE":1}}
```

### GET /api/statistiques/recentes · Recent sales

**MANAGER** · **200** data

Bounded analysis of the latest 200 payments, with accepted sales grouped by campus date.

```text
GET /api/statistiques/recentes

{"total":16.2,"moyenne":16.2,"nombre":1,"parMode":{"APPLICATION":16.2},"meilleuresVentes":{"Couscous aux légumes":1},"parStatut":{"RETIREE":1},"parJour":{"2026-12-28":16.2}}
```

### POST /api/import/produits · Import produits

**MANAGER** · **201** data

Send raw UTF-8 text/csv. Import is atomic. Repeated names or malformed rows reject the entire upload. Category IDs must exist.

```text
POST /api/import/produits
nom,prix,categorieId
Soupe de saison,6.50,1
"Salade, lentilles",8.00,1

{"importes":2}
```

### POST /api/import/ingredients · Import ingredients

**MANAGER** · **201** data

Send raw UTF-8 text/csv. Import is atomic. Repeated names or malformed rows reject the entire upload.

```text
POST /api/import/ingredients
nom,unite,quantite,seuil
Carotte,g,1200,150
Lentilles,g,2000,300

{"importes":2}
```

### GET /api/export/commandes · Daily order CSV

**MANAGER** · **200** attachment, text/csv

All orders created that day. This CSV includes unpaid and cancelled orders.

```text
GET /api/export/commandes?jour=2026-12-28

commandeId,restaurantId,date,statut,total
42,1,2026-12-28T11:10:00Z,RETIREE,16.20
```

### GET /api/export/statistiques · Statistics CSV

**MANAGER** · **200** attachment, text/csv

Also updates the daily payment-mode archive in PostgreSQL. Repeated exports replace the same keys.

```text
GET /api/export/statistiques?jour=2026-12-28

jour,indicateur,libelle,valeur
2026-12-28,total,,16.20
2026-12-28,moyenne,,16.20
2026-12-28,nombre,,1
2026-12-28,mode,APPLICATION,16.20
2026-12-28,ventes,Couscous aux légumes,1
2026-12-28,statut,RETIREE,1
```

### GET /api/export/stocks · Low-stock CSV

**MANAGER** · **200** attachment, text/csv

Current inventory at or below its threshold.

```text
GET /api/export/stocks

ingredientId,nom,unite,quantite,seuil
6,Menthe,g,20.000,30.000
```

### GET /api/export/snapshot · Business snapshot

**MANAGER** · **200** attachment, application/json

Raw JSON file with current products and stock plus daily orders. Excludes user IDs, emails, passwords, payment references and ticket codes.

```text
GET /api/export/snapshot?jour=2026-12-28

{"jour":"2026-12-28","genereLe":"2026-12-28T12:00:00Z","produits":[{"id":1,"nom":"Couscous aux légumes","prix":18,"disponible":true,"categorieId":1,"categorie":"Plats"}],"stocks":[{"ingredientId":6,"nom":"Menthe","unite":"g","quantite":20,"seuil":30,"bas":true}],"commandes":[{"commandeId":42,"restaurantId":1,"date":"2026-12-28T11:10:00Z","statut":"RETIREE","total":16.2}]}
```

## Sign out

### POST /api/auth/logout · Revoke CLIENT

**Any account** · **200** data

Revokes the current bearer token. A second use returns 401.

```text
POST /api/auth/logout

true
```
