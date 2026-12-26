# FarmSetu – Direct Farmer-to-Buyer Marketplace

Stack: HTML/CSS/JS · Java 21 · Spring Boot 3.3 (MVC, Data JPA, Security) · MySQL · Maven.
Maps: Leaflet + OpenStreetMap + Nominatim (free, no API key). Payment: Cash on Delivery only.

## Status – please read
This code was written in an environment where Maven Central was blocked, so it was **never compiled
and `mvn test` was never run**. What WAS checked: a Java syntax parse of all source files, `node --check`
on every JS file and every page script, the logo's checksum against your upload, and a headless-browser
load of the public pages (no script errors). The first `mvn test` / `mvn spring-boot:run` on your machine
is the real test; expect to fix a few compile or startup issues. Areas most likely to need attention:
HQL `update versioned` stock queries, the CSRF cookie setup, Hibernate `@Check` constraints, derived
query property paths, and the `Order` entity name. Pages behind login were not exercised end to end.

## Run
1. Install JDK 21, Maven 3.9+, MySQL 8. Start MySQL (the database `farmsetu` is created automatically).
2. Optional env vars: `DB_URL` (default `jdbc:mysql://localhost:3306/farmsetu?createDatabaseIfNotExist=true...`),
   `DB_USERNAME` (root), `DB_PASSWORD` (empty), `ADMIN_MOBILE` (9000000000), `ADMIN_NAME`,
   `ADMIN_PASSWORD`, `UPLOAD_DIR` (uploads).
3. `mvn test` (H2, includes a 25-buyer concurrent-stock test), then `mvn spring-boot:run`.
4. Open http://localhost:8080. The first admin is created on first start; if `ADMIN_PASSWORD` is not set,
   a random password is printed **once** in the console log. Log in with mobile or e-mail.

## Manual test checklist
- Register a farmer (pin the farm on the map) and a buyer (pick a category); log out/in; wrong password x5 locks 15 min.
- Farmer: add a product with image, harvest + expiry dates; edit; see freshness badge; mark unavailable.
- Buyer: browse/filter, add to cart (quantity presets), checkout with COD from two farmers -> two orders.
- Farmer: accept -> process -> out for delivery/ready -> delivered -> mark paid. Check buyer notifications.
- Buyer: cancel in PENDING/ACCEPTED (stock restored); request cancel later (farmer approves/declines).
- Buyer: review only after DELIVERED, once per order item. Report a user/product; admin resolves it.
- Admin: block/unblock users, hide products, view orders, reports, contact messages.
- Postman: send `X-XSRF-TOKEN` (from the `XSRF-TOKEN` cookie) on every POST/PUT/DELETE.

## Layout
`src/main/java/com/farmsetu/{entity,repository,service,controller,security,dto,exception,config}`,
`src/main/resources/static/{css,js,images,*.html,farmer/,buyer/,admin/}`, `src/test/...`.

## Known limitations
No password reset flow; login lockout is in memory (resets on restart); product search filters in Java
(capped at 120 results); farmer phone and street address are shown to a buyer only after the order is accepted.


## Storefront refresh
The public home page has a responsive grocery-marketplace layout with horizontal category and product rails,
fresh-deal and newest-product sections, farmer/buyer calls to action, and a mobile-friendly layout.
The product rails are populated from the existing `/api/products` and `/api/categories` endpoints;
no database or backend migration is required for this visual refresh. The FarmSetu logo asset now has
a transparent background.
