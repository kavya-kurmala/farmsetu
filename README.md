# FarmSetu – Bridging Farms & Markets

FarmSetu is a direct farmer-to-buyer marketplace. Farmers list their harvest, buyers
(households, retailers, hotels/restaurants, wholesalers) order it directly, and payment is
**Cash on Delivery**. There is no middleman and no online payment.

**Team:** Kavya Kurmala, Chandu, Subham

---

## 1. Features

**Farmer**
- Register with farm location (map pin) and manage the profile
- Add, edit and remove crop listings with photos, price per unit (kg, quintal, tonne), stock, harvest date and expiry date
- Freshness tracking: Fresh, Approaching expiry, Priority sale, Expired (expired listings are switched off automatically)
- Accept or reject orders, then move them through Processing, Ready / Out for delivery, Delivered, and mark them paid
- Approve or decline cancellation requests; sales summary and notifications

**Buyer** (Individual, Retailer, Hotel/Restaurant, Wholesaler)
- Browse and filter crops, view farmer profile and distance (only when both locations are pinned)
- Cart and checkout with Cash on Delivery; a cart with crops from several farmers becomes one order per farmer
- Track every order, cancel before the farmer starts processing, or request cancellation later
- Rate and review a crop once, only after the order is delivered

**Admin**
- Dashboard, farmer and buyer management (block / unblock), product and order oversight
- Handle reports from users and read contact messages

**System**
- Stock can never go negative or be oversold, even when many buyers order at the same time
- Order status history doubles as the cancellation history
- Farmer phone number and street address are shown to a buyer only after the order is accepted
- Notifications, BCrypt password hashing, CSRF protection, login lockout (5 wrong attempts = 15 minutes)

---

## 2. Technology

| Layer | Used |
|---|---|
| Frontend | HTML5, CSS3, JavaScript (no framework) |
| Backend | Java 21, Spring Boot 3.3.5, Spring MVC, Spring Data JPA, Spring Security |
| Database | MySQL 8 |
| Build | Maven |
| Maps | Leaflet + OpenStreetMap + Nominatim (free, no API key) |

---

## 3. How to run

### Prerequisites
1. **JDK 21** (Eclipse Temurin: https://adoptium.net). Check: `java -version` shows 21.
2. **Maven 3.9+**. Check: `mvn -version`.
3. **MySQL 8**, running, with a user that can create a database (the app creates the `farmsetu` database itself).
4. Internet access on first run (Maven downloads dependencies, and the browser loads the map library).

### Steps (Windows PowerShell or the VS Code terminal)

Open the folder that contains `pom.xml`, then:

```powershell
$env:DB_USERNAME="root"
$env:DB_PASSWORD="your_mysql_password"
mvn test
mvn spring-boot:run
```

Open **http://localhost:8080**.

The variables last only for that terminal window, so set them again each time you open a new one.
On macOS / Linux use `export DB_PASSWORD=your_mysql_password` instead of `$env:`.

### Settings (environment variables)

| Variable | Default | Meaning |
|---|---|---|
| `DB_URL` | local MySQL, database `farmsetu` | JDBC URL of the database |
| `DB_USERNAME` | `root` | Database user |
| `DB_PASSWORD` | empty | Database password |
| `ADMIN_MOBILE` | `9000000000` | Mobile number of the first admin |
| `ADMIN_NAME` | FarmSetu Admin | Name of the first admin |
| `ADMIN_PASSWORD` | random | Password of the first admin |
| `UPLOAD_DIR` | `uploads` | Folder where product photos are stored |

### First admin
On the very first start the app creates one admin. If `ADMIN_PASSWORD` is not set, a random
password is printed **once** in the console inside a box titled `FIRST ADMIN CREATED`. Copy it
then. To choose your own, set `ADMIN_PASSWORD` before the first start.
Log in with the admin mobile (default `9000000000`) and that password.

---

## 4. Quick walkthrough

1. Register a **farmer**, pin the farm on the map, add a product with a photo and expiry date.
2. In a private window, register a **buyer**, add the crop to the cart and check out (Cash on Delivery).
3. As the farmer, open **Orders**, accept it, and move it to Delivered, then mark it paid.
4. As the buyer, leave a review on the delivered order.
5. Log in as **admin** to view users, products, orders and reports.

---

## 5. Pages

| Area | Pages |
|---|---|
| Public | `index`, `about`, `contact`, `login`, `register`, `products`, `product`, `farmer-profile` |
| Farmer | `farmer/dashboard`, `add-product`, `products`, `orders`, `order-details`, `sales`, `profile` |
| Buyer | `buyer/dashboard`, `cart`, `checkout`, `orders`, `order-tracking`, `profile` |
| Admin | `admin/dashboard`, `farmers`, `buyers`, `products`, `orders`, `reports` |

All pages are in `src/main/resources/static/`.

## 6. Project structure

```
farmsetu/
├── pom.xml
└── src/
    ├── main/java/com/farmsetu/
    │   ├── entity/       database tables and enums
    │   ├── repository/   Spring Data JPA queries
    │   ├── service/      business rules (orders, stock, freshness, reviews)
    │   ├── controller/   REST API (/api/...)
    │   ├── security/     login, roles, CSRF
    │   ├── dto/          request and response objects
    │   ├── exception/    error handling
    │   └── config/       web config, first-admin setup
    ├── main/resources/
    │   ├── application.properties
    │   └── static/       HTML, css/, js/, images/ (logo)
    └── test/             automated tests (H2 in-memory database)
```

## 7. Order flow

```
PENDING -> ACCEPTED -> PROCESSING -> READY_FOR_PICKUP / OUT_FOR_DELIVERY -> DELIVERED
   |-> REJECTED (by farmer)          |-> CANCELLED
```
- The buyer can cancel directly in PENDING or ACCEPTED; stock is restored.
- In PROCESSING, READY or OUT FOR DELIVERY the buyer can only request cancellation, and the farmer approves or declines.
- Payment status (Pending / Paid) is separate from order status; "Paid" can be set only after delivery.

---

## 8. Testing status

- `mvn test` passes: 8 tests, 0 failures (data model, stock rules, duplicate-review rule, and 25 buyers competing for 10 kg of stock). The tests run on an in-memory H2 database.
- The application was started against MySQL 8 on Windows with Java 21 and Maven 3.9.16 and runs.
- Not covered by automated tests: the web pages, login and CSRF flow, and the map. These need manual testing; use the walkthrough in section 4.

## 9. Known limitations

- No password-reset flow and no admin "change password" page (farmers and buyers can change it on their profile page).
- Login lockout is kept in memory, so it resets when the app restarts.
- Product search filters in Java and returns at most 120 results.
- Online payment is intentionally not included (Cash on Delivery only).

## 10. Troubleshooting

| Problem | Fix |
|---|---|
| `mvn` / `java` not recognized | Add the `bin` folder of Maven / JDK to PATH, then open a new terminal |
| `Access denied for user 'root'` | Wrong `DB_PASSWORD` |
| `Communications link failure` | MySQL is not running (start the `MySQL80` service) |
| Port 8080 already in use | Stop the other program, or run with `mvn spring-boot:run "-Dspring-boot.run.arguments=--server.port=8081"` |
| Uploaded photos missing | Keep the `uploads` folder; it is not stored in the database |
