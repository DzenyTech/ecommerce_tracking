
USE prodavnica_db;

INSERT INTO customers (first_name, last_name, email, phone)
SELECT new_customer.first_name,
       new_customer.last_name,
       new_customer.email,
       new_customer.phone
FROM (
    SELECT 'Hamo' AS first_name, 'Hamic' AS last_name,
           'hamo@example.com' AS email, '+38761111222' AS phone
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
    SELECT 'hamo@example.com' AS email, 'Marsala Tita 10' AS street,
           'Zenica' AS city, '72000' AS postal_code,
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
    SELECT 1 FROM addresses existing
    WHERE existing.customer_id = c.id
      AND existing.street = a.street
);
INSERT INTO products (name, description, price, is_active)
SELECT new_product.name, new_product.description,
       new_product.price, TRUE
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
) AS new_product
WHERE NOT EXISTS (
    SELECT 1
    FROM products existing
    WHERE existing.name = new_product.name
);