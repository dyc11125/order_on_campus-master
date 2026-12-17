-- ============================================
-- 演示订单数据（可还原）—— prepare
-- 用途：让「信任卡准时率」和「备餐建议 p90」有数据可演示。
--
-- 设计：
--   * 14 天 × 每天 2 单，共 28 单；日期取「今天往前 15 天 ~ 往前 2 天」，
--     都在准时率 30 天 / 备餐 28 天窗口内。
--   * 每天总份数在 120–220 之间波动，其中 2 天明显偏高（210、220），
--     保证 p90 落在偏高的那天，而不是等于 p50。
--   * 28 单里 26 单准时、2 单晚到 15 分钟 → 准时率 26/28 = 0.929。
--   * 全部订单 order_no 以 DEMO- 开头，还原脚本只删这一批。
--
-- 安全约束：
--   * t_order.seckill_active 是生成列，INSERT 不能写它；
--   * user_id / window_id / dish_id 都用库里真实存在的记录，避免外键失败；
--   * 不修改菜品库存/销量，不碰任何现有订单。
--
-- 执行（推荐用包装脚本，会顺带触发评分重算）：
--   bash scripts/demo-orders.sh prepare
-- 或：
--   docker exec -i ooc-mysql mysql -uroot -proot order_on_campus < docs/sql/demo_orders_prepare.sql
-- 还原：
--   bash scripts/demo-orders.sh restore
-- ============================================

SET NAMES utf8mb4;

START TRANSACTION;

-- 0. 幂等：先清掉上一次的 DEMO 数据（先明细后主表）
DELETE od FROM `t_order_detail` od
JOIN `t_order` o ON o.id = od.order_id
WHERE o.order_no LIKE 'DEMO-%';
DELETE FROM `t_order` WHERE order_no LIKE 'DEMO-%';

-- 1. 取真实学生 / 窗口 / 菜品
SET @demo_user_id = (SELECT id FROM `t_user` WHERE user_id = '2024000' LIMIT 1);
SET @demo_window_id = 1;
SET @demo_dish_id = (SELECT id FROM `t_dish`
                     WHERE window_id = @demo_window_id AND status = 1
                     ORDER BY id LIMIT 1);
SET @demo_dish_name = (SELECT name FROM `t_dish` WHERE id = @demo_dish_id);
SET @demo_dish_price = (SELECT price FROM `t_dish` WHERE id = @demo_dish_id);

SELECT IF(@demo_user_id IS NULL OR @demo_dish_id IS NULL,
          'ERROR: 缺少演示前置数据（学生 2024000 或窗口1菜品），请先恢复种子数据',
          CONCAT('OK: user=', @demo_user_id, ', dish=', @demo_dish_id,
                 ', price=', @demo_dish_price)) AS demo_precheck;

-- 2. 生成 14 天 × 2 单的计划
DROP TEMPORARY TABLE IF EXISTS `tmp_demo_orders`;
CREATE TEMPORARY TABLE `tmp_demo_orders` (
  `order_no`  varchar(32) NOT NULL,
  `biz_date`  date        NOT NULL,
  `seq`       int         NOT NULL,
  `qty`       int         NOT NULL,
  `late`      tinyint     NOT NULL,
  PRIMARY KEY (`order_no`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

INSERT INTO `tmp_demo_orders` (`order_no`, `biz_date`, `seq`, `qty`, `late`)
SELECT CONCAT('DEMO-', DATE_FORMAT(DATE_SUB(CURDATE(), INTERVAL d.day_offset DAY), '%Y%m%d'),
              '-', LPAD(d.seq, 2, '0')),
       DATE_SUB(CURDATE(), INTERVAL d.day_offset DAY),
       d.seq, d.qty, d.late
FROM (
  -- day_offset 15..2，共 14 天；每天两单份数之和即当天备餐量
  SELECT 15 AS day_offset, 1 AS seq,  60 AS qty, 0 AS late UNION ALL
  SELECT 15, 2,  60, 0 UNION ALL
  SELECT 14, 1,  65, 0 UNION ALL
  SELECT 14, 2,  70, 0 UNION ALL
  SELECT 13, 1,  70, 0 UNION ALL
  SELECT 13, 2,  80, 0 UNION ALL
  SELECT 12, 1,  80, 0 UNION ALL
  SELECT 12, 2,  80, 0 UNION ALL
  SELECT 11, 1,  70, 0 UNION ALL
  SELECT 11, 2,  75, 0 UNION ALL
  SELECT 10, 1, 100, 0 UNION ALL   -- 当天 210，偏高
  SELECT 10, 2, 110, 1 UNION ALL   -- 晚到 15 分钟
  SELECT  9, 1,  60, 0 UNION ALL
  SELECT  9, 2,  70, 0 UNION ALL
  SELECT  8, 1,  75, 0 UNION ALL
  SELECT  8, 2,  80, 0 UNION ALL
  SELECT  7, 1,  80, 0 UNION ALL
  SELECT  7, 2,  90, 0 UNION ALL
  SELECT  6, 1,  65, 0 UNION ALL
  SELECT  6, 2,  75, 0 UNION ALL
  SELECT  5, 1, 110, 1 UNION ALL   -- 当天 220，偏高；晚到 15 分钟
  SELECT  5, 2, 110, 0 UNION ALL
  SELECT  4, 1,  60, 0 UNION ALL
  SELECT  4, 2,  65, 0 UNION ALL
  SELECT  3, 1,  80, 0 UNION ALL
  SELECT  3, 2,  85, 0 UNION ALL
  SELECT  2, 1,  70, 0 UNION ALL
  SELECT  2, 2,  80, 0
) d;

-- 3. 写订单（不写生成列 seckill_active）
INSERT INTO `t_order`
  (`order_no`, `user_id`, `window_id`, `pickup_no`, `pickup_time_slot`, `status`,
   `total_amount`, `payment_method`, `remark`, `create_time`, `pay_time`, `pickup_time`)
SELECT t.order_no,
       @demo_user_id,
       @demo_window_id,
       CONCAT('D', DATE_FORMAT(t.biz_date, '%m%d'), LPAD(t.seq, 2, '0')),
       '11:30-12:00',
       3,
       ROUND(@demo_dish_price * t.qty, 2),
       'alipay',
       'DEMO DATA（可还原，勿当真实订单）',
       TIMESTAMP(t.biz_date, '10:00:00'),
       TIMESTAMP(t.biz_date, '10:05:00'),
       TIMESTAMP(t.biz_date, IF(t.late = 1, '12:15:00', '11:45:00'))
FROM `tmp_demo_orders` t;

-- 4. 写明细（价格/名称来自真实菜品，保证外键与金额一致）
INSERT INTO `t_order_detail`
  (`order_id`, `dish_id`, `dish_name`, `dish_price`, `quantity`, `subtotal`)
SELECT o.id, @demo_dish_id, @demo_dish_name, @demo_dish_price,
       t.qty, ROUND(@demo_dish_price * t.qty, 2)
FROM `t_order` o
JOIN `tmp_demo_orders` t ON o.order_no = t.order_no;

COMMIT;

DROP TEMPORARY TABLE IF EXISTS `tmp_demo_orders`;

-- 5. 结果概览
SELECT COUNT(*) AS demo_orders,
       COUNT(DISTINCT DATE(create_time)) AS demo_days,
       SUM(total_amount) AS demo_amount
FROM `t_order` WHERE order_no LIKE 'DEMO-%';

SELECT DATE(o.create_time) AS biz_date,
       SUM(od.quantity) AS daily_qty,
       SUM(o.pickup_time > TIMESTAMP(DATE(o.create_time), '12:00:00')) AS late_orders
FROM `t_order` o
JOIN `t_order_detail` od ON od.order_id = o.id
WHERE o.order_no LIKE 'DEMO-%'
GROUP BY DATE(o.create_time)
ORDER BY biz_date;