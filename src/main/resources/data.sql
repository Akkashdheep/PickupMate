INSERT INTO demo_pickups (id, material, zone, latitude, longitude, status) VALUES
 (101, 'Paper & cardboard', 'North', 10.000, 78.100, 'PENDING'),
 (102, 'Glass bottles', 'South', 9.900, 78.100, 'PENDING'),
 (103, 'Plastic containers', 'North', 10.020, 78.100, 'PENDING'),
 (104, 'Metal scraps', 'East', 9.950, 78.300, 'PENDING');

INSERT INTO demo_drivers (id, label, latitude, longitude, available) VALUES
 (1, 'Driver 01', 10.000, 78.100, FALSE),
 (2, 'Driver 02', 10.008, 78.100, TRUE),
 (3, 'Driver 03', 10.025, 78.100, TRUE),
 (4, 'Driver 04', 9.915, 78.102, TRUE);
