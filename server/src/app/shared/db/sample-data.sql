-- Optional sample data for the rental desk. Run after schema.sql.
-- Safe to run more than once: rows that already exist are skipped.

BEGIN;

INSERT INTO categories (category_name, description) VALUES
    ('Outerwear', 'Jackets and coats'),
    ('Dress', 'Dresses for events'),
    ('Suit', 'Suits and formal sets'),
    ('Áo dài', 'Traditional Vietnamese dress'),
    ('Skirt', 'Skirts')
ON CONFLICT (category_name) DO NOTHING;

INSERT INTO clothing_items (category_id, name, size, color, rental_price, stock_quantity)
SELECT c.category_id, v.name, v.size, v.color, v.price, v.stock
FROM (VALUES
    (1, 'Outerwear', 'Olive linen jacket', 'M', 'Olive', 120000, 1),
    (2, 'Dress', 'Silk slip dress', 'S', 'Champagne', 180000, 1),
    (3, 'Suit', 'Charcoal two-piece suit', 'L', 'Charcoal', 250000, 1),
    (4, 'Áo dài', 'Ivory áo dài', 'M', 'Ivory', 220000, 1),
    (5, 'Skirt', 'Pleated midi skirt', 'S', 'Navy', 90000, 1),
    (6, 'Outerwear', 'Navy dinner jacket', 'L', 'Navy', 160000, 1)
) AS v(n, category, name, size, color, price, stock)
JOIN categories c ON c.category_name = v.category
WHERE NOT EXISTS (
    SELECT 1 FROM clothing_items ci WHERE ci.name = v.name AND ci.size = v.size
)
ORDER BY v.n;

-- Customers added at the desk have a name and phone only (no email or password).
INSERT INTO customers (full_name, phone)
SELECT 'Mai Nguyen', '0900000001'
WHERE NOT EXISTS (SELECT 1 FROM customers WHERE phone = '0900000001');

INSERT INTO customers (full_name, phone)
SELECT 'An Le', '0900000002'
WHERE NOT EXISTS (SELECT 1 FROM customers WHERE phone = '0900000002');

COMMIT;
