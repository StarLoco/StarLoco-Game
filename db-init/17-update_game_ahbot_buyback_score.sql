SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

-- ----------------------------
-- Table structure for ahbot
-- ----------------------------
DROP TABLE IF EXISTS `ahbot`;
CREATE TABLE `ahbot`  (
  `id` int UNSIGNED NOT NULL,
  `avgPrice` bigint UNSIGNED NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_general_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for ahbot_bbs
-- ----------------------------
DROP TABLE IF EXISTS `ahbot_bbs`;
CREATE TABLE `ahbot_bbs`  (
  `templateId` int NOT NULL,
  `score` int NOT NULL DEFAULT 0,
  PRIMARY KEY (`templateId`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8 COLLATE = utf8_general_ci ROW_FORMAT = Dynamic;

SET FOREIGN_KEY_CHECKS = 1;