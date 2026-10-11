-- ============================================
-- 阶段 3 补丁：秒杀「取消后可重新参与」（2026-10-07）
-- 数据库: order_on_campus
-- 背景：
--   一人一单唯一索引 uk_seckill_user(seckill_activity_id, user_id) 是硬约束；
--   手动取消是软取消（status=4，行保留），已取消的行仍占着索引槽位 →
--   取消后重抢时异步落库撞唯一索引，出现「抢购成功但订单不生成」。
-- 方案：
--   MySQL 没有「部分索引」，用「生成列 + 唯一索引」模拟：
--   seckill_active = 1（非取消的秒杀单，占用唯一性）；NULL（已取消，不参与唯一约束）。
--   status 变为 4 时生成列自动重算，索引槽位自动释放 —— 应用代码零改动。
--   （一人一单的判定优先级：Redis 占位 key 第一道；本索引仍是 DB 兜底第二道，
--     只是把「已取消」从兜底范围里排除）
-- 执行：docker exec -i ooc-mysql mysql -uroot -proot order_on_campus < migrate_seckill_rebuy.sql
-- 一次性脚本（t_order 已有 seckill_active 列时跳过即可）。
-- ============================================

SET NAMES utf8mb4;

ALTER TABLE `t_order`
  DROP INDEX `uk_seckill_user`,
  ADD COLUMN `seckill_active` TINYINT
      GENERATED ALWAYS AS (IF(`seckill_activity_id` IS NOT NULL AND `status` <> 4, 1, NULL)) VIRTUAL
      COMMENT '一人一单槽位：1=占用中(非取消的秒杀单)；NULL=已取消，不参与唯一约束',
  ADD UNIQUE INDEX `uk_seckill_user`(`seckill_activity_id` ASC, `user_id` ASC, `seckill_active` ASC) USING BTREE;