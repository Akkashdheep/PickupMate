# PickupMate

**Review branch:** [PickupMate 2.0 material matching slice](MARKETPLACE.md) adds a separate sample marketplace. The original dispatch demo below is unchanged.

A dispatch desk for waste collection requests. An operator can filter by zone and status, assign the closest available driver within 5 km and see assignments from another browser tab.

**Java 21 · Spring Boot · Spring Data JPA · REST · Server-sent events · PHP · MySQL**

The [original PHP implementation](#php-and-mysql) counted nearby drivers. The Java demo is a new implementation that adds automatic assignment, availability checks and live status updates. Both use straight-line distance, so the nearest driver may have a longer road route.

![PickupMate showing a driver assignment and pending requests](docs/dispatch.png)

## Run the Java demo

Use JDK 21 and Maven 3.9 or newer. From the repository root, run

```sh
mvn spring-boot:run
```

Open [the dispatch desk](http://127.0.0.1:8081) in two tabs. It runs on an in-memory H2 database with synthetic coordinates. Restart to reset the four requests. No map key, login or external service is required.

- Assign **#101** in the first tab. Driver 01 is closer but unavailable. Driver 02 should appear in both tabs.
- In the second tab select **North** and **Pending**. Only **#103** should remain.
- Switch to **East** and try **#104**. There is no available driver in range, so the request stays pending.

## Under the hood

| Request | Behaviour |
| --- | --- |
| `GET /api/pickups?zone=North&status=PENDING` | Combines optional filters using JPA specifications. |
| `POST /api/pickups/101/assign` | Locks the request and available drivers, then selects by distance and driver ID. A retry returns the existing assignment. |
| `GET /api/pickups/events` | Streams assignment IDs after commit. Each tab reloads its own filtered list. |

Start with [Dispatch.java](src/main/java/dev/pickupmate/Dispatch.java) for matching or [DispatchApi.java](src/main/java/dev/pickupmate/DispatchApi.java) for the event stream. Run `mvn test` for [distance, assignment, filtering and no-match checks](src/test/java/dev/pickupmate/DispatchTests.java).

**Trade-off.** Locking all available drivers is simple for this small demo. A larger fleet would benefit from a spatial index to narrow the candidates before locking. This local demo has no authentication and should use sample data only.

### Optional MySQL setup

Use a fresh demo database. Set `DISPATCH_DB_URL` to its JDBC URL and set `DISPATCH_DB_USER` and `DISPATCH_DB_PASSWORD` locally. Run `mvn spring-boot:run -Dspring-boot.run.profiles=mysql`. Hibernate creates the tables. Load [data.sql](src/main/resources/data.sql) once for the example requests. Use a database separate from the original PHP application.

## PHP and MySQL

The original admin dashboard looked up each administrator’s zone, joined pickups to users and counted drivers within 5 km. The functions here are extracted from that implementation. The distance calculation uses the Haversine formula, so the result is a straight-line estimate, not a driving route.

- [Dispatch logic](php/dispatch.php) compares coordinates, skips missing driver locations and lists candidates by distance.
- [Zone query](php/requests.php) uses the signed-in administrator’s ID and a parameterized MySQL query. It expects the original application tables and an existing MySQLi connection.

Run the [five checks](php/test.php) from the repository root with PHP 8.2 or later. These checks use synthetic coordinates and need no database or API keys.

```sh
php php/test.php
```

The PHP files focus on the matching logic. They do not include the login pages, uploaded photos or external messaging integrations.
