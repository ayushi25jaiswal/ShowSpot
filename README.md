# ShowSpot

A Java 17 and Spring Boot reservation API for a cinema. Try booking the same seat from two terminals. One request should create a reservation and the other should receive HTTP 409.

## Architecture

ShowSpot models a BookMyShow-style cinema booking flow. Cities, theaters, screens, movies and shows form the catalog. The REST API covers user accounts, seat selection, pricing, reservations and optional sandbox payments. Controllers exchange DTOs, services enforce booking rules and Spring Data JPA repositories handle persistence.

```text
                    Client / Postman / Frontend
                              |
                              v
                    +--------------------+
                    |   BookingController|
                    +--------------------+
                              |
                              v
                    +--------------------+
                    |    BookingService  |
                    +--------------------+
                       |             |
                       v             v
             +----------------+   +---------------------+
             | PriceCalculator|   | Domain Models / JPA |
             |    Service     |   |      Entities       |
             +----------------+   +---------------------+
                       |                    |
                       +---------+----------+
                                 |
                                 v
                    +------------------------+
                    | Spring Data Repositories|
                    +------------------------+
                                 |
                                 v
                         Relational Database
```

## Run with Docker

Run `docker compose up --build` from the repository root. The Java 17 container runs as an unprivileged user. It serves the demo on http://localhost:8080 with an internal Redis instance. Use the PowerShell requests below, then run `docker compose down`. Demo accounts and bookings reset on restart.

## Run locally

Use a JDK supporting Java 17 and Maven 3.9. On Windows, run these commands from PowerShell.

```powershell
.\mvnw.cmd test
.\mvnw.cmd spring-boot:run
```

On Linux or macOS use `bash mvnw` in place of `.\mvnw.cmd`. If the wrapper cannot install Maven, use `mvn` or IntelliJ's Maven tool window. You can also run ShowSpotApplication directly in IntelliJ.

The default demo profile creates an in-memory H2 database with show 1. Restarting resets the demo. Row A costs ₹180 per seat and row B costs ₹300.

## Book and cancel

In another PowerShell window, list the inventory and reserve A1 and B1.

```powershell
$api = 'http://localhost:8080/api'
Invoke-RestMethod "$api/shows/1/seats"
$credentials = @{email='demo@example.org'; password=[guid]::NewGuid().ToString()} | ConvertTo-Json
$auth = Invoke-RestMethod "$api/auth/register" -Method Post -ContentType 'application/json' -Body $credentials
$headers = @{Authorization="Bearer $($auth.accessToken)"}
$body = '{"showId":1,"showSeatIds":[1,5]}'
$booking = Invoke-RestMethod "$api/bookings" -Method Post -ContentType 'application/json' -Body $body -Headers $headers
$booking
```

Expect HTTP 201 and a confirmed reservation for ₹480. Run the POST again to see a conflict. Cancel the original reservation and verify both seats are available.

```powershell
Invoke-RestMethod "$api/bookings/$($booking.bookingId)" -Method Delete -Headers $headers
Invoke-RestMethod "$api/shows/1/seats"
```

POST the same credentials to `/api/auth/login` for a new token after 30 minutes. Accounts use BCrypt. The demo generates a signing key on startup. Set `JWT_KEY` to a Base64 encoding of 32 random bytes for MySQL. Keep keys outside Git. Local `.env` and `.env.*` files are ignored. Use `.env.example` only for placeholders.

Use the IDs from the inventory response. Empty, duplicate, missing or mismatched seat selections return 400. Unknown users or shows on creation return 404. Cancellation returns 404 if the booking and user IDs do not match.

## How the reservation works

- The service locks the requested show-seat rows in ID order within a database transaction. It checks the complete selection before updating any seat.
- A unique constraint associates each physical seat with a show at most once. Prices are indexed by seat type for each request. Missing rates abort the transaction.
- Cancellation locks the booking and keeps its seat history. Retrying cancellation after a resale leaves the new reservation intact.
- HTTP integration tests exercise the running server on a random port with H2. GitHub Actions runs Maven verification on pushes and pull requests.

## Razorpay sandbox

Set `SPRING_PROFILES_ACTIVE=demo,razorpay`, `RAZORPAY_KEY_ID` (must start with `rzp_test_`) and `RAZORPAY_KEY_SECRET` in your environment. Restart the app and use the registration and booking commands above. Keep the secret on the server.

1. A new booking returns PENDING and holds seats for ten minutes. With the same bearer token, POST to `/api/bookings/{id}/payments/order`. The response contains keyId, orderId, currency and amount in paise. Retrying returns the stored order.
2. Supply these fields as key, order_id, currency and amount to [Razorpay Standard Checkout](https://razorpay.com/docs/payments/payment-gateway/web-integration/standard/integration-steps/). This repository provides the backend only.
3. POST `{"paymentId":"pay_...","signature":"..."}` from the Checkout success handler to `/api/bookings/{id}/payments/verify` with the bearer token. Map razorpay_payment_id and razorpay_signature to these fields. Enable auto-capture in the sandbox. The API checks the signature against the stored order and retrieves the payment to validate capture, currency and amount.
4. Expired holds are released every 30 seconds while this profile runs. Paid reservations reject cancellation. Refunds, late captures and webhook reconciliation are outside this sandbox demo. Keep this profile active while holds exist.

## Redis inventory cache

Activate `demo,redis` or `mysql,redis` and configure REDIS_HOST and REDIS_PORT (defaults localhost and 6379). Use a dedicated Redis instance per environment. Listings expire after 15 seconds. Booking, cancellation, payment verification and expiration evict the affected show after commit. A concurrent read or failed eviction may leave stale listings until expiry. Booking always checks locked database rows. Redis outages fall back to the database.

## MySQL and Flyway

The demo and MySQL profiles use the same SQL migrations under `src/main/resources/db/migration`. Flyway creates the schema in V1 and adds an index for pending booking expiry in V2. Hibernate validates the result at startup. Only the demo seeds inventory.

### Start a persistent local database

Stop the demo stack first. Supply a random password and a Base64 JWT signing key in the shell. For example, in PowerShell 7.2 or newer:

```powershell
$env:DB_PASSWORD = [Convert]::ToHexString([Security.Cryptography.RandomNumberGenerator]::GetBytes(24))
$env:JWT_KEY = [Convert]::ToBase64String([Security.Cryptography.RandomNumberGenerator]::GetBytes(32))
docker compose -f compose.yaml -f compose.mysql.yaml up --build
```

Keep these values in a password manager and reuse them for the same volume. The MySQL override is for local development on a private Docker network with database TLS disabled. Use a separate Compose project name when switching between demo and persistent stacks to isolate Redis. For an existing MySQL server, provide an empty database, set SPRING_PROFILES_ACTIVE=mysql, DB_URL, DB_USER, DB_PASSWORD and JWT_KEY. The database user needs permission to create and alter tables and indexes.

### Change the schema

1. Add the next migration, for example `V3__add_movie_release_date.sql`. Leave applied migrations unchanged so Flyway can verify their checksums.
2. Run `bash mvnw verify` or `.\mvnw.cmd verify`. Check startup logs and inspect `SELECT version, description, success FROM flyway_schema_history ORDER BY installed_rank;`.
3. Back up existing databases and test upgrades on a copy. For an older Hibernate-created schema, compare it with V1 before planning a baseline or importing into a fresh database. Automatic baselining is disabled. If a MySQL migration fails, inspect partial changes before restoring or applying a reviewed fix.

Without the razorpay profile, reservations confirm immediately. This is a portfolio demo intended for local use.
