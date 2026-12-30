# ShowSpot

A Java 17 and Spring Boot reservation API for a cinema. Try booking the same seat from two terminals. One request should create a reservation and the other should receive HTTP 409.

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

## MySQL and scope

For a separate local MySQL database, activate the `mysql` Spring profile and supply `DB_URL`, `DB_USER` and `DB_PASSWORD` through the environment. Schema validation is the default. For a **new disposable database only**, set `DDL_MODE=create` for the first launch, then unset it. This recreates tables. MySQL has no demo seed. Existing schemas need migration for generated IDs, relationships and enum storage.

This is a local portfolio demo. Reservations confirm immediately without collecting payment. Before public deployment, add versioned migrations and concurrency tests against the target MySQL version.
