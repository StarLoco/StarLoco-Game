SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

-- ----------------------------
-- Table structure for world_player_presets
-- ----------------------------
DROP TABLE IF EXISTS `world_player_presets`;
CREATE TABLE `world_player_presets`  (
  `player_id` int NOT NULL,
  `slot_id` tinyint NOT NULL,
  `icon_id` int NOT NULL DEFAULT 0,
  `name` varchar(30) CHARACTER SET utf8 COLLATE utf8_general_ci NOT NULL DEFAULT '',
  `items` text CHARACTER SET latin1 COLLATE latin1_swedish_ci NOT NULL,
  `server` int NOT NULL DEFAULT 0,
  PRIMARY KEY (`player_id`, `slot_id`, `server`) USING BTREE
) ENGINE = MyISAM CHARACTER SET = utf8 COLLATE = utf8_general_ci ROW_FORMAT = DYNAMIC;

SET FOREIGN_KEY_CHECKS = 1;
