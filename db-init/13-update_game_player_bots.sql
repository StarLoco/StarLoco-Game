CREATE TABLE IF NOT EXISTS `player_bots` (
  `id` INT NOT NULL AUTO_INCREMENT,
  `enabled` TINYINT(1) NOT NULL DEFAULT 1,
  `account_name` VARCHAR(64) NOT NULL,
  `character_name` VARCHAR(64) NOT NULL,
  `spawn_map_id` INT DEFAULT NULL,
  `spawn_cell_id` INT DEFAULT NULL,
  `ai_profile` VARCHAR(64) NOT NULL DEFAULT 'default',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uniq_player_bot` (`account_name`, `character_name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
