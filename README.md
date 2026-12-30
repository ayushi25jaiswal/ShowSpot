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
$credentials = '{"email":"demo@example.org","password":"example-demo-only"}'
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

POST the same credentials to `/api/auth/login` for a new token after 30 minutes. Accounts use BCrypt. The demo generates a signing key on startup. Set `JWT_KEY` to a Base64 encoding of 32 random bytes for MySQL. Keep keys outside Git.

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

## MySQL and scope

For a separate local MySQL database, activate the `mysql` Spring profile and supply `DB_URL`, `DB_USER` and `DB_PASSWORD` through the environment. Schema validation is the default. For a **new disposable database only**, set `DDL_MODE=create` for the first launch, then unset it. This recreates tables. MySQL has no demo seed. Existing schemas need migration for generated IDs, relationships and enum storage.

This is a local portfolio demo. Without the razorpay profile, reservations confirm immediately without collecting payment. Before public deployment, add versioned migrations and concurrency tests against the target MySQL version.
