-- ============================================
-- 阶段 5：支付宝沙箱支付 迁移脚本（2026-07-30）
-- 数据库: order_on_campus
-- 内容：
--   1. t_order 加列 alipay_trade_no —— 支付宝交易号，对账/退款的依据
--   2. 加唯一索引 uk_alipay_trade_no —— 三层幂等的第二层
-- 执行：docker exec -i ooc-mysql mysql -uroot -proot order_on_campus < migrate_alipay.sql
-- 可重复执行（幂等）：每条 DDL 先查 information_schema 判存在性再执行，
--   已加过列/索引时只打印一行 [skip]，不会因 "Duplicate column name / Duplicate key name" 中断。
--   （MySQL 8 不支持 ADD COLUMN IF NOT EXISTS，所以只能走「查 → 拼 DDL → PREPARE 执行」这条路。）
-- 对应文档：项目修改.md「阶段 5」实施清单第 13 条
-- ============================================

SET NAMES utf8mb4;

-- ----------------------------
-- 1. t_order 加 alipay_trade_no
--    支付宝侧的 trade_no，由异步通知或主动查询确认支付成功后写入
--    （在 TOrderServiceImpl.markPaidByAlipay 里统一落库）。
--    未发起支付 / 未支付成功时保持 NULL —— 这是常态，不是脏数据。
-- ----------------------------
SET @exists := (SELECT COUNT(*) FROM information_schema.COLUMNS
                WHERE TABLE_SCHEMA = DATABASE()
                  AND TABLE_NAME   = 't_order'
                  AND COLUMN_NAME  = 'alipay_trade_no');

SET @ddl := IF(@exists = 0,
  'ALTER TABLE `t_order` ADD COLUMN `alipay_trade_no` VARCHAR(64) NULL DEFAULT NULL COMMENT ''支付宝交易号 trade_no（对账/退款的依据；未支付成功时为 NULL）'' AFTER `payment_method`',
  'SELECT ''[skip] t_order.alipay_trade_no 已存在'' AS msg');

PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ----------------------------
-- 2. 唯一索引 uk_alipay_trade_no
--    作用：把「支付单号 = 唯一键」这条幂等原则落到数据库层——
--    **一笔支付宝交易只能记到一条订单上**，重复落库在 DB 层就被挡死。
--    为什么不担心 NULL：MySQL 唯一索引允许多个 NULL，
--    所以「大量还没付款的订单」不会互相冲突，只有真实 trade_no 之间才互斥。
-- 三层幂等的另外两层（见项目修改.md 第 19 条话术）：
--    ① t_order.order_no UNIQUE        一个订单只能对应一个支付单
--    ③ UPDATE ... WHERE id=? AND status=0   并发下只有一个线程能落库（应用层原子判定）
-- ----------------------------
SET @exists := (SELECT COUNT(*) FROM information_schema.STATISTICS
                WHERE TABLE_SCHEMA = DATABASE()
                  AND TABLE_NAME   = 't_order'
                  AND INDEX_NAME   = 'uk_alipay_trade_no');

SET @ddl := IF(@exists = 0,
  'ALTER TABLE `t_order` ADD UNIQUE INDEX `uk_alipay_trade_no`(`alipay_trade_no` ASC) USING BTREE',
  'SELECT ''[skip] uk_alipay_trade_no 已存在'' AS msg');

PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ----------------------------
-- 3. 自检：把结果打印出来，不用再手工 SHOW CREATE TABLE
--    期望：1 行列信息 + 1 行索引信息
-- ----------------------------
SELECT '列' AS `检查项`, COLUMN_NAME, COLUMN_TYPE, IS_NULLABLE, COLUMN_COMMENT
FROM information_schema.COLUMNS
WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 't_order' AND COLUMN_NAME = 'alipay_trade_no';

SELECT '索引' AS `检查项`, INDEX_NAME, NON_UNIQUE, COLUMN_NAME
FROM information_schema.STATISTICS
WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 't_order' AND INDEX_NAME = 'uk_alipay_trade_no';