<?php
declare(strict_types=1);

require_once __DIR__ . '/dispatch.php';

// Use the authenticated administrator's zone. Never take a zone from the browser.
function requestsForAdmin(mysqli $conn, int $adminId): array
{
    $admin = $conn->execute_query('SELECT zone FROM admins WHERE id = ?', [$adminId])->fetch_assoc();
    if (!$admin || $admin['zone'] === null) {
        return [];
    }

    $query = <<<'SQL'
SELECT p.id, p.latitude, p.longitude, u.name, p.waste_type, p.location, p.status
FROM pickups p
JOIN users u ON p.user_id = u.id
WHERE p.zone = ?
SQL;
    $requests = $conn->execute_query($query, [$admin['zone']])->fetch_all(MYSQLI_ASSOC);
    $drivers = $conn->query('SELECT id, lat, lng FROM drivers')->fetch_all(MYSQLI_ASSOC);
    foreach ($requests as $index => $pickup) {
        $requests[$index]['nearby_drivers_count'] =
            is_numeric($pickup['latitude']) && is_numeric($pickup['longitude'])
            ? count(nearbyDrivers($pickup, $drivers)) : null;
    }
    return $requests;
}
