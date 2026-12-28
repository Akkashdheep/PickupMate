<?php
declare(strict_types=1);

// Extracted from manage_requests.php. All distances are in kilometres.
// Function to calculate the distance between two lat/lng points
function getDistance($lat1, $lng1, $lat2, $lng2) {
    $earthRadius = 6371; // Earth radius in kilometers

    $dLat = deg2rad($lat2 - $lat1);
    $dLng = deg2rad($lng2 - $lng1);

    $a = sin($dLat / 2) * sin($dLat / 2) +
         cos(deg2rad($lat1)) * cos(deg2rad($lat2)) *
         sin($dLng / 2) * sin($dLng / 2);
    $a = max(0.0, min(1.0, $a)); // Round-off near antipodal points
    $c = 2 * atan2(sqrt($a), sqrt(1 - $a));

    return $earthRadius * $c; // Distance in kilometers
}

function nearbyDrivers(array $pickup, array $drivers, float $radius = 5.0): array
{
    $matches = [];
    foreach ($drivers as $driver) {
        if (!is_numeric($driver['lat'] ?? null) || !is_numeric($driver['lng'] ?? null)) {
            continue;
        }
        if (abs($driver['lat']) > 90 || abs($driver['lng']) > 180) {
            continue;
        }
        $km = getDistance($pickup['latitude'], $pickup['longitude'], $driver['lat'], $driver['lng']);
        if ($km <= $radius) {
            $matches[] = ['id' => $driver['id'], 'km' => $km];
        }
    }
    usort($matches, fn($a, $b) => [$a['km'], $a['id']] <=> [$b['km'], $b['id']]);
    return $matches;
}
