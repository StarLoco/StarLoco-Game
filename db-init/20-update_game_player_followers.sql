USE starloco_game;

CREATE TABLE IF NOT EXISTS `player_followers` (
  `id` INT NOT NULL AUTO_INCREMENT,
  `master_player_id` INT NOT NULL,
  `account_name` VARCHAR(64) NOT NULL,
  `account_password` VARCHAR(128) NOT NULL,
  `character_name` VARCHAR(64) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uniq_player_followers_master_account` (`master_player_id`, `account_name`),
  KEY `idx_player_followers_master` (`master_player_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
