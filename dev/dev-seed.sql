-- =============================================================================
-- LOCAL TEST DATA ONLY. Never run this on a shared or live database.
-- Run it once in pgAdmin (Query Tool on udgir_fashion_db) to try the product APIs.
-- Safe to run twice: existing rows are left alone.
--
-- Creates:
--   users     9001 admin, 9002 merchant A owner, 9003 merchant B owner, 9004 customer
--   merchants 9010 "Store A" (ACTIVE), 9020 "Store B" (ACTIVE)
--   categories 9100 Clothing > 9101 Kurtas (size chart required)
--              9200 Beauty   > 9201 Lipstick
--
-- Then just call the APIs; there is no login yet. Merchant APIs run as 9002 and admin APIs as 9001
-- (change them under app.local-user in application-local.yaml).
-- =============================================================================

INSERT INTO app_user (id, phone, first_name, role) VALUES
  (9001, '9999000001', 'Admin',    'ADMIN'),
  (9002, '9999000002', 'Owner A',  'MERCHANT'),
  (9003, '9999000003', 'Owner B',  'MERCHANT'),
  (9004, '9999000004', 'Customer', 'CUSTOMER')
ON CONFLICT (id) DO NOTHING;

INSERT INTO merchant (id, user_id, store_name, status) VALUES
  (9010, 9002, 'Store A', 'ACTIVE'),
  (9020, 9003, 'Store B', 'ACTIVE')
ON CONFLICT (id) DO NOTHING;

INSERT INTO category (id, parent_id, name, slug, requires_size_chart, is_returnable, default_hsn) VALUES
  (9100, NULL, 'Clothing', 'clothing', false, true,  NULL),
  (9101, 9100, 'Kurtas',   'kurtas',   true,  true,  '6211'),
  (9200, NULL, 'Beauty',   'beauty',   false, false, NULL),
  (9201, 9200, 'Lipstick', 'lipstick', false, false, '3304')
ON CONFLICT (id) DO NOTHING;

INSERT INTO category_attribute (category_id, code, label, is_variant_axis, is_required, allowed_values, sort_order) VALUES
  (9100, 'size',      'Size',      true,  true,  '["XS","S","M","L","XL","XXL"]', 1),
  (9100, 'color',     'Color',     true,  true,  NULL, 2),
  (9101, 'fabric',    'Fabric',    false, true,  '["Cotton","Silk","Rayon","Linen"]', 3),
  (9101, 'fit',       'Fit',       false, false, '["Regular","Slim","Loose"]', 4),
  (9200, 'shade',     'Shade',     true,  true,  NULL, 1),
  (9200, 'skin_type', 'Skin type', false, false, NULL, 2)
ON CONFLICT (category_id, code) DO NOTHING;

-- The rows above use fixed ids, so move each id counter past them.
SELECT setval(pg_get_serial_sequence('app_user', 'id'), (SELECT max(id) FROM app_user));
SELECT setval(pg_get_serial_sequence('merchant', 'id'), (SELECT max(id) FROM merchant));
SELECT setval(pg_get_serial_sequence('category', 'id'), (SELECT max(id) FROM category));
