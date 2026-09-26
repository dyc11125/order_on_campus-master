-- 支持同一订单多次评价：去掉 order_id 唯一约束
USE order_on_campus;
ALTER TABLE t_evaluation DROP INDEX order_id;
