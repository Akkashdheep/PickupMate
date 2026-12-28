# PickupMate

A waste collection project for matching pickup requests with drivers near a collection point.

## PHP and MySQL

The original admin dashboard looked up each administrator’s zone, joined pickups to users and counted drivers within 5 km. The functions here are extracted from that implementation. The distance calculation uses the Haversine formula, so the result is a straight-line estimate, not a driving route.

- [Dispatch logic](php/dispatch.php) compares coordinates, skips missing driver locations and lists candidates by distance.
- [Zone query](php/requests.php) uses the signed-in administrator’s ID and a parameterized MySQL query. It expects the original application tables and an existing MySQLi connection.

Run the [five checks](php/test.php) from the repository root with PHP 8.2 or later. These checks use synthetic coordinates and need no database or API keys.

```sh
php php/test.php
```

The PHP files focus on the matching logic. They do not include the login pages, uploaded photos or external messaging integrations.
