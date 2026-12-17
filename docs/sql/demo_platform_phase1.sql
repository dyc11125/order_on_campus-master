-- ============================================
-- 平台化一期演示数据（可重复执行）
-- 用途：让信任卡的「食品经营许可」有数据可展示。
--
-- 注意：
--   1. 许可证号是**演示数据**，不是真实资质，不要用于任何对外宣称。
--   2. 投诉链路建议用学生账号在页面实时提交，不要直接插库；
--      准时率演示需要把一条已取餐订单挪到近 30 天，按需手工执行。
-- 执行：
--   docker exec -i ooc-mysql mysql -uroot -proot order_on_campus < docs/sql/demo_platform_phase1.sql
-- ============================================

SET NAMES utf8mb4;

-- 资质：先删后插，保证重复执行不叠加
DELETE FROM `t_merchant_license` WHERE `window_id` IN (1, 2, 3);
INSERT INTO `t_merchant_license` (`window_id`, `license_no`, `expire_date`, `verified`) VALUES
  (1, 'JY132010201900001', '2027-05-01', 1),
  (2, 'JY132010201900002', '2027-06-01', 1),
  (3, 'JY132010201900003', '2027-07-01', 1);

SELECT `window_id`, `license_no`, `expire_date`, `verified`
FROM `t_merchant_license`
ORDER BY `window_id`;

-- ===== 演示提醒（不自动执行） =====
-- 1) 投诉链路：推荐用学生账号在页面现场提交，不要直接插库；
--    这样「提交 → 商户 403 → 平台成立 → 重算降分」四步都能演示到。
-- 2) 准时率：库里已取餐订单都在 30 天窗口外，演示前可按需把一单挪到近 30 天：
-- UPDATE `t_order`
--    SET `create_time` = DATE_SUB(NOW(), INTERVAL 2 HOUR),
--        `pickup_time` = DATE_SUB(NOW(), INTERVAL 1 HOUR)
--  WHERE `id` = 1;
--    演示结束后记得改回原值，或重跑压测重置脚本。