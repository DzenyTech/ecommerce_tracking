
USE prodavnica_db;


INSERT INTO customers (first_name, last_name, email, phone)
SELECT n.first_name, n.last_name, n.email, n.phone
FROM (
         SELECT 'Hamo' AS first_name, 'Hamic' AS last_name,
                'hamo@example.com' AS email, '+38761111222' AS phone
         UNION ALL
         SELECT 'Dzenan', 'Dzeno', 'dzenan@example.com', '+38762222333'
         UNION ALL
         SELECT 'Amel', 'Amelovic', 'amel@example.com', '+38763333444'
     ) AS n
WHERE NOT EXISTS (
    SELECT 1 FROM customers c WHERE c.email = n.email
);


-- =========================================
-- 2. ADRESE
-- =========================================

INSERT INTO addresses (customer_id, street, city, postal_code, country)
SELECT c.id, a.street, a.city, a.postal_code, a.country
FROM (
         SELECT 'hamo@example.com' AS email,
                'Marsala Tita 10' AS street,
                'Zenica' AS city,
                '72000' AS postal_code,
                'Bosnia and Herzegovina' AS country
         UNION ALL
         SELECT 'dzenan@example.com', 'Sarajevska 25',
                'Sarajevo', '71000', 'Bosnia and Herzegovina'
         UNION ALL
         SELECT 'amel@example.com', 'Aleja Bosne Srebrene 15',
                'Tuzla', '75000', 'Bosnia and Herzegovina'
     ) AS a
         JOIN customers c ON c.email = a.email
WHERE NOT EXISTS (
    SELECT 1
    FROM addresses existing
    WHERE existing.customer_id = c.id
      AND existing.street = a.street
);



INSERT INTO products (name, description, price, is_active)
SELECT n.name, n.description, n.price, TRUE
FROM (
         SELECT 'Laptop Lenovo' AS name,
                'Lenovo laptop sa 16GB RAM memorije' AS description,
                1299.99 AS price
         UNION ALL
         SELECT 'Gaming Mouse',
                'Gaming mis sa 6 dugmadi', 49.99
         UNION ALL
         SELECT 'Mechanical Keyboard',
                'Mehanicka tastatura sa RGB osvjetljenjem', 89.99
         UNION ALL
         SELECT 'Monitor Samsung',
                '24-inch Full HD monitor', 249.99
         UNION ALL
         SELECT 'USB Flash Drive',
                'USB memorija od 64GB', 14.99
     ) AS n
WHERE NOT EXISTS (
    SELECT 1 FROM products p WHERE p.name = n.name
);




INSERT INTO orders (
    customer_id,
    status,
    total_amount,
    shipping_name,
    shipping_street,
    shipping_city,
    shipping_postal_code,
    shipping_country
)
SELECT
    c.id,
    'CREATED',
    1349.98,
    'Hamo Hamic',
    'Marsala Tita 10',
    'Zenica',
    '72000',
    'Bosnia and Herzegovina'
FROM customers c
WHERE c.email = 'hamo@example.com'
  AND EXISTS (
    SELECT 1 FROM products
    WHERE name = 'Laptop Lenovo'
)
  AND EXISTS (
    SELECT 1 FROM products
    WHERE name = 'Gaming Mouse'
)
  AND NOT EXISTS (
    SELECT 1
    FROM orders o
    WHERE o.customer_id = c.id
      AND o.status = 'CREATED'
      AND o.shipping_street = 'Marsala Tita 10'
      AND o.total_amount = 1349.98
);



SET @seed_order_id = (
    SELECT o.id
    FROM orders o
    JOIN customers c ON c.id = o.customer_id
    WHERE c.email = 'hamo@example.com'
      AND o.status = 'CREATED'
      AND o.shipping_street = 'Marsala Tita 10'
      AND o.total_amount = 1349.98
    ORDER BY o.id
    LIMIT 1
);

INSERT INTO order_items (
    order_id,
    product_id,
    quantity,
    unit_price
)
SELECT
    @seed_order_id,
    p.id,
    1,
    p.price
FROM products p
WHERE p.name IN ('Laptop Lenovo', 'Gaming Mouse')
  AND @seed_order_id IS NOT NULL
  AND NOT EXISTS (
    SELECT 1
    FROM order_items oi
    WHERE oi.order_id = @seed_order_id
      AND oi.product_id = p.id
);
