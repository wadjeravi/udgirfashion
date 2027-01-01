-- Marathi name shown under the English one in the app.
ALTER TABLE category ADD COLUMN name_mr VARCHAR(80);

-- Home page categories. The app has built-in pictures for these slugs, so do not rename them.
INSERT INTO category (slug, name, name_mr, sort_order) VALUES
 ('saree',       'Saree',           'साडी',              10),
 ('kids',        'Kids',            'मुलांचे कपडे',        20),
 ('jeans',       'Jeans',           'जीन्स',              30),
 ('tshirts',     'T-Shirts',        'टी-शर्ट',             40),
 ('kurta',       'Kurta',           'कुर्ता',              50),
 ('trousers',    'Trousers',        'पॅन्ट',               60),
 ('traditional', 'Traditional',     'पारंपरिक कपडे',       70),
 ('beauty',      'Beauty Products', 'सौंदर्य प्रसाधने',      80),
 ('lipsticks',   'Lipsticks',       'लिपस्टिक',           90)
ON CONFLICT (slug) DO UPDATE SET name_mr = EXCLUDED.name_mr;
