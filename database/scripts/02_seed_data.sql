
USE prodavnica_db;

INSERT INTO customers (first_name, last_name, email, phone)
SELECT new_customer.first_name,
       new_customer.last_name,
       new_customer.email,
       new_customer.phone
FROM (
    SELECT 'Amina' AS first_name, 'Mušić' AS last_name,
           'korisnik@prodavnica.ba' AS email, '+38761123456' AS phone
    UNION ALL
    SELECT 'Dzenan', 'Dzeno', 'dzenan@example.com', '+38762222333'
    UNION ALL
    SELECT 'Amel', 'Amelovic', 'amel@example.com', '+38763333444'
) AS new_customer
WHERE NOT EXISTS (
    SELECT 1
    FROM customers existing
    WHERE existing.email = new_customer.email
);

INSERT INTO addresses (customer_id, street, city, postal_code, country)
SELECT c.id, a.street, a.city, a.postal_code, a.country
FROM (
    SELECT 'korisnik@prodavnica.ba' AS email, 'Kralja Tvrtka 12' AS street,
           'Sarajevo' AS city, '71000' AS postal_code,
           'BA' AS country
    UNION ALL
    SELECT 'dzenan@example.com', 'Sarajevska 25',
           'Sarajevo', '71000', 'BA'
    UNION ALL
    SELECT 'amel@example.com', 'Aleja Bosne Srebrene 15',
           'Tuzla', '75000', 'BA'
) AS a
JOIN customers c ON c.email = a.email
WHERE NOT EXISTS (
    SELECT 1 FROM addresses existing
    WHERE existing.customer_id = c.id
      AND existing.street = a.street
);
INSERT INTO products (
    name, description, price,
    default_weight_oz, default_length_in, default_width_in, default_height_in,
    is_active
)
SELECT new_product.name, new_product.description,
       new_product.price,
       new_product.default_weight_oz, new_product.default_length_in,
       new_product.default_width_in, new_product.default_height_in,
       TRUE
FROM (
    SELECT 'Laptop Lenovo' AS name,
           'Lenovo laptop sa 16GB RAM memorije' AS description,
           1299.99 AS price, 80.00 AS default_weight_oz,
           17.00 AS default_length_in, 13.00 AS default_width_in,
           4.00 AS default_height_in
    UNION ALL
    SELECT 'Gaming Mouse',
           'Gaming mis sa 6 dugmadi', 49.99, 16.00, 8.00, 6.00, 4.00
    UNION ALL
    SELECT 'Mechanical Keyboard',
           'Mehanicka tastatura sa RGB osvjetljenjem', 89.99, 40.00, 18.00, 8.00, 3.00
    UNION ALL
    SELECT 'Monitor Samsung',
           '24-inch Full HD monitor', 249.99, 120.00, 26.00, 18.00, 6.00
    UNION ALL
    SELECT 'USB Flash Drive',
           'USB memorija od 64GB', 14.99, 2.00, 5.00, 3.00, 1.00
) AS new_product
WHERE NOT EXISTS (
    SELECT 1
    FROM products existing
    WHERE existing.name = new_product.name
);

INSERT INTO order_items (order_id, product_id, quantity, unit_price)
SELECT o.id, p.id, 1, p.price
FROM orders o
JOIN products p ON p.name = 'Laptop Lenovo'
WHERE o.id IN (1, 2)
  AND o.total_amount = p.price
  AND NOT EXISTS (
      SELECT 1
      FROM order_items existing
      WHERE existing.order_id = o.id
  );