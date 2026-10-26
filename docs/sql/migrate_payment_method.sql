-- ============================================
-- 阶段 5：支付方式收敛到支付宝 —— 列注释对齐（2026-07-30）
-- 数据库: order_on_campus
-- 内容：
--   仅修改 t_order.payment_method 的**列注释**，不动任何数据。
-- 执行：docker exec -i ooc-mysql mysql -uroot -proot order_on_campus < migrate_payment_method.sql
-- 幂等：MODIFY COLUMN 本身就是幂等的，重跑结果一致。
-- 对应文档：项目修改.md「阶段 5」实施清单第 16 条
-- ============================================
--
-- 为什么要单独一个脚本，而不是追加进 migrate_alipay.sql：
--   那个脚本已经执行过了，而它里面的 ADD COLUMN / ADD INDEX 走的是
--   「查 information_schema → PREPARE 执行」的幂等套路。往里追加内容等于要求重跑，
--   多一个「这次不会炸吧」的心智负担。本轮改动自成一体，就单独一个文件。
--
-- 为什么注释要这么写（而不是干脆写 "alipay" 两个字）：
--   代码侧已经加了白名单（TOrderServiceImpl.createOrder），新增订单只可能是 alipay。
--   但库里躺着 8 行改造前的 wechat 和 2 行 NULL——那是模拟支付时代写进去的存量。
--   注释只写 "alipay" 的话，**注释本身就开始说谎**了（读表的人会以为不存在其它值）。
--   所以注释里显式写出"存量行里还有 wechat/NULL，白名单只约束新增"。
--   这是本项目一贯的规矩：宁可注释啰嗦，不让注释先于代码说谎。
-- ============================================

SET NAMES utf8mb4;

ALTER TABLE `t_order`
  MODIFY COLUMN `payment_method` VARCHAR(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci
  NULL DEFAULT NULL
  COMMENT '支付方式: alipay（历史存量行含改造前的 wechat/NULL，白名单只约束新增）';

-- ============================================
-- 存量数据：本脚本**刻意不动**。先看一眼现状：
--
--   SELECT payment_method, COUNT(*) FROM t_order GROUP BY payment_method;
--
-- 改造前实测（本机开发库）：alipay 38 / wechat 8 / NULL 2
--
-- 注：这组数是**开发库**的实测值，里面含种子数据之外的测试订单。
--     如果只在全新导入的 docs/sql/order_on_campus.sql 上跑上面那条 SELECT，
--     得到的是 alipay 18 / wechat 6 / NULL 2——两个数不一样是正常的，不是某一边写错了。
--
-- 为什么不在这里顺手 UPDATE 成 alipay：
--   那 8 行从未通过任何真实通道付过款（它们是"模拟支付"时代的产物，payment_method
--   当时只是存进库的一个字符串），所以改写它们并不会让数据"更真实"，只会抹掉
--   "这批行来自改造前"这个事实。真实系统里这叫**改写历史**，不是修 bug。
--   反过来，前端展示层必须对历史值做兼容（见第 17 条管理页映射）——这才是正确做法。
--
-- 如果你就是想让演示库干净（比如录屏时不想让管理员页面出现"微信支付"），
-- 这一段随时可以取消注释，但请明白你在做什么：
--
--   UPDATE t_order SET payment_method = 'alipay'
--    WHERE payment_method IS NULL OR payment_method <> 'alipay';
--
-- ============================================