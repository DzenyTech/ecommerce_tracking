USE prodavnica_db;

-- Keep dangling optional shipment links from breaking ORM reads.
SET @orders_shipment_column_exists = (
    SELECT COUNT(*)
    FROM information_schema.columns
    WHERE table_schema = DATABASE()
      AND table_name = 'orders'
      AND column_name = 'shipment_id'
);
SET @ddl = IF(
    @orders_shipment_column_exists = 0,
    'SELECT 1',
    'UPDATE orders o LEFT JOIN shipments s ON s.id = o.shipment_id SET o.shipment_id = NULL WHERE o.shipment_id IS NOT NULL AND s.id IS NULL'
);
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

UPDATE return_requests r
LEFT JOIN shipments s ON s.id = r.shipment_id
SET r.shipment_id = NULL
WHERE r.shipment_id IS NOT NULL AND s.id IS NULL;

UPDATE return_requests r
LEFT JOIN shipments s ON s.id = r.return_shipment_id
SET r.return_shipment_id = NULL
WHERE r.return_shipment_id IS NOT NULL AND s.id IS NULL;

DELETE r
FROM return_requests r
LEFT JOIN orders o ON o.id = r.order_id
WHERE o.id IS NULL;

-- Notifications have no shipment_id column; only remove genuinely orphaned order links.
DELETE n
FROM notifications n
LEFT JOIN orders o ON o.id = n.order_id
WHERE n.order_id IS NOT NULL AND o.id IS NULL;

SET @shipping_phone_exists = (
    SELECT COUNT(*)
    FROM information_schema.columns
    WHERE table_schema = DATABASE()
      AND table_name = 'orders'
      AND column_name = 'shipping_phone'
);
SET @ddl = IF(
    @shipping_phone_exists = 0,
    'ALTER TABLE orders ADD COLUMN shipping_phone VARCHAR(30) NULL AFTER shipping_name',
    'SELECT 1'
);
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

INSERT IGNORE INTO customers (first_name, last_name, email, phone)
VALUES
    ('Amina', 'Mušić', 'korisnik@prodavnica.ba', '+38761123456'),
    ('Amina', 'Mušić', 'amina@prodavnica.ba', '+38761123456'),
    ('Tarik', 'Hadžić', 'tarik@prodavnica.ba', '+38762123456'),
    ('Lejla', 'Kovačević', 'lejla@prodavnica.ba', '+38763123456'),
    ('Emir', 'Begić', 'emir@prodavnica.ba', '+38764123456');

UPDATE users
SET full_name = 'Amina Mušić'
WHERE email = 'korisnik@prodavnica.ba';

UPDATE users u
JOIN customers c ON c.id = u.customer_id
SET c.first_name = 'Amina',
    c.last_name = 'Mušić',
    c.phone = '+38761123456'
WHERE u.email = 'korisnik@prodavnica.ba';

UPDATE users u
JOIN customers c ON c.email = u.email
SET u.customer_id = c.id
WHERE u.email = 'korisnik@prodavnica.ba'
  AND u.customer_id IS NULL;

INSERT INTO users (full_name, email, password, role, customer_id)
SELECT 'Amina Mušić',
       'korisnik@prodavnica.ba',
       '$2a$10$49a/xlSvnSyyZPRWr3aRBeImzJqf2LGwWYKmIocS0WqYVBjCclL.W',
       'USER',
       c.id
FROM customers c
WHERE c.email = 'korisnik@prodavnica.ba'
  AND NOT EXISTS (
      SELECT 1 FROM users existing WHERE existing.email = 'korisnik@prodavnica.ba'
  )
ON DUPLICATE KEY UPDATE full_name = VALUES(full_name);

INSERT INTO users (full_name, email, password, role, customer_id)
SELECT seed.full_name,
       seed.email,
       '$2a$10$49a/xlSvnSyyZPRWr3aRBeImzJqf2LGwWYKmIocS0WqYVBjCclL.W',
       'USER',
       c.id
FROM (
    SELECT 'Amina Mušić' AS full_name, 'amina@prodavnica.ba' AS email
    UNION ALL SELECT 'Tarik Hadžić', 'tarik@prodavnica.ba'
    UNION ALL SELECT 'Lejla Kovačević', 'lejla@prodavnica.ba'
    UNION ALL SELECT 'Emir Begić', 'emir@prodavnica.ba'
) seed
JOIN customers c ON c.email = seed.email
ON DUPLICATE KEY UPDATE
    full_name = VALUES(full_name),
    role = VALUES(role),
    customer_id = VALUES(customer_id);

UPDATE customers c
JOIN (
    SELECT 'korisnik@prodavnica.ba' AS email, 'Kralja Tvrtka 12' AS street,
           'Sarajevo' AS city, '71000' AS postal_code, '+38761123456' AS phone
    UNION ALL
    SELECT 'amina@prodavnica.ba', 'Zmaja od Bosne 18',
           'Sarajevo', '71000', '+38761123456'
    UNION ALL
    SELECT 'tarik@prodavnica.ba', 'Maršala Tita 5',
           'Tuzla', '75000', '+38762123456'
    UNION ALL
    SELECT 'lejla@prodavnica.ba', 'Bulevar Narodne Revolucije 24',
           'Mostar', '88000', '+38763123456'
    UNION ALL
    SELECT 'emir@prodavnica.ba', 'Titova 24',
           'Zenica', '72000', '+38764123456'
) seed ON seed.email = c.email
SET c.phone = seed.phone;

INSERT INTO addresses (customer_id, street, city, postal_code, country)
SELECT c.id, seed.street, seed.city, seed.postal_code, 'BA'
FROM (
    SELECT 'korisnik@prodavnica.ba' AS email, 'Kralja Tvrtka 12' AS street,
           'Sarajevo' AS city, '71000' AS postal_code
    UNION ALL
    SELECT 'amina@prodavnica.ba', 'Zmaja od Bosne 18', 'Sarajevo', '71000'
    UNION ALL
    SELECT 'tarik@prodavnica.ba', 'Maršala Tita 5', 'Tuzla', '75000'
    UNION ALL
    SELECT 'lejla@prodavnica.ba', 'Bulevar Narodne Revolucije 24', 'Mostar', '88000'
    UNION ALL
    SELECT 'emir@prodavnica.ba', 'Titova 24', 'Zenica', '72000'
) seed
JOIN customers c ON c.email = seed.email
WHERE NOT EXISTS (
    SELECT 1
    FROM addresses existing
    WHERE existing.customer_id = c.id
      AND existing.street = seed.street
);

INSERT INTO products (name, description, price, is_active)
SELECT 'ShopShip Demo Parcel',
       'Test product used by local ShopShip demonstration orders.',
       24.99,
       TRUE
WHERE NOT EXISTS (
    SELECT 1 FROM products WHERE name = 'ShopShip Demo Parcel'
);

INSERT INTO orders (
    customer_id, status, total_amount, shipping_name, shipping_phone,
    shipping_street, shipping_city, shipping_state, shipping_postal_code,
    shipping_country, weight_oz, length_in, width_in, height_in, created_at
)
SELECT c.id, seed.status, p.price, seed.full_name, seed.phone,
       seed.street, seed.city, NULL, seed.postal_code,
       'BA', 16.00, 10.00, 8.00, 4.00,
       CASE WHEN seed.status IN ('DELIVERED', 'RETURN_REQUESTED')
            THEN DATE_SUB(NOW(), INTERVAL 3 DAY)
            ELSE NOW()
       END
FROM (
    SELECT 'amina@prodavnica.ba' AS email, 'Amina Mušić' AS full_name,
           '+38761123456' AS phone, 'Zmaja od Bosne 18' AS street,
           'Sarajevo' AS city, '71000' AS postal_code, 'PENDING' AS status
    UNION ALL
    SELECT 'tarik@prodavnica.ba', 'Tarik Hadžić', '+38762123456',
           'Maršala Tita 5', 'Tuzla', '75000', 'IN_TRANSIT'
    UNION ALL
    SELECT 'lejla@prodavnica.ba', 'Lejla Kovačević', '+38763123456',
           'Bulevar Narodne Revolucije 24', 'Mostar', '88000', 'DELIVERED'
    UNION ALL
    SELECT 'emir@prodavnica.ba', 'Emir Begić', '+38764123456',
           'Titova 24', 'Zenica', '72000', 'RETURN_REQUESTED'
) seed
JOIN customers c ON c.email = seed.email
JOIN products p ON p.name = 'ShopShip Demo Parcel'
WHERE NOT EXISTS (
    SELECT 1
    FROM orders existing
    WHERE existing.customer_id = c.id
      AND existing.shipping_street = seed.street
      AND existing.shipping_city = seed.city
);

INSERT INTO order_items (order_id, product_id, quantity, unit_price)
SELECT o.id, p.id, 1, p.price
FROM orders o
JOIN customers c ON c.id = o.customer_id
JOIN products p ON p.name = 'ShopShip Demo Parcel'
WHERE c.email IN (
    'amina@prodavnica.ba',
    'tarik@prodavnica.ba',
    'lejla@prodavnica.ba',
    'emir@prodavnica.ba'
)
  AND o.shipping_street IN (
      'Zmaja od Bosne 18',
      'Maršala Tita 5',
      'Bulevar Narodne Revolucije 24',
      'Titova 24'
  )
  AND NOT EXISTS (
      SELECT 1 FROM order_items existing WHERE existing.order_id = o.id
  );

INSERT INTO shipments (
    order_id, tracking_code, carrier, service, selected_rate_id,
    tracking_url, label_url, status, is_return, created_at
)
SELECT o.id,
       seed.tracking_code,
       seed.carrier,
       seed.service,
       CONCAT('LOCAL-SEED-', seed.carrier_code),
       CONCAT('/api/shipments/', seed.tracking_code, '/track'),
       NULL,
       seed.status,
       FALSE,
       CASE WHEN seed.status = 'IN_TRANSIT'
            THEN DATE_SUB(NOW(), INTERVAL 1 DAY)
            ELSE DATE_SUB(NOW(), INTERVAL 3 DAY)
       END
FROM (
    SELECT 'tarik@prodavnica.ba' AS email, 'Maršala Tita 5' AS street,
           'BA000000750001' AS tracking_code, 'EuroExpress' AS carrier,
           'EUROEXPRESS' AS carrier_code, 'Standardna dostava' AS service,
           'IN_TRANSIT' AS status
    UNION ALL
    SELECT 'lejla@prodavnica.ba', 'Bulevar Narodne Revolucije 24',
           'BA000000880001', 'BH Pošta', 'BH-POSTA', 'Brza pošta', 'DELIVERED'
    UNION ALL
    SELECT 'emir@prodavnica.ba', 'Titova 24',
           'BA000000720001', 'X Express', 'X-EXPRESS', 'Standardna dostava', 'DELIVERED'
) seed
JOIN customers c ON c.email = seed.email
JOIN orders o ON o.customer_id = c.id AND o.shipping_street = seed.street
WHERE NOT EXISTS (
    SELECT 1
    FROM shipments existing
    WHERE existing.order_id = o.id
      AND existing.is_return = FALSE
      AND existing.tracking_code = seed.tracking_code
);

UPDATE shipments
SET tracking_url = CONCAT('/api/shipments/', id, '/track'),
    label_url = CONCAT('/api/shipments/', id, '/label')
WHERE tracking_code IN ('BA000000750001', 'BA000000880001', 'BA000000720001');

INSERT INTO tracking_events (
    shipment_id, easypost_event_id, status, status_detail, message, event_date
)
SELECT s.id,
       CONCAT('SEED-LOCAL-', s.id, ':', LOWER(s.status)),
       LOWER(s.status),
       CASE WHEN s.status = 'IN_TRANSIT' THEN 'in_transit' ELSE 'delivered' END,
       CASE WHEN s.status = 'IN_TRANSIT'
            THEN 'Local demo parcel is moving through the domestic network.'
            ELSE 'Local demo parcel was delivered.'
       END,
       CASE WHEN s.status = 'IN_TRANSIT'
            THEN DATE_SUB(NOW(), INTERVAL 1 DAY)
            ELSE DATE_SUB(NOW(), INTERVAL 3 DAY)
       END
FROM shipments s
WHERE s.tracking_code IN ('BA000000750001', 'BA000000880001', 'BA000000720001')
  AND NOT EXISTS (
      SELECT 1
      FROM tracking_events existing
      WHERE existing.easypost_event_id = CONCAT('SEED-LOCAL-', s.id, ':', LOWER(s.status))
  );

INSERT INTO return_requests (
    order_id, shipment_id, customer_id, reason, notes, status, requested_at, delivered_at
)
SELECT o.id,
       s.id,
       c.id,
       'Changed my mind',
       'Seeded return request for the local demonstration.',
       'REQUESTED',
       DATE_SUB(NOW(), INTERVAL 1 DAY),
       DATE_SUB(NOW(), INTERVAL 3 DAY)
FROM customers c
JOIN orders o ON o.customer_id = c.id AND o.shipping_street = 'Titova 24'
JOIN shipments s ON s.order_id = o.id
    AND s.tracking_code = 'BA000000720001'
WHERE c.email = 'emir@prodavnica.ba'
  AND NOT EXISTS (
      SELECT 1 FROM return_requests existing WHERE existing.order_id = o.id
  );

INSERT INTO notifications (title, message, type, order_id, is_read, created_at)
SELECT 'New return request',
       CONCAT('A return request was submitted for order #', o.id, ' by Emir Begić.'),
       'RETURN',
       o.id,
       FALSE,
       DATE_SUB(NOW(), INTERVAL 1 DAY)
FROM customers c
JOIN orders o ON o.customer_id = c.id AND o.shipping_street = 'Titova 24'
WHERE c.email = 'emir@prodavnica.ba'
  AND NOT EXISTS (
      SELECT 1
      FROM notifications existing
      WHERE existing.order_id = o.id AND existing.type = 'RETURN'
  );
