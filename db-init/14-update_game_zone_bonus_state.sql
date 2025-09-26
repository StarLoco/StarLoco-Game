USE starloco_game;

CREATE TABLE IF NOT EXISTS `zone_bonus_state` (
  `sub_area_id` INT NOT NULL,
  `multiplier` DOUBLE NOT NULL,
  `expires_at` BIGINT NOT NULL,
  `updated_at` TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`sub_area_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8;
