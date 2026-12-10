USE prodavnica_db;

SET @column_exists = (
    SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'orders' AND column_name = 'weight_oz'
);
SET @ddl = IF(@column_exists = 0, 'ALTER TABLE orders ADD COLUMN weight_oz DECIMAL(10,2) NULL', 'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @column_exists = (
    SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'orders' AND column_name = 'length_in'
);
SET @ddl = IF(@column_exists = 0, 'ALTER TABLE orders ADD COLUMN length_in DECIMAL(10,2) NULL', 'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @column_exists = (
    SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'orders' AND column_name = 'width_in'
);
SET @ddl = IF(@column_exists = 0, 'ALTER TABLE orders ADD COLUMN width_in DECIMAL(10,2) NULL', 'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @column_exists = (
    SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'orders' AND column_name = 'height_in'
);
SET @ddl = IF(@column_exists = 0, 'ALTER TABLE orders ADD COLUMN height_in DECIMAL(10,2) NULL', 'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

CREATE TABLE IF NOT EXISTS users (
    id BIGINT NOT NULL AUTO_INCREMENT,
    full_name VARCHAR(200) NOT NULL,
    email VARCHAR(150) NOT NULL,
    password VARCHAR(100) NOT NULL,
    role VARCHAR(20) NOT NULL,
    customer_id BIGINT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uq_users_email (email),
    UNIQUE KEY uq_users_customer (customer_id),
    CONSTRAINT fk_users_customer FOREIGN KEY (customer_id)
        REFERENCES customers (id) ON DELETE RESTRICT ON UPDATE CASCADE,
    CONSTRAINT chk_users_role CHECK (role IN ('ADMIN', 'USER'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS notifications (
    id BIGINT NOT NULL AUTO_INCREMENT,
    title VARCHAR(200) NOT NULL,
    message TEXT NOT NULL,
    type VARCHAR(40) NOT NULL,
    order_id BIGINT NULL,
    is_read TINYINT(1) NOT NULL DEFAULT 0,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_notifications_created_at (created_at),
    KEY idx_notifications_order (order_id),
    CONSTRAINT fk_notifications_order FOREIGN KEY (order_id)
        REFERENCES orders (id) ON DELETE SET NULL ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

INSERT INTO users (full_name, email, password, role, customer_id)
VALUES (
    'ShopShip Admin',
    'admin@prodavnica.ba',
    '$2a$10$6TX39O96o58t1tc9V5cf3eV4nGQ0AycWdlrAOSp1Qd.nadddGxY8S',
    'ADMIN',
    NULL
)
ON DUPLICATE KEY UPDATE email = VALUES(email);

INSERT INTO users (full_name, email, password, role, customer_id)
SELECT 'Amina Mušić',
       'korisnik@prodavnica.ba',
       '$2a$10$49a/xlSvnSyyZPRWr3aRBeImzJqf2LGwWYKmIocS0WqYVBjCclL.W',
       'USER',
       c.id
FROM customers c
WHERE c.email = 'korisnik@prodavnica.ba'
ON DUPLICATE KEY UPDATE
    full_name = VALUES(full_name),
    role = VALUES(role),
    customer_id = VALUES(customer_id);

SET @column_exists = (
    SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'return_requests' AND column_name = 'shipment_id'
);
SET @ddl = IF(@column_exists = 0, 'ALTER TABLE return_requests ADD COLUMN shipment_id BIGINT NULL', 'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @column_exists = (
    SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'return_requests' AND column_name = 'customer_id'
);
SET @ddl = IF(@column_exists = 0, 'ALTER TABLE return_requests ADD COLUMN customer_id BIGINT NULL', 'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @column_exists = (
    SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'return_requests' AND column_name = 'delivered_at'
);
SET @ddl = IF(@column_exists = 0, 'ALTER TABLE return_requests ADD COLUMN delivered_at DATETIME NULL', 'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @constraint_exists = (
    SELECT COUNT(*) FROM information_schema.table_constraints
    WHERE constraint_schema = DATABASE()
      AND table_name = 'return_requests'
      AND constraint_name = 'fk_return_requests_original_shipment'
);
SET @ddl = IF(@constraint_exists = 0,
    'ALTER TABLE return_requests ADD CONSTRAINT fk_return_requests_original_shipment FOREIGN KEY (shipment_id) REFERENCES shipments (id) ON DELETE RESTRICT ON UPDATE CASCADE',
    'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @constraint_exists = (
    SELECT COUNT(*) FROM information_schema.table_constraints
    WHERE constraint_schema = DATABASE()
      AND table_name = 'return_requests'
      AND constraint_name = 'fk_return_requests_customer'
);
SET @ddl = IF(@constraint_exists = 0,
    'ALTER TABLE return_requests ADD CONSTRAINT fk_return_requests_customer FOREIGN KEY (customer_id) REFERENCES customers (id) ON DELETE RESTRICT ON UPDATE CASCADE',
    'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

UPDATE return_requests r
JOIN shipments return_shipment ON return_shipment.id = r.return_shipment_id
JOIN shipments original_shipment ON original_shipment.id = return_shipment.parent_shipment_id
JOIN orders o ON o.id = r.order_id
SET r.shipment_id = original_shipment.id,
    r.customer_id = o.customer_id
WHERE r.shipment_id IS NULL OR r.customer_id IS NULL;

UPDATE return_requests r
JOIN tracking_events e ON e.shipment_id = r.shipment_id
SET r.delivered_at = (
    SELECT MAX(te.event_date)
    FROM tracking_events te
    WHERE te.shipment_id = r.shipment_id AND LOWER(te.status) = 'delivered'
)
WHERE r.shipment_id IS NOT NULL
  AND r.delivered_at IS NULL
  AND LOWER(e.status) = 'delivered';

UPDATE return_requests r
JOIN orders o ON o.id = r.order_id
SET r.customer_id = o.customer_id
WHERE r.customer_id IS NULL;

UPDATE return_requests r
JOIN orders o ON o.id = r.order_id
SET r.shipment_id = (
        SELECT s.id
        FROM shipments s
        JOIN tracking_events te ON te.shipment_id = s.id
        WHERE s.order_id = o.id
          AND s.is_return = 0
          AND LOWER(te.status) = 'delivered'
        ORDER BY te.event_date DESC
        LIMIT 1
    )
WHERE r.shipment_id IS NULL
  AND EXISTS (
        SELECT 1
        FROM shipments s
        JOIN tracking_events te ON te.shipment_id = s.id
        WHERE s.order_id = o.id
          AND s.is_return = 0
          AND LOWER(te.status) = 'delivered'
    );

UPDATE return_requests r
SET r.delivered_at = (
    SELECT MAX(te.event_date)
    FROM tracking_events te
    WHERE te.shipment_id = r.shipment_id
      AND LOWER(te.status) = 'delivered'
)
WHERE r.shipment_id IS NOT NULL AND r.delivered_at IS NULL;

UPDATE return_requests
SET status = CASE UPPER(status)
    WHEN 'PENDING' THEN 'REQUESTED'
    WHEN 'LABEL_CREATED' THEN 'LABEL_GENERATED'
    ELSE status
END;
