-- Optional sample data for PostgreSQL database 'rental'.
-- 1. First run src/app/shared/db/schema.sql.
-- 2. Register an account via the UI (e.g. admin@shop.local), then run the UPDATE below to make it ADMIN.

BEGIN;

INSERT INTO categories (category_name, description) VALUES
    ('Outerwear', 'Jackets, blazers and coats'),
    ('Dress', 'Evening and casual dresses'),
    ('Suit', 'Two-piece and three-piece suits'),
    ('Áo dài', 'Traditional Vietnamese áo dài'),
    ('Skirt', 'Midi and pleated skirts')
ON CONFLICT (category_name) DO NOTHING;

INSERT INTO clothing_items (category_id, name, size, color, rental_price, stock_quantity, active)
SELECT c.category_id, v.name, v.size, v.color, v.rental_price, v.stock_quantity, TRUE
FROM (VALUES
    ('Outerwear', 'Olive linen jacket', 'M', 'Olive', 120000.00, 3),
    ('Dress', 'Silk slip dress', 'S', 'Champagne', 180000.00, 2),
    ('Suit', 'Charcoal two-piece suit', 'L', 'Charcoal', 250000.00, 2),
    ('Áo dài', 'Ivory áo dài', 'M', 'Ivory', 220000.00, 2),
    ('Skirt', 'Pleated midi skirt', 'S', 'Beige', 90000.00, 4),
    ('Outerwear', 'Navy dinner jacket', 'L', 'Navy', 160000.00, 2)
) AS v(cat_name, name, size, color, rental_price, stock_quantity)
JOIN categories c ON c.category_name = v.cat_name
WHERE NOT EXISTS (
    SELECT 1 FROM clothing_items ci WHERE ci.name = v.name AND ci.size = v.size
);

-- After registering admin@shop.local via the UI, run this to grant ADMIN role:
UPDATE users SET role = 'ADMIN' WHERE email = 'admin@shop.local';

COMMIT;
