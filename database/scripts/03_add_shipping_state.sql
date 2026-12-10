USE prodavnica_db;

SET @shipping_state_exists = (
    SELECT COUNT(*)
    FROM information_schema.columns
    WHERE table_schema = DATABASE()
      AND table_name = 'orders'
      AND column_name = 'shipping_state'
);
SET @shipping_state_ddl = IF(
    @shipping_state_exists = 0,
    'ALTER TABLE orders ADD COLUMN shipping_state VARCHAR(50) NULL AFTER shipping_city',
    'SELECT 1'
);
PREPARE shipping_state_stmt FROM @shipping_state_ddl;
EXECUTE shipping_state_stmt;
DEALLOCATE PREPARE shipping_state_stmt;

UPDATE orders
SET shipping_state = 'CA'
WHERE id BETWEEN 1 AND 9
  AND UPPER(TRIM(shipping_country)) = 'US';
