USE prodavnica_db;

SET @column_exists = (
    SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'products'
      AND column_name = 'default_weight_oz'
);
SET @ddl = IF(@column_exists = 0,
    'ALTER TABLE products ADD COLUMN default_weight_oz DECIMAL(10,2) NULL AFTER price',
    'SELECT 1');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @column_exists = (
    SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'products'
      AND column_name = 'default_length_in'
);
SET @ddl = IF(@column_exists = 0,
    'ALTER TABLE products ADD COLUMN default_length_in DECIMAL(10,2) NULL AFTER default_weight_oz',
    'SELECT 1');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @column_exists = (
    SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'products'
      AND column_name = 'default_width_in'
);
SET @ddl = IF(@column_exists = 0,
    'ALTER TABLE products ADD COLUMN default_width_in DECIMAL(10,2) NULL AFTER default_length_in',
    'SELECT 1');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @column_exists = (
    SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'products'
      AND column_name = 'default_height_in'
);
SET @ddl = IF(@column_exists = 0,
    'ALTER TABLE products ADD COLUMN default_height_in DECIMAL(10,2) NULL AFTER default_width_in',
    'SELECT 1');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

UPDATE products
SET default_weight_oz = COALESCE(default_weight_oz, 80.00),
    default_length_in = COALESCE(default_length_in, 17.00),
    default_width_in = COALESCE(default_width_in, 13.00),
    default_height_in = COALESCE(default_height_in, 4.00)
WHERE name = 'Laptop Lenovo';

UPDATE products
SET default_weight_oz = COALESCE(default_weight_oz, 16.00),
    default_length_in = COALESCE(default_length_in, 8.00),
    default_width_in = COALESCE(default_width_in, 6.00),
    default_height_in = COALESCE(default_height_in, 4.00)
WHERE name = 'Gaming Mouse';

UPDATE products
SET default_weight_oz = COALESCE(default_weight_oz, 40.00),
    default_length_in = COALESCE(default_length_in, 18.00),
    default_width_in = COALESCE(default_width_in, 8.00),
    default_height_in = COALESCE(default_height_in, 3.00)
WHERE name = 'Mechanical Keyboard';

UPDATE products
SET default_weight_oz = COALESCE(default_weight_oz, 120.00),
    default_length_in = COALESCE(default_length_in, 26.00),
    default_width_in = COALESCE(default_width_in, 18.00),
    default_height_in = COALESCE(default_height_in, 6.00)
WHERE name = 'Monitor Samsung';

UPDATE products
SET default_weight_oz = COALESCE(default_weight_oz, 2.00),
    default_length_in = COALESCE(default_length_in, 5.00),
    default_width_in = COALESCE(default_width_in, 3.00),
    default_height_in = COALESCE(default_height_in, 1.00)
WHERE name = 'USB Flash Drive';

UPDATE products
SET default_weight_oz = COALESCE(default_weight_oz, 16.00),
    default_length_in = COALESCE(default_length_in, 10.00),
    default_width_in = COALESCE(default_width_in, 8.00),
    default_height_in = COALESCE(default_height_in, 4.00)
WHERE name = 'ShopShip Demo Parcel';
