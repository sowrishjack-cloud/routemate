-- RouteMate Idempotent Reference Seed (no fake riders or hardcoded dummy profiles)
-- Uses active database selected by connection / caller.

INSERT INTO `popular_destinations` (`name`, `state`, `description`, `image_tag`, `subtitle`, `region`, `category`)
VALUES
    ('Ooty', 'Tamil Nadu', 'Explore beautiful mountain roads and scenic landscapes.', 'dest_ooty', 'Queen of Hill Stations in the Nilgiris', 'South India', 'Mountain & Hill'),
    ('Coorg', 'Karnataka', 'Enjoy coffee plantations and winding hill roads.', 'dest_coorg', 'Scotland of India with lush coffee estates', 'South India', 'Mountain & Hill'),
    ('Munnar', 'Kerala', 'Discover tea gardens and mountain scenery.', 'dest_munnar', 'Misty tea estates of the Western Ghats', 'South India', 'Mountain & Hill'),
    ('Goa', 'Goa', 'Experience coastal roads and beautiful beaches.', 'dest_goa', 'Coastal highway cruising and beaches', 'West India', 'Coastal'),
    ('Araku Valley', 'Andhra Pradesh', 'Explore scenic valleys and beautiful mountain routes.', 'dest_araku', 'Eastern Ghats coffee valleys and curves', 'South India', 'Mountain & Hill')
ON DUPLICATE KEY UPDATE
    `state` = VALUES(`state`),
    `description` = VALUES(`description`),
    `image_tag` = VALUES(`image_tag`);

INSERT INTO `learning_resources` (`icon`, `title`, `summary`, `category`, `display_order`)
VALUES
    ('🏍️', 'Motorcycle Riding Basics', 'Understand balance, progressive braking, clutch control, and defensive positioning.', 'Beginner Riding', 1),
    ('🛣️', 'Highway Riding Safety', 'Maintain safe following distances, lane discipline, visibility, and protective gear standards.', 'Road Safety', 2),
    ('🧭', 'Long Distance Touring', 'Plan fuel stops, hydration, bike inspection checks, and emergency readiness for multi-day tours.', 'Touring', 3),
    ('👥', 'Group Riding Etiquette', 'Maintain staggered formation, clear hand signals, sweep protocols, and shared convoy pacing.', 'Group Riding', 4)
ON DUPLICATE KEY UPDATE
    `summary` = VALUES(`summary`),
    `category` = VALUES(`category`),
    `display_order` = VALUES(`display_order`);
