-- ============================================
-- 演示订单数据（可还原）—— restore
-- 用途：删除 prepare 灌入的全部 DEMO 订单，恢复演示前状态。
--
-- 只删 order_no LIKE 'DEMO-%' 的订单及其明细，绝不 TRUNCATE、不碰真实订单。
-- 删除后需要重算评分，准时率才会回到 NULL；包装脚本会自动调用重算。
--
-- 执行（推荐）：
--   bash scripts/demo-orders.sh restore
-- 或：
--   docker exec -i ooc-mysql mysql -uroot -proot order_on_campus < docs/sql/demo_orders_restore.sql
-- ============================================

SET NAMES utf8mb4;

START TRANSACTION;

-- 先删明细，再删主表（外键虽然配置了级联，这里仍显式删除，避免依赖级联行为）
DELETE od FROM `t_order_detail` od
JOIN `t_order` o ON o.id = od.order_id
WHERE o.order_no LIKE 'DEMO-%';

DELETE FROM `t_order` WHERE order_no LIKE 'DEMO-%';

COMMIT;

SELECT COUNT(*) AS remaining_demo_orders
FROM `t_order` WHERE order_no LIKE 'DEMO-%';

SELECT COUNT(*) AS remaining_demo_details
FROM `t_order_detail` od
JOIN `t_order` o ON o.id = od.order_id
WHERE o.order_no LIKE 'DEMO-%';