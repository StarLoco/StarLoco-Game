USE starloco_game;

-- Remove alignment requirements from Pandala village shields.
UPDATE item_template SET conditions = '' WHERE id = 9004; -- Bouclier Akwadala
UPDATE item_template SET conditions = '' WHERE id = 9030; -- Bouclier Aerdala
UPDATE item_template SET conditions = '' WHERE id = 9029; -- Bouclier Feudala
UPDATE item_template SET conditions = '' WHERE id = 9028; -- Bouclier Terrdala
