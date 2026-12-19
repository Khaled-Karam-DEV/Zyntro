-- Promote Smartwatches into its own Level 1 root department separate from Smartphones.
UPDATE mega_menu_nodes
SET parent_id = NULL,
    sort_order = 2,
    item_count = 20,
    icon_key = 'smartwatch'
WHERE slug = 'smartwatches';

UPDATE mega_menu_nodes SET sort_order = 1, item_count = 20 WHERE slug = 'phones' AND parent_id IS NULL;
UPDATE mega_menu_nodes SET sort_order = 3 WHERE slug = 'laptops' AND parent_id IS NULL;
UPDATE mega_menu_nodes SET sort_order = 4 WHERE slug = 'tvs' AND parent_id IS NULL;
UPDATE mega_menu_nodes SET sort_order = 5 WHERE slug = 'appliances' AND parent_id IS NULL;
UPDATE mega_menu_nodes SET sort_order = 6 WHERE slug = 'audio' AND parent_id IS NULL;
UPDATE mega_menu_nodes SET sort_order = 7 WHERE slug = 'gaming' AND parent_id IS NULL;
