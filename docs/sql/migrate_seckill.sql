-- ============================================
-- 阶段 3：套餐秒杀模块 迁移脚本（2026-09-29）
-- 数据库: order_on_campus
-- 内容：
--   1. 秒杀活动表 t_seckill_activity
--   2. t_order 加列 seckill_activity_id + 唯一索引（一人一单 DB 兜底）
--   3. 压测专用菜品（直连 DB 基线对比用）
--   4. 演示活动（NOW() 相对时间：导入后 12 小时内有效）
-- 执行：docker exec -i ooc-mysql mysql -uroot -proot order_on_campus < migrate_seckill.sql
-- 可重复执行（幂等）。
-- ============================================

SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

-- ----------------------------
-- 1. 秒杀活动表
-- ----------------------------
CREATE TABLE IF NOT EXISTS `t_seckill_activity` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '活动ID',
  `name` varchar(100) NOT NULL COMMENT '活动名称',
  `dish_id` bigint NOT NULL COMMENT '关联菜品ID（套餐菜品）',
  `seckill_price` decimal(10, 2) NOT NULL COMMENT '秒杀价',
  `seckill_stock` int NOT NULL COMMENT '秒杀库存（活动配额）',
  `sold` int NOT NULL DEFAULT 0 COMMENT '已抢数量（成功创建订单数）',
  `start_time` datetime NOT NULL COMMENT '开抢时间',
  `end_time` datetime NOT NULL COMMENT '结束时间',
  `status` tinyint NULL DEFAULT 1 COMMENT '状态 1-启用 0-停用',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_dish_id`(`dish_id`) USING BTREE,
  INDEX `idx_time`(`start_time`, `end_time`) USING BTREE,
  INDEX `idx_status`(`status`) USING BTREE,
  CONSTRAINT `t_seckill_activity_ibfk_1` FOREIGN KEY (`dish_id`) REFERENCES `t_dish` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE = InnoDB AUTO_INCREMENT = 1 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '秒杀活动表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- 2. t_order 加秒杀活动列 + 一人一单唯一索引
--    普通订单 seckill_activity_id 为 NULL，
--    MySQL 唯一索引允许多个 NULL → 只约束秒杀订单「一活动一单」
-- ----------------------------
ALTER TABLE `t_order`
  ADD COLUMN `seckill_activity_id` bigint NULL COMMENT '秒杀活动ID（普通订单为NULL）' AFTER `window_id`;

ALTER TABLE `t_order`
  ADD UNIQUE INDEX `uk_seckill_user`(`seckill_activity_id` ASC, `user_id` ASC) USING BTREE;

-- ----------------------------
-- 3. 压测专用菜品（id=27，窗口1，库存50）
--    用于「直连 DB 普通下单」基线压测，测完可下架
-- ----------------------------
INSERT INTO `t_dish` (`id`, `window_id`, `name`, `price`, `image`, `category`, `stock`, `status`, `sales`, `description`, `create_time`, `update_time`)
SELECT 27, 1, '压测专用套餐', 10.00, 'https://picsum.photos/seed/d27/400/300', 'snack', 50, 1, 0, 'JMeter 压测专用，压测后下架', NOW(), NOW()
FROM dual
WHERE NOT EXISTS (SELECT 1 FROM `t_dish` WHERE `id` = 27);

-- ----------------------------
-- 4. 演示活动：冒菜套餐（id=3）限时 5 折 9 元，50 份
--    NOW() 相对时间：导入即开抢，12 小时后结束
-- ----------------------------
INSERT INTO `t_seckill_activity` (`name`, `dish_id`, `seckill_price`, `seckill_stock`, `sold`, `start_time`, `end_time`, `status`)
SELECT '限时特价：冒菜套餐 5 折', 3, 9.00, 50, 0, NOW(), NOW() + INTERVAL 12 HOUR, 1
FROM dual
WHERE NOT EXISTS (SELECT 1 FROM `t_seckill_activity` WHERE `dish_id` = 3 AND `end_time` > NOW());

SET FOREIGN_KEY_CHECKS = 1;
