<?php
declare(strict_types=1);

require_once __DIR__ . '/dispatch.php';

function check(bool $condition, string $name): void
{
    if (!$condition) {
        throw new RuntimeException($name);
    }
    echo "PASS  $name\n";
}

$point = ['latitude' => 0, 'longitude' => 0];
$drivers = [
    ['id' => 3, 'lat' => 0.03, 'lng' => 0],
    ['id' => 1, 'lat' => 0, 'lng' => 0.01],
    ['id' => 4, 'lat' => 0.06, 'lng' => 0],
    ['id' => 2, 'lat' => null, 'lng' => 0],
];

check(getDistance(0, 0, 0, 0) == 0, 'Same location');
check(abs(getDistance(0, 0, 1, 0) - 111.195) < 0.001, 'One degree of latitude');
check(array_column(nearbyDrivers($point, $drivers), 'id') === [1, 3], 'Five km cutoff and distance order');
check(nearbyDrivers($point, $drivers, 0.5) === [], 'No match and no placeholder at zero');
check(count(nearbyDrivers($point, $drivers, getDistance(0, 0, 0, 0.01))) === 1, 'Inclusive boundary');
