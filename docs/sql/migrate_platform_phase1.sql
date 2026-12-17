-- ============================================
-- 平台化一期：评分 / 榜单 / 投诉 / 资质 —— 建表迁移（2026-12-17）
-- 数据库: order_on_campus
-- 内容：
--   新建 4 张表：t_merchant_score / t_ranking_snapshot / t_complaint / t_merchant_license
--   不改任何现有表、不动任何存量数据。
-- 执行：
--   docker exec -i ooc-mysql mysql -uroot -proot order_on_campus < docs/sql/migrate_platform_phase1.sql
-- 幂等：
--   全部 CREATE TABLE IF NOT EXISTS，可重复执行。执行前先查：
--   SELECT table_name FROM information_schema.tables
--   WHERE table_schema='order_on_campus'
--     AND table_name IN ('t_merchant_score','t_ranking_snapshot','t_complaint','t_merchant_license');
-- 回滚：
--   DROP TABLE IF EXISTS t_complaint, t_merchant_license, t_ranking_snapshot, t_merchant_score;
-- 对应文档：docs/platform-phase1-handoff.md 第 0 步
-- ============================================
--
-- ============ 决策 1：排行榜采信哪些评价 ============
--   计入榜单：order_id IS NOT NULL 的评价，且同一订单只取最新一条
--             （ROW_NUMBER() OVER (PARTITION BY order_id ORDER BY create_time DESC)）。
--   不计入：  order_id IS NULL 的窗口级评价（submitWindowReview 不校验订单），
--             只用于详情页展示。
--   理由：一单多评是代码明确支持的（TEvaluationServiceImpl.submitEvaluation），
--         不去重会被"一单刷十条"；无订单评价没有消费事实，不能用于榜单。
--   落地位置：本文件顶部 + TEvaluationServiceImpl 两个评价入口的方法注释。
--
-- ============ 决策 2：一名管理员管多个档口 ============
--   本轮不动：t_window.admin_id / t_canteen.admin_id 仍为唯一索引。
--   若后续支持连锁承包商：需要去掉唯一索引，并把权限判断从
--   "admin_id = 当前用户" 改为"当前用户 ∈ 该食堂/档口管理员集合"。
--
-- ============ 决策 3：迁移文件命名与幂等 ============
--   本文件即 migrate_platform_phase1.sql；全部 IF NOT EXISTS，重跑结果一致。
--
-- ============ 对原方案 DDL 的一处修正 ============
--   t_ranking_snapshot.scope_id 原方案为 NULL 表示 global。但 MySQL 唯一索引
--   对 NULL 不去重（多行 NULL 可共存），且 DELETE ... WHERE scope_id = NULL
--   永远匹配不到——第 2 步的"先删后插"幂等会失效。这里改为 NOT NULL DEFAULT 0，
--   global 固定写 0，唯一键 uk_period_scope_window 才真正生效。
--
-- 字符集/排序规则与现有表一致：utf8mb4 / utf8mb4_0900_ai_ci
-- ============================================

SET NAMES utf8mb4;

-- 1. 商户评分快照（每日 03:10 由 ScoreRecalcTask 重算）
CREATE TABLE IF NOT EXISTS `t_merchant_score` (
  `id`           bigint       NOT NULL AUTO_INCREMENT COMMENT '主键',
  `window_id`    bigint       NOT NULL COMMENT '窗口ID',
  `biz_date`     date         NOT NULL COMMENT '业务日期',
  `bayes_score`  decimal(4,2) NOT NULL COMMENT '贝叶斯分 0-5',
  `final_score`  decimal(4,2) NOT NULL COMMENT '最终分 = 贝叶斯 + 准时率 + 惩罚',
  `rating_count` int          NOT NULL COMMENT '计入的评价条数（按订单去重后）',
  `ontime_rate`  decimal(4,3) NULL DEFAULT NULL COMMENT '近30天准时率 0-1，第1步先留空',
  `penalty`      decimal(4,3) NOT NULL DEFAULT 0 COMMENT '惩罚系数 0-1',
  `calc_time`    datetime     NULL DEFAULT CURRENT_TIMESTAMP COMMENT '计算时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE KEY `uk_window_date` (`window_id`, `biz_date`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '商户评分快照';

-- 2. 榜单快照（每周一 03:00 由 ScoreRecalcTask 生成；展示轮换在接口层算）
CREATE TABLE IF NOT EXISTS `t_ranking_snapshot` (
  `id`          bigint       NOT NULL AUTO_INCREMENT COMMENT '主键',
  `period_key`  varchar(10)  NOT NULL COMMENT '如 2026-W51（ISO 周）',
  `scope`       varchar(10)  NOT NULL COMMENT 'global/canteen',
  `scope_id`    bigint       NOT NULL DEFAULT 0 COMMENT '食堂ID；global 固定 0（不用 NULL，否则唯一键与 DELETE 都失效）',
  `window_id`   bigint       NOT NULL COMMENT '窗口ID',
  `rank_no`     int          NOT NULL COMMENT '真实名次 1-10（展示顺序在接口层另算）',
  `score`       decimal(4,2) NOT NULL COMMENT '快照分数',
  `create_time` datetime     NULL DEFAULT CURRENT_TIMESTAMP COMMENT '生成时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE KEY `uk_period_scope_window` (`period_key`, `scope`, `scope_id`, `window_id`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '榜单快照';

-- 3. 投诉工单（食安类只能 system_admin 判定，规则写在第 3 步的代码里）
CREATE TABLE IF NOT EXISTS `t_complaint` (
  `id`            bigint        NOT NULL AUTO_INCREMENT COMMENT '主键',
  `order_id`      bigint        NULL DEFAULT NULL COMMENT '关联订单，可为空',
  `user_id`       bigint        NOT NULL COMMENT '投诉学生ID',
  `window_id`     bigint        NOT NULL COMMENT '被投诉窗口ID',
  `type`          varchar(20)   NOT NULL COMMENT 'food_safety/quality/timeout/service',
  `content`       varchar(500)  NOT NULL COMMENT '投诉内容',
  `images`        varchar(1000) NULL DEFAULT NULL COMMENT '图片地址，逗号分隔',
  `status`        tinyint       NOT NULL DEFAULT 0 COMMENT '0待处理 1处理中 2成立 3不成立 4已关闭',
  `handler_id`    bigint        NULL DEFAULT NULL COMMENT '处理人ID',
  `handle_result` varchar(500)  NULL DEFAULT NULL COMMENT '处理结果',
  `handle_time`   datetime      NULL DEFAULT NULL COMMENT '处理时间',
  `create_time`   datetime      NULL DEFAULT CURRENT_TIMESTAMP COMMENT '提交时间',
  PRIMARY KEY (`id`) USING BTREE,
  KEY `idx_window_status` (`window_id`, `status`) USING BTREE,
  KEY `idx_user` (`user_id`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '投诉工单';

-- 4. 商户资质（只展示，不做审核流）
CREATE TABLE IF NOT EXISTS `t_merchant_license` (
  `id`          bigint      NOT NULL AUTO_INCREMENT COMMENT '主键',
  `window_id`   bigint      NOT NULL COMMENT '窗口ID',
  `license_no`  varchar(80) NOT NULL COMMENT '食品经营许可证号',
  `expire_date` date        NULL DEFAULT NULL COMMENT '有效期至',
  `verified`    tinyint     NOT NULL DEFAULT 0 COMMENT '0未核验 1已核验',
  PRIMARY KEY (`id`) USING BTREE,
  KEY `idx_window` (`window_id`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '商户资质（仅展示，不做审核流）';