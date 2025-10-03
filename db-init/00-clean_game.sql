SET FOREIGN_KEY_CHECKS = 0;

TRUNCATE TABLE auctions;
TRUNCATE TABLE guild_members;
TRUNCATE TABLE hdvs_items;
TRUNCATE TABLE heroic_mobs_groups;
TRUNCATE TABLE heroic_mobs_groups_fix;
TRUNCATE TABLE percepteurs;
TRUNCATE TABLE prismes;
TRUNCATE TABLE banks;
TRUNCATE TABLE gifts;
TRUNCATE TABLE player_bots;
TRUNCATE TABLE quest_progress;


UPDATE coffres
SET object = '',
    kamas = 0,
    `key` = '-',
    owner_id = 0;


UPDATE houses
SET owner_id = 0,
    guild_id = 0,
    access = 0,
    `key` = '-',
    guild_rights = 0;


SET FOREIGN_KEY_CHECKS = 1;