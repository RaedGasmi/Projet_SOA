USE parkingflow;

INSERT INTO parking_spot (id, code, type, hourly_rate, status) VALUES
 (1,  'A-01', 'STANDARD', 2.00, 'OCCUPIED'),
 (2,  'A-02', 'STANDARD', 2.00, 'AVAILABLE'),
 (3,  'A-03', 'STANDARD', 2.00, 'MAINTENANCE'),
 (4,  'B-01', 'ELECTRIC', 3.50, 'OCCUPIED'),
 (5,  'B-02', 'ELECTRIC', 3.50, 'AVAILABLE'),
 (6,  'B-03', 'ELECTRIC', 3.50, 'AVAILABLE'),
 (7,  'C-01', 'PMR',      1.50, 'AVAILABLE'),
 (8,  'C-02', 'PMR',      1.50, 'AVAILABLE'),
 (9,  'V-01', 'VIP',      6.00, 'OCCUPIED'),
 (10, 'V-02', 'VIP',      6.00, 'AVAILABLE');

INSERT INTO vehicle (id, license_plate, vehicle_type, has_subscription) VALUES
 (1, '123-TUN-4567', 'CAR',          FALSE),
 (2, '245-TUN-8812', 'ELECTRIC_CAR', TRUE),
 (3, '87-TUN-1203',  'MOTORCYCLE',   FALSE),
 (4, '310-TUN-9054', 'CAR',          TRUE),
 (5, '152-TUN-3321', 'ELECTRIC_CAR', FALSE),
 (6, '401-TUN-7789', 'CAR',          FALSE);

INSERT INTO parking_ticket (id, spot_id, vehicle_id, entry_time, exit_time, amount_paid, status) VALUES
 (1, 1, 1, '2026-12-04 08:00:00', NULL, 0.00, 'OPEN'),
 (2, 4, 2, '2026-12-04 09:15:00', NULL, 0.00, 'OPEN'),
 (3, 9, 4, '2026-12-04 07:30:00', NULL, 0.00, 'OPEN'),
 (4, 2, 3,  '2026-12-03 10:00:00', '2026-12-03 12:30:00',  6.00, 'CLOSED'),
 (5, 5, 5,  '2026-12-03 14:00:00', '2026-12-03 15:10:00',  7.00, 'CLOSED'),
 (6, 7, 6, '2026-12-02 11:00:00', NULL, 0.00, 'CANCELLED'),
 (7, 10, 4, '2026-12-02 08:00:00', '2026-12-02 11:20:00', 19.20, 'CLOSED');
