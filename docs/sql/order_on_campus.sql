-- ============================================
-- 校园点餐系统 建表脚本（含初始数据）
-- 数据库: order_on_campus
-- ============================================

SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

-- ----------------------------
-- Table structure for t_canteen
-- ----------------------------
DROP TABLE IF EXISTS `t_canteen`;
CREATE TABLE `t_canteen`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '食堂ID',
  `name` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '食堂名称',
  `description` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '食堂描述',
  `address` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '位置地址',
  `image` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '食堂图片',
  `status` tinyint NULL DEFAULT 1 COMMENT '状态 1-营业 0-歇业',
  `sort_order` int NULL DEFAULT 0 COMMENT '排序序号',
  `admin_id` bigint NULL DEFAULT NULL COMMENT '食堂管理员用户ID',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `idx_canteen_admin`(`admin_id` ASC) USING BTREE,
  CONSTRAINT `t_canteen_ibfk_1` FOREIGN KEY (`admin_id`) REFERENCES `t_user` (`id`) ON DELETE SET NULL ON UPDATE RESTRICT,
  CONSTRAINT `t_canteen_ibfk_2` FOREIGN KEY (`admin_id`) REFERENCES `t_user` (`id`) ON DELETE SET NULL ON UPDATE RESTRICT
) ENGINE = InnoDB AUTO_INCREMENT = 4 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '食堂表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Records of t_canteen
-- ----------------------------
INSERT INTO `t_canteen` VALUES (1, '第一食堂（东区）', '教学楼A区一楼，主营各地风味美食', '东区教学楼A区1楼', '/images/canteen-1.jpg', 1, 1, 7, '2025-08-01 00:00:00', '2026-06-19 20:54:53');
INSERT INTO `t_canteen` VALUES (2, '第二食堂（西区）', '宿舍B区负一层，面食砂锅为特色', '西区宿舍B区B1层', '/images/canteen-2.jpg', 1, 2, 8, '2025-08-01 00:00:00', '2026-06-19 21:38:49');
INSERT INTO `t_canteen` VALUES (3, '教职工餐厅', '图书馆旁，饮品小吃简餐', '南区图书馆东侧1楼', '/images/canteen-3.jpg', 1, 3, 10, '2025-08-15 00:00:00', '2026-06-18 12:09:32');

-- ----------------------------
-- Table structure for t_cart
-- ----------------------------
DROP TABLE IF EXISTS `t_cart`;
CREATE TABLE `t_cart`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '购物车项ID',
  `user_id` bigint NOT NULL COMMENT '用户ID',
  `dish_id` bigint NOT NULL COMMENT '菜品ID',
  `window_id` bigint NOT NULL COMMENT '窗口ID',
  `quantity` int NOT NULL DEFAULT 1 COMMENT '数量',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_user_dish`(`user_id` ASC, `dish_id` ASC) USING BTREE,
  INDEX `idx_user_id`(`user_id` ASC) USING BTREE,
  INDEX `dish_id`(`dish_id` ASC) USING BTREE,
  CONSTRAINT `t_cart_ibfk_1` FOREIGN KEY (`user_id`) REFERENCES `t_user` (`id`) ON DELETE CASCADE ON UPDATE RESTRICT,
  CONSTRAINT `t_cart_ibfk_2` FOREIGN KEY (`dish_id`) REFERENCES `t_dish` (`id`) ON DELETE CASCADE ON UPDATE RESTRICT
) ENGINE = InnoDB AUTO_INCREMENT = 46 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '购物车表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Records of t_cart
-- ----------------------------
INSERT INTO `t_cart` VALUES (1, 3, 5, 2, 1, '2025-06-17 10:00:00');
INSERT INTO `t_cart` VALUES (2, 3, 7, 2, 2, '2025-06-17 10:01:00');
INSERT INTO `t_cart` VALUES (42, 11, 1, 1, 2, '2026-06-19 22:06:01');
INSERT INTO `t_cart` VALUES (45, 11, 9, 3, 5, '2026-06-19 22:11:26');

-- ----------------------------
-- Table structure for t_dish
-- ----------------------------
DROP TABLE IF EXISTS `t_dish`;
CREATE TABLE `t_dish`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '菜品ID',
  `window_id` bigint NOT NULL COMMENT '所属窗口ID',
  `name` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '菜品名称',
  `price` decimal(10, 2) NOT NULL COMMENT '价格',
  `image` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '菜品图片',
  `category` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '分类: main-主食 snack-小吃 drink-饮料',
  `stock` int NOT NULL DEFAULT 0 COMMENT '库存数量',
  `status` tinyint NULL DEFAULT 1 COMMENT '状态 1-上架 0-下架',
  `sales` int NULL DEFAULT 0 COMMENT '已售数量',
  `description` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '菜品描述',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_window_id`(`window_id` ASC) USING BTREE,
  INDEX `idx_category`(`category` ASC) USING BTREE,
  INDEX `idx_status`(`status` ASC) USING BTREE,
  CONSTRAINT `t_dish_ibfk_1` FOREIGN KEY (`window_id`) REFERENCES `t_window` (`id`) ON DELETE CASCADE ON UPDATE RESTRICT
) ENGINE = InnoDB AUTO_INCREMENT = 27 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '菜品表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Records of t_dish
-- ----------------------------
INSERT INTO `t_dish` VALUES (1, 1, '麻辣烫（大碗）', 15.00, 'https://picsum.photos/seed/d1/400/300', 'snack', 15, 1, 155, '新鲜蔬菜+粉丝+豆腐+各种丸类', '2025-08-15 08:30:00', '2026-06-17 14:45:12');
INSERT INTO `t_dish` VALUES (2, 1, '麻辣烫（小碗）', 10.00, 'https://picsum.photos/seed/d2/400/300', 'snack', 45, 1, 110, '一人份小碗麻辣烫', '2025-08-15 08:30:00', '2026-06-17 14:45:12');
INSERT INTO `t_dish` VALUES (3, 1, '冒菜套餐', 18.00, 'https://picsum.photos/seed/d3/400/300', 'snack', 26, 1, 92, '午餐肉+鹌鹑蛋+金针菇+土豆片', '2025-08-15 08:30:00', '2026-06-17 14:45:12');
INSERT INTO `t_dish` VALUES (4, 1, '关东煮（10串）', 12.00, 'https://picsum.photos/seed/d4/400/300', 'snack', 22, 1, 68, '鱼丸虾丸蟹棒等10串', '2025-08-15 08:30:00', '2026-06-17 14:45:12');
INSERT INTO `t_dish` VALUES (5, 2, '鱼香肉丝套餐', 15.00, 'https://picsum.photos/seed/d5/400/300', 'snack', 40, 1, 110, '鱼香肉丝+青菜+米饭', '2025-08-15 09:00:00', '2026-06-17 14:45:12');
INSERT INTO `t_dish` VALUES (6, 2, '红烧肉套餐', 18.00, 'https://picsum.photos/seed/d6/400/300', 'snack', 34, 1, 86, '红烧肉+土豆丝+例汤+米饭', '2025-08-15 09:00:00', '2026-06-17 14:45:12');
INSERT INTO `t_dish` VALUES (7, 2, '鸡腿饭', 16.00, 'https://picsum.photos/seed/d7/400/300', 'snack', 44, 1, 131, '大鸡腿+时蔬+米饭+卤蛋', '2025-08-15 09:00:00', '2026-06-17 14:45:12');
INSERT INTO `t_dish` VALUES (8, 2, '番茄炒蛋盖饭', 12.00, 'https://picsum.photos/seed/d8/400/300', 'snack', 49, 1, 91, '番茄炒蛋+米饭', '2025-08-15 09:00:00', '2026-06-17 14:45:12');
INSERT INTO `t_dish` VALUES (9, 3, '兰州牛肉拉面', 14.00, 'https://picsum.photos/seed/d9/400/300', 'main', 48, 1, 152, '正宗兰州牛肉面，汤清味浓', '2025-08-16 08:00:00', '2026-06-17 14:45:12');
INSERT INTO `t_dish` VALUES (10, 3, '刀削面（油泼）', 13.00, 'https://picsum.photos/seed/d10/400/300', 'main', 42, 1, 103, '油泼刀削面，香辣可口', '2025-08-16 08:00:00', '2026-06-17 14:45:12');
INSERT INTO `t_dish` VALUES (11, 3, '老北京炸酱面', 12.00, 'https://picsum.photos/seed/d11/400/300', 'main', 38, 1, 82, '正宗炸酱面配黄瓜丝', '2025-08-16 08:00:00', '2026-06-17 14:45:12');
INSERT INTO `t_dish` VALUES (12, 3, '牛肉水饺（15个）', 16.00, 'https://picsum.photos/seed/d12/400/300', 'main', 29, 1, 66, '手工水饺，馅大皮薄', '2025-08-16 08:00:00', '2026-06-17 14:45:12');
INSERT INTO `t_dish` VALUES (13, 4, '砂锅豆腐', 12.00, 'https://picsum.photos/seed/d13/400/300', 'main', 30, 1, 55, '嫩豆腐+白菜+粉条+蛋饺', '2025-08-16 08:30:00', '2026-06-17 14:45:12');
INSERT INTO `t_dish` VALUES (14, 4, '砂锅丸子', 15.00, 'https://picsum.photos/seed/d14/400/300', 'main', 24, 1, 49, '手工肉丸+海带+豆腐', '2025-08-16 08:30:00', '2026-06-17 14:45:12');
INSERT INTO `t_dish` VALUES (15, 4, '砂锅鸡块', 16.00, 'https://picsum.photos/seed/d15/400/300', 'main', 25, 1, 40, '鸡块+土豆+香菇', '2025-08-16 08:30:00', '2026-06-17 14:45:12');
INSERT INTO `t_dish` VALUES (16, 4, '砂锅米线', 10.00, 'https://picsum.photos/seed/d16/400/300', 'main', 35, 1, 70, '米线+酸菜+肉末', '2025-08-16 08:30:00', '2026-06-17 14:45:12');
INSERT INTO `t_dish` VALUES (17, 5, '珍珠奶茶', 8.00, 'https://picsum.photos/seed/d17/400/300', 'drink', 79, 1, 201, '经典珍珠奶茶，Q弹珍珠', '2025-08-20 09:00:00', '2026-06-17 14:45:12');
INSERT INTO `t_dish` VALUES (18, 5, '杨枝甘露', 12.00, 'https://picsum.photos/seed/d18/400/300', 'drink', 48, 1, 152, '芒果+西柚+椰奶', '2025-08-20 09:00:00', '2026-06-17 14:45:12');
INSERT INTO `t_dish` VALUES (19, 5, '美式咖啡', 10.00, 'https://picsum.photos/seed/d19/400/300', 'drink', 38, 1, 92, '现磨美式，可加冰', '2025-08-20 09:00:00', '2026-06-17 14:45:12');
INSERT INTO `t_dish` VALUES (20, 5, '芒果冰沙', 9.00, 'https://picsum.photos/seed/d20/400/300', 'drink', 30, 1, 60, '新鲜芒果现打冰沙', '2025-08-20 09:00:00', '2026-06-17 14:45:12');
INSERT INTO `t_dish` VALUES (21, 6, '炸鸡腿', 8.00, 'https://picsum.photos/seed/d21/400/300', 'snack', 50, 1, 180, '香辣脆皮大鸡腿', '2025-08-20 09:30:00', '2026-06-17 14:45:12');
INSERT INTO `t_dish` VALUES (22, 6, '烤面筋（5串）', 6.00, 'https://picsum.photos/seed/d22/400/300', 'snack', 60, 1, 140, '秘制酱料烤面筋', '2025-08-20 09:30:00', '2026-06-17 14:45:12');
INSERT INTO `t_dish` VALUES (23, 6, '煎饼果子', 7.00, 'https://picsum.photos/seed/d23/400/300', 'snack', 40, 1, 110, '鸡蛋+薄脆+甜面酱', '2025-08-20 09:30:00', '2026-06-17 14:45:12');
INSERT INTO `t_dish` VALUES (24, 6, '手抓饼（加鸡蛋）', 6.00, 'https://picsum.photos/seed/d24/400/300', 'snack', 45, 1, 95, '千层手抓饼+鸡蛋+生菜', '2025-08-20 09:30:00', '2026-06-17 14:45:12');
INSERT INTO `t_dish` VALUES (25, 6, '烤冷面', 8.00, 'https://picsum.photos/seed/d25/400/300', 'snack', 35, 1, 75, '韩式烤冷面+里脊肉', '2025-08-20 09:30:00', '2026-06-17 14:45:12');
INSERT INTO `t_dish` VALUES (26, 6, '炸薯条（大份）', 8.00, 'https://picsum.photos/seed/d26/400/300', 'snack', 55, 1, 160, '粗薯现炸，配番茄酱', '2025-08-20 09:30:00', '2026-06-17 14:45:12');

-- ----------------------------
-- Table structure for t_evaluation
-- ----------------------------
DROP TABLE IF EXISTS `t_evaluation`;
CREATE TABLE `t_evaluation`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '评价ID',
  `order_id` bigint NULL DEFAULT NULL,
  `user_id` bigint NOT NULL COMMENT '用户ID',
  `window_id` bigint NOT NULL COMMENT '窗口ID',
  `rating` tinyint NOT NULL COMMENT '评分 1-5',
  `content` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '评价内容',
  `reply` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '商家回复',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '评价时间',
  `reply_time` datetime NULL DEFAULT NULL COMMENT '回复时间',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_window_id`(`window_id` ASC) USING BTREE,
  INDEX `idx_rating`(`rating` ASC) USING BTREE,
  INDEX `user_id`(`user_id` ASC) USING BTREE,
  CONSTRAINT `t_evaluation_ibfk_2` FOREIGN KEY (`user_id`) REFERENCES `t_user` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `t_evaluation_ibfk_3` FOREIGN KEY (`window_id`) REFERENCES `t_window` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE = InnoDB AUTO_INCREMENT = 9 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '评价表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Records of t_evaluation
-- ----------------------------
INSERT INTO `t_evaluation` VALUES (1, 1, 3, 1, 5, '非常好吃，料很足，性价比高！', '谢谢夸奖，欢迎下次光临！', '2025-06-15 12:00:00', '2025-06-15 14:00:00');
INSERT INTO `t_evaluation` VALUES (2, 2, 3, 2, 4, '味道不错，就是等的时间稍微长了点', '抱歉让您久等了，我们会改进出餐速度', '2025-06-15 12:40:00', '2025-06-15 16:00:00');
INSERT INTO `t_evaluation` VALUES (3, 5, 4, 3, 5, '牛肉拉面汤头很鲜，面条劲道！', '感谢您的认可！', '2025-06-15 13:00:00', '2025-06-16 09:00:00');
INSERT INTO `t_evaluation` VALUES (4, 6, 4, 5, 3, '咖啡味道一般，不如校外的精品咖啡店', '感谢反馈，我们会尝试改进配方', '2025-06-16 14:30:00', NULL);
INSERT INTO `t_evaluation` VALUES (5, 11, 1, 1, 5, '麻辣烫超好吃，料给得很足！', '感谢支持，欢迎再来！', '2025-06-15 12:00:00', '2025-06-15 15:00:00');
INSERT INTO `t_evaluation` VALUES (6, 12, 1, 2, 4, '红烧肉很香，鸡腿饭也不错', '666', '2025-06-16 12:30:00', '2026-06-18 11:19:29');
INSERT INTO `t_evaluation` VALUES (7, NULL, 1, 1, 5, '阿文', NULL, '2026-06-18 11:11:04', NULL);
INSERT INTO `t_evaluation` VALUES (8, 18, 1, 1, 5, 'haoc', NULL, '2026-06-18 12:34:26', NULL);

-- ----------------------------
-- Table structure for t_notification
-- ----------------------------
DROP TABLE IF EXISTS `t_notification`;
CREATE TABLE `t_notification`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '通知ID',
  `user_id` bigint NOT NULL COMMENT '用户ID',
  `order_id` bigint NULL DEFAULT NULL COMMENT '订单ID',
  `title` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '通知标题',
  `content` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '通知内容',
  `type` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '类型: order_status/pickup_remind/system',
  `is_read` tinyint NULL DEFAULT 0 COMMENT '是否已读 0-未读 1-已读',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_user_id`(`user_id` ASC) USING BTREE,
  INDEX `idx_is_read`(`is_read` ASC) USING BTREE,
  CONSTRAINT `t_notification_ibfk_1` FOREIGN KEY (`user_id`) REFERENCES `t_user` (`id`) ON DELETE CASCADE ON UPDATE RESTRICT
) ENGINE = InnoDB AUTO_INCREMENT = 17 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '通知表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Records of t_notification
-- ----------------------------
INSERT INTO `t_notification` VALUES (1, 3, 1, '订单制作完成', '您的订单202506150001已制作完成，请前往1号窗口取餐', 'order_status', 1, '2025-06-15 11:20:00');
INSERT INTO `t_notification` VALUES (2, 3, 2, '订单制作完成', '您的订单202506150002已制作完成，请前往2号窗口取餐', 'order_status', 1, '2025-06-15 12:15:00');
INSERT INTO `t_notification` VALUES (3, 3, 3, '订单制作完成', '您的订单202506160001已制作完成，请前往5号窗口取餐', 'order_status', 0, '2025-06-16 12:00:00');
INSERT INTO `t_notification` VALUES (4, 3, 4, '订单已接单', '您的订单202506160002已被窗口接单，正在制作中', 'order_status', 0, '2025-06-16 17:02:00');
INSERT INTO `t_notification` VALUES (5, 4, 5, '订单制作完成', '您的订单202506150003已制作完成，请前往3号窗口取餐', 'order_status', 1, '2025-06-15 12:20:00');
INSERT INTO `t_notification` VALUES (6, 4, NULL, '系统通知', '欢迎使用校园点餐系统！食堂最新推出了砂锅系列，欢迎品尝~', 'system', 0, '2025-06-16 08:00:00');
INSERT INTO `t_notification` VALUES (7, 5, 7, '订单已接单', '您的订单202506160004已被窗口接单，正在制作中', 'order_status', 0, '2025-06-16 11:55:00');
INSERT INTO `t_notification` VALUES (8, 3, 10, '订单已支付', '您的订单202506170003已支付成功，等待窗口接单', 'order_status', 0, '2025-06-17 10:30:00');
INSERT INTO `t_notification` VALUES (9, 6, 9, '订单已取消', '您的订单202506170002已取消，金额将退回您的账户', 'order_status', 0, '2025-06-17 09:15:00');
INSERT INTO `t_notification` VALUES (10, 3, 3, '取餐提醒', '您的订单202506160001已制作完成超过20分钟，请尽快取餐', 'pickup_remind', 0, '2025-06-16 12:20:00');
INSERT INTO `t_notification` VALUES (11, 1, 11, '订单制作完成', '您的订单202506150010已制作完成，请前往1号窗口取餐', 'order_status', 1, '2025-06-15 11:30:00');
INSERT INTO `t_notification` VALUES (12, 1, 12, '订单制作完成', '您的订单202506160010已制作完成，请前往2号窗口取餐', 'order_status', 1, '2025-06-16 12:00:00');
INSERT INTO `t_notification` VALUES (13, 1, 13, '订单制作完成', '您的订单202506170010已制作完成，请前往5号窗口取餐', 'order_status', 0, '2025-06-17 13:50:00');
INSERT INTO `t_notification` VALUES (14, 1, 14, '订单已支付', '您的订单202506170011已支付成功，等待窗口接单', 'order_status', 0, '2025-06-17 16:00:00');
INSERT INTO `t_notification` VALUES (15, 1, NULL, '系统通知', '欢迎回来！今天麻辣烫窗口有新品上市，快来尝尝吧~', 'system', 0, '2026-06-17 14:59:04');
INSERT INTO `t_notification` VALUES (16, 1, 13, '取餐提醒', '您的订单202506170010已制作完成超过15分钟，请尽快取餐', 'pickup_remind', 0, '2025-06-17 14:05:00');

-- ----------------------------
-- Table structure for t_order
-- ----------------------------
DROP TABLE IF EXISTS `t_order`;
CREATE TABLE `t_order`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '订单ID',
  `order_no` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '订单编号',
  `user_id` bigint NOT NULL COMMENT '用户ID',
  `window_id` bigint NOT NULL COMMENT '窗口ID',
  `seckill_activity_id` bigint NULL DEFAULT NULL COMMENT '秒杀活动ID（普通订单为NULL）',
  `pickup_no` varchar(10) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '取餐号',
  `pickup_time_slot` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '取餐时间段',
  `status` tinyint NOT NULL COMMENT '状态: 0-待支付 1-待制作 2-制作完成 3-已取餐 4-已取消',
  `total_amount` decimal(10, 2) NOT NULL COMMENT '订单总金额',
  `payment_method` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '支付方式: alipay（历史存量行含改造前的 wechat/NULL，白名单只约束新增）',
  `alipay_trade_no` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '支付宝交易号 trade_no（对账/退款的依据；未支付成功时为 NULL）',
  `remark` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备注',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '下单时间',
  `pay_time` datetime NULL DEFAULT NULL COMMENT '支付时间',
  `pay_expire_time` datetime NULL DEFAULT NULL COMMENT '待支付结束时间（超时自动取消）',
  `accept_time` datetime NULL DEFAULT NULL COMMENT '接单时间',
  `finish_time` datetime NULL DEFAULT NULL COMMENT '制作完成时间',
  `pickup_time` datetime NULL DEFAULT NULL COMMENT '取餐时间',
  `cancel_time` datetime NULL DEFAULT NULL COMMENT '取消时间',
  `cancel_reason` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '取消原因',
  -- 虚拟生成列：秒杀「一人一单」的槽位。非秒杀单或已取消(status=4)时为 NULL，
  -- 而 NULL 不参与唯一约束，所以秒杀单取消后用户可以重新抢——见 migrate_seckill_rebuy.sql
  `seckill_active` tinyint GENERATED ALWAYS AS (IF(`seckill_activity_id` IS NOT NULL AND `status` <> 4, 1, NULL)) VIRTUAL COMMENT '一人一单槽位：1=占用中(非取消的秒杀单)；NULL=已取消，不参与唯一约束',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `order_no`(`order_no` ASC) USING BTREE,
  -- 一人一单的 DB 兜底：三列组合而非两列，否则用户取消秒杀单后再抢会被自己挡住
  UNIQUE INDEX `uk_seckill_user`(`seckill_activity_id` ASC, `user_id` ASC, `seckill_active` ASC) USING BTREE,
  -- 三层幂等的第二层：一笔支付宝交易只能落到一条订单上
  UNIQUE INDEX `uk_alipay_trade_no`(`alipay_trade_no` ASC) USING BTREE,
  INDEX `idx_user_id`(`user_id` ASC) USING BTREE,
  INDEX `idx_window_id`(`window_id` ASC) USING BTREE,
  INDEX `idx_status`(`status` ASC) USING BTREE,
  INDEX `idx_pickup_no`(`pickup_no` ASC) USING BTREE,
  INDEX `idx_create_time`(`create_time` ASC) USING BTREE,
  CONSTRAINT `t_order_ibfk_1` FOREIGN KEY (`user_id`) REFERENCES `t_user` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `t_order_ibfk_2` FOREIGN KEY (`window_id`) REFERENCES `t_window` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE = InnoDB AUTO_INCREMENT = 27 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '订单表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Records of t_order
-- ----------------------------
-- 注意：这里必须写显式列名，不能用 INSERT INTO `t_order` VALUES (...)。
-- 两个原因：
--   1. t_order 有 seckill_activity_id / alipay_trade_no 这些后补的列，且位置不在末尾，
--      省略列名的话值会「按位置错位」写进错误的列（不报错，最难查的那种脏数据）；
--   2. seckill_active 是虚拟生成列，不允许显式赋值，
--      省略列名的写法会因为「值的个数对不上」直接报错。
INSERT INTO `t_order` (`id`, `order_no`, `user_id`, `window_id`, `pickup_no`, `pickup_time_slot`, `status`, `total_amount`, `payment_method`, `remark`, `create_time`, `pay_time`, `pay_expire_time`, `accept_time`, `finish_time`, `pickup_time`, `cancel_time`, `cancel_reason`) VALUES (1, '202506150001', 3, 1, 'A001', '11:30-12:00', 3, 33.00, 'alipay', '少放辣', '2025-06-15 11:00:00', '2025-06-15 11:00:00', NULL, '2025-06-15 11:02:00', '2025-06-15 11:20:00', '2025-06-15 11:35:00', NULL, NULL);
INSERT INTO `t_order` (`id`, `order_no`, `user_id`, `window_id`, `pickup_no`, `pickup_time_slot`, `status`, `total_amount`, `payment_method`, `remark`, `create_time`, `pay_time`, `pay_expire_time`, `accept_time`, `finish_time`, `pickup_time`, `cancel_time`, `cancel_reason`) VALUES (2, '202506150002', 3, 2, 'B001', '12:00-12:30', 3, 46.00, 'wechat', '米饭多加一份', '2025-06-15 11:45:00', '2025-06-15 11:45:00', NULL, '2025-06-15 11:50:00', '2025-06-15 12:15:00', '2025-06-15 12:25:00', NULL, NULL);
INSERT INTO `t_order` (`id`, `order_no`, `user_id`, `window_id`, `pickup_no`, `pickup_time_slot`, `status`, `total_amount`, `payment_method`, `remark`, `create_time`, `pay_time`, `pay_expire_time`, `accept_time`, `finish_time`, `pickup_time`, `cancel_time`, `cancel_reason`) VALUES (3, '202506160001', 3, 5, 'E001', '12:00-12:30', 2, 20.00, 'alipay', NULL, '2025-06-16 11:30:00', '2025-06-16 11:30:00', NULL, '2025-06-16 11:35:00', '2025-06-16 12:00:00', NULL, NULL, NULL);
INSERT INTO `t_order` (`id`, `order_no`, `user_id`, `window_id`, `pickup_no`, `pickup_time_slot`, `status`, `total_amount`, `payment_method`, `remark`, `create_time`, `pay_time`, `pay_expire_time`, `accept_time`, `finish_time`, `pickup_time`, `cancel_time`, `cancel_reason`) VALUES (4, '202506160002', 3, 6, 'F001', '17:30-18:00', 1, 21.00, 'alipay', '煎饼果子加辣', '2025-06-16 17:00:00', '2025-06-16 17:00:00', NULL, NULL, NULL, NULL, NULL, NULL);
INSERT INTO `t_order` (`id`, `order_no`, `user_id`, `window_id`, `pickup_no`, `pickup_time_slot`, `status`, `total_amount`, `payment_method`, `remark`, `create_time`, `pay_time`, `pay_expire_time`, `accept_time`, `finish_time`, `pickup_time`, `cancel_time`, `cancel_reason`) VALUES (5, '202506150003', 4, 3, 'C001', '12:00-12:30', 3, 27.00, 'wechat', '面煮软一点', '2025-06-15 12:00:00', '2025-06-15 12:00:00', NULL, '2025-06-15 12:03:00', '2025-06-15 12:20:00', '2025-06-15 12:35:00', NULL, NULL);
INSERT INTO `t_order` (`id`, `order_no`, `user_id`, `window_id`, `pickup_no`, `pickup_time_slot`, `status`, `total_amount`, `payment_method`, `remark`, `create_time`, `pay_time`, `pay_expire_time`, `accept_time`, `finish_time`, `pickup_time`, `cancel_time`, `cancel_reason`) VALUES (6, '202506160003', 4, 5, 'E002', '14:00-14:30', 3, 22.00, 'alipay', '少糖', '2025-06-16 13:30:00', '2025-06-16 13:30:00', NULL, '2025-06-16 13:32:00', '2025-06-16 13:45:00', '2025-06-16 14:00:00', NULL, NULL);
INSERT INTO `t_order` (`id`, `order_no`, `user_id`, `window_id`, `pickup_no`, `pickup_time_slot`, `status`, `total_amount`, `payment_method`, `remark`, `create_time`, `pay_time`, `pay_expire_time`, `accept_time`, `finish_time`, `pickup_time`, `cancel_time`, `cancel_reason`) VALUES (7, '202506160004', 5, 6, 'F002', '12:00-12:30', 1, 14.00, 'wechat', NULL, '2025-06-16 11:50:00', '2025-06-16 11:50:00', NULL, '2025-06-16 11:55:00', NULL, NULL, NULL, NULL);
INSERT INTO `t_order` (`id`, `order_no`, `user_id`, `window_id`, `pickup_no`, `pickup_time_slot`, `status`, `total_amount`, `payment_method`, `remark`, `create_time`, `pay_time`, `pay_expire_time`, `accept_time`, `finish_time`, `pickup_time`, `cancel_time`, `cancel_reason`) VALUES (8, '202506170001', 6, 4, 'D001', '11:30-12:00', 0, 27.00, NULL, '不要香菜', '2025-06-17 10:45:00', NULL, NULL, NULL, NULL, NULL, NULL, NULL);
INSERT INTO `t_order` (`id`, `order_no`, `user_id`, `window_id`, `pickup_no`, `pickup_time_slot`, `status`, `total_amount`, `payment_method`, `remark`, `create_time`, `pay_time`, `pay_expire_time`, `accept_time`, `finish_time`, `pickup_time`, `cancel_time`, `cancel_reason`) VALUES (9, '202506170002', 6, 1, 'A002', '12:00-12:30', 4, 25.00, 'alipay', NULL, '2025-06-17 09:00:00', '2025-06-17 09:00:00', NULL, NULL, NULL, NULL, '2025-06-17 09:15:00', '换窗口购买');
INSERT INTO `t_order` (`id`, `order_no`, `user_id`, `window_id`, `pickup_no`, `pickup_time_slot`, `status`, `total_amount`, `payment_method`, `remark`, `create_time`, `pay_time`, `pay_expire_time`, `accept_time`, `finish_time`, `pickup_time`, `cancel_time`, `cancel_reason`) VALUES (10, '202506170003', 3, 1, 'A003', '11:30-12:00', 1, 33.00, 'wechat', '多放豆芽', '2025-06-17 10:30:00', '2025-06-17 10:30:00', NULL, NULL, NULL, NULL, NULL, NULL);
INSERT INTO `t_order` (`id`, `order_no`, `user_id`, `window_id`, `pickup_no`, `pickup_time_slot`, `status`, `total_amount`, `payment_method`, `remark`, `create_time`, `pay_time`, `pay_expire_time`, `accept_time`, `finish_time`, `pickup_time`, `cancel_time`, `cancel_reason`) VALUES (11, '202506150010', 1, 1, 'A010', '11:30-12:00', 3, 33.00, 'alipay', '多放辣', '2025-06-15 11:10:00', '2025-06-15 11:10:00', NULL, '2025-06-15 11:12:00', '2025-06-15 11:30:00', '2025-06-15 11:40:00', NULL, NULL);
INSERT INTO `t_order` (`id`, `order_no`, `user_id`, `window_id`, `pickup_no`, `pickup_time_slot`, `status`, `total_amount`, `payment_method`, `remark`, `create_time`, `pay_time`, `pay_expire_time`, `accept_time`, `finish_time`, `pickup_time`, `cancel_time`, `cancel_reason`) VALUES (12, '202506160010', 1, 2, 'B010', '12:00-12:30', 3, 34.00, 'wechat', NULL, '2025-06-16 11:30:00', '2025-06-16 11:30:00', NULL, '2025-06-16 11:35:00', '2025-06-16 12:00:00', '2025-06-16 12:15:00', NULL, NULL);
INSERT INTO `t_order` (`id`, `order_no`, `user_id`, `window_id`, `pickup_no`, `pickup_time_slot`, `status`, `total_amount`, `payment_method`, `remark`, `create_time`, `pay_time`, `pay_expire_time`, `accept_time`, `finish_time`, `pickup_time`, `cancel_time`, `cancel_reason`) VALUES (13, '202506170010', 1, 5, 'E010', '14:00-14:30', 2, 20.00, 'alipay', '少糖', '2025-06-17 13:30:00', '2025-06-17 13:30:00', NULL, '2025-06-17 13:32:00', '2025-06-17 13:50:00', NULL, NULL, NULL);
INSERT INTO `t_order` (`id`, `order_no`, `user_id`, `window_id`, `pickup_no`, `pickup_time_slot`, `status`, `total_amount`, `payment_method`, `remark`, `create_time`, `pay_time`, `pay_expire_time`, `accept_time`, `finish_time`, `pickup_time`, `cancel_time`, `cancel_reason`) VALUES (14, '202506170011', 1, 6, 'F010', '17:30-18:00', 1, 21.00, 'alipay', '多要番茄酱', '2025-06-17 16:00:00', '2025-06-17 16:00:00', NULL, NULL, NULL, NULL, NULL, NULL);
INSERT INTO `t_order` (`id`, `order_no`, `user_id`, `window_id`, `pickup_no`, `pickup_time_slot`, `status`, `total_amount`, `payment_method`, `remark`, `create_time`, `pay_time`, `pay_expire_time`, `accept_time`, `finish_time`, `pickup_time`, `cancel_time`, `cancel_reason`) VALUES (15, '202506170012', 1, 1, 'A011', '12:00-12:30', 4, 18.00, NULL, '不要豆芽', '2025-06-17 14:50:00', NULL, NULL, NULL, NULL, NULL, '2026-06-18 09:28:52', '用户取消');
INSERT INTO `t_order` (`id`, `order_no`, `user_id`, `window_id`, `pickup_no`, `pickup_time_slot`, `status`, `total_amount`, `payment_method`, `remark`, `create_time`, `pay_time`, `pay_expire_time`, `accept_time`, `finish_time`, `pickup_time`, `cancel_time`, `cancel_reason`) VALUES (16, '202606180001', 1, 5, 'E001', '11:30-12:00', 1, 30.00, 'wechat', '', '2026-06-18 09:30:59', '2026-06-18 09:30:59', NULL, NULL, NULL, NULL, NULL, NULL);
INSERT INTO `t_order` (`id`, `order_no`, `user_id`, `window_id`, `pickup_no`, `pickup_time_slot`, `status`, `total_amount`, `payment_method`, `remark`, `create_time`, `pay_time`, `pay_expire_time`, `accept_time`, `finish_time`, `pickup_time`, `cancel_time`, `cancel_reason`) VALUES (17, '202606180002', 1, 5, 'E002', '11:30-12:00', 1, 22.00, 'alipay', '', '2026-06-18 11:09:09', '2026-06-18 11:09:09', NULL, NULL, NULL, NULL, NULL, NULL);
INSERT INTO `t_order` (`id`, `order_no`, `user_id`, `window_id`, `pickup_no`, `pickup_time_slot`, `status`, `total_amount`, `payment_method`, `remark`, `create_time`, `pay_time`, `pay_expire_time`, `accept_time`, `finish_time`, `pickup_time`, `cancel_time`, `cancel_reason`) VALUES (18, '202606180003', 1, 1, 'A001', '11:30-12:00', 3, 25.00, 'alipay', '', '2026-06-18 12:29:59', '2026-06-18 12:29:59', NULL, '2026-06-18 12:30:19', '2026-06-18 12:30:21', '2026-06-18 12:31:28', NULL, NULL);
INSERT INTO `t_order` (`id`, `order_no`, `user_id`, `window_id`, `pickup_no`, `pickup_time_slot`, `status`, `total_amount`, `payment_method`, `remark`, `create_time`, `pay_time`, `pay_expire_time`, `accept_time`, `finish_time`, `pickup_time`, `cancel_time`, `cancel_reason`) VALUES (19, '202606190001', 1, 3, 'C001', '11:30-12:00', 1, 80.00, 'alipay', '', '2026-06-19 21:31:23', '2026-06-19 21:31:40', NULL, NULL, NULL, NULL, NULL, NULL);
INSERT INTO `t_order` (`id`, `order_no`, `user_id`, `window_id`, `pickup_no`, `pickup_time_slot`, `status`, `total_amount`, `payment_method`, `remark`, `create_time`, `pay_time`, `pay_expire_time`, `accept_time`, `finish_time`, `pickup_time`, `cancel_time`, `cancel_reason`) VALUES (20, '202606190002', 1, 4, 'D001', '11:30-12:00', 1, 15.00, 'alipay', '', '2026-06-19 21:31:47', '2026-06-19 21:31:49', NULL, NULL, NULL, NULL, NULL, NULL);
INSERT INTO `t_order` (`id`, `order_no`, `user_id`, `window_id`, `pickup_no`, `pickup_time_slot`, `status`, `total_amount`, `payment_method`, `remark`, `create_time`, `pay_time`, `pay_expire_time`, `accept_time`, `finish_time`, `pickup_time`, `cancel_time`, `cancel_reason`) VALUES (21, '202606190003', 1, 1, 'A001', '11:30-12:00', 0, 976.00, 'alipay', '', '2026-06-19 21:40:53', NULL, '2026-06-20 21:40:53', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `t_order` (`id`, `order_no`, `user_id`, `window_id`, `pickup_no`, `pickup_time_slot`, `status`, `total_amount`, `payment_method`, `remark`, `create_time`, `pay_time`, `pay_expire_time`, `accept_time`, `finish_time`, `pickup_time`, `cancel_time`, `cancel_reason`) VALUES (22, '202606190004', 1, 2, 'B001', '11:30-12:00', 0, 46.00, 'alipay', '', '2026-06-19 21:49:17', NULL, '2026-06-20 21:49:17', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `t_order` (`id`, `order_no`, `user_id`, `window_id`, `pickup_no`, `pickup_time_slot`, `status`, `total_amount`, `payment_method`, `remark`, `create_time`, `pay_time`, `pay_expire_time`, `accept_time`, `finish_time`, `pickup_time`, `cancel_time`, `cancel_reason`) VALUES (23, '202606190005', 1, 1, 'A002', '11:30-12:00', 0, 15.00, 'alipay', '', '2026-06-19 21:57:52', NULL, '2026-06-20 21:57:52', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `t_order` (`id`, `order_no`, `user_id`, `window_id`, `pickup_no`, `pickup_time_slot`, `status`, `total_amount`, `payment_method`, `remark`, `create_time`, `pay_time`, `pay_expire_time`, `accept_time`, `finish_time`, `pickup_time`, `cancel_time`, `cancel_reason`) VALUES (24, '202606190006', 1, 1, 'A003', '11:30-12:00', 0, 15.00, 'alipay', '', '2026-06-19 22:03:01', NULL, '2026-06-20 22:03:01', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `t_order` (`id`, `order_no`, `user_id`, `window_id`, `pickup_no`, `pickup_time_slot`, `status`, `total_amount`, `payment_method`, `remark`, `create_time`, `pay_time`, `pay_expire_time`, `accept_time`, `finish_time`, `pickup_time`, `cancel_time`, `cancel_reason`) VALUES (25, '202606190007', 1, 1, 'A004', '11:30-12:00', 0, 10.00, 'alipay', '', '2026-06-19 22:05:57', NULL, '2026-06-20 22:05:57', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `t_order` (`id`, `order_no`, `user_id`, `window_id`, `pickup_no`, `pickup_time_slot`, `status`, `total_amount`, `payment_method`, `remark`, `create_time`, `pay_time`, `pay_expire_time`, `accept_time`, `finish_time`, `pickup_time`, `cancel_time`, `cancel_reason`) VALUES (26, '202606190008', 11, 3, 'C002', '11:30-12:00', 1, 27.00, 'alipay', '', '2026-06-19 22:07:43', '2026-06-19 22:07:43', NULL, NULL, NULL, NULL, NULL, NULL);

-- ----------------------------
-- Table structure for t_order_detail
-- ----------------------------
DROP TABLE IF EXISTS `t_order_detail`;
CREATE TABLE `t_order_detail`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '详情ID',
  `order_id` bigint NOT NULL COMMENT '订单ID',
  `dish_id` bigint NOT NULL COMMENT '菜品ID',
  `dish_name` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '菜品名称',
  `dish_image` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '菜品图片',
  `dish_price` decimal(10, 2) NOT NULL COMMENT '单价',
  `quantity` int NOT NULL COMMENT '数量',
  `subtotal` decimal(10, 2) NOT NULL COMMENT '小计',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_order_id`(`order_id` ASC) USING BTREE,
  INDEX `dish_id`(`dish_id` ASC) USING BTREE,
  CONSTRAINT `t_order_detail_ibfk_1` FOREIGN KEY (`order_id`) REFERENCES `t_order` (`id`) ON DELETE CASCADE ON UPDATE RESTRICT,
  CONSTRAINT `t_order_detail_ibfk_2` FOREIGN KEY (`dish_id`) REFERENCES `t_dish` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE = InnoDB AUTO_INCREMENT = 57 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '订单详情表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Records of t_order_detail
-- ----------------------------
INSERT INTO `t_order_detail` VALUES (1, 1, 1, '麻辣烫（大碗）', 'https://picsum.photos/seed/d1/400/300', 15.00, 1, 15.00);
INSERT INTO `t_order_detail` VALUES (2, 1, 3, '冒菜套餐', 'https://picsum.photos/seed/d3/400/300', 18.00, 1, 18.00);
INSERT INTO `t_order_detail` VALUES (3, 2, 6, '红烧肉套餐', 'https://picsum.photos/seed/d6/400/300', 18.00, 1, 18.00);
INSERT INTO `t_order_detail` VALUES (4, 2, 7, '鸡腿饭', 'https://picsum.photos/seed/d7/400/300', 16.00, 1, 16.00);
INSERT INTO `t_order_detail` VALUES (5, 2, 8, '番茄炒蛋盖饭', 'https://picsum.photos/seed/d8/400/300', 12.00, 1, 12.00);
INSERT INTO `t_order_detail` VALUES (6, 3, 17, '珍珠奶茶', 'https://picsum.photos/seed/d17/400/300', 8.00, 1, 8.00);
INSERT INTO `t_order_detail` VALUES (7, 3, 18, '杨枝甘露', 'https://picsum.photos/seed/d18/400/300', 12.00, 1, 12.00);
INSERT INTO `t_order_detail` VALUES (8, 4, 23, '煎饼果子', 'https://picsum.photos/seed/d23/400/300', 7.00, 1, 7.00);
INSERT INTO `t_order_detail` VALUES (9, 4, 21, '炸鸡腿', 'https://picsum.photos/seed/d21/400/300', 8.00, 1, 8.00);
INSERT INTO `t_order_detail` VALUES (10, 4, 22, '烤面筋（5串）', 'https://picsum.photos/seed/d22/400/300', 6.00, 1, 6.00);
INSERT INTO `t_order_detail` VALUES (11, 5, 9, '兰州牛肉拉面', 'https://picsum.photos/seed/d9/400/300', 14.00, 1, 14.00);
INSERT INTO `t_order_detail` VALUES (12, 5, 10, '刀削面（油泼）', 'https://picsum.photos/seed/d10/400/300', 13.00, 1, 13.00);
INSERT INTO `t_order_detail` VALUES (13, 6, 18, '杨枝甘露', 'https://picsum.photos/seed/d18/400/300', 12.00, 1, 12.00);
INSERT INTO `t_order_detail` VALUES (14, 6, 19, '美式咖啡', 'https://picsum.photos/seed/d19/400/300', 10.00, 1, 10.00);
INSERT INTO `t_order_detail` VALUES (15, 7, 26, '炸薯条（大份）', 'https://picsum.photos/seed/d26/400/300', 8.00, 1, 8.00);
INSERT INTO `t_order_detail` VALUES (16, 7, 22, '烤面筋（5串）', 'https://picsum.photos/seed/d22/400/300', 6.00, 1, 6.00);
INSERT INTO `t_order_detail` VALUES (17, 8, 13, '砂锅豆腐', 'https://picsum.photos/seed/d13/400/300', 12.00, 1, 12.00);
INSERT INTO `t_order_detail` VALUES (18, 8, 14, '砂锅丸子', 'https://picsum.photos/seed/d14/400/300', 15.00, 1, 15.00);
INSERT INTO `t_order_detail` VALUES (19, 9, 1, '麻辣烫（大碗）', 'https://picsum.photos/seed/d1/400/300', 15.00, 1, 15.00);
INSERT INTO `t_order_detail` VALUES (20, 9, 2, '麻辣烫（小碗）', 'https://picsum.photos/seed/d2/400/300', 10.00, 1, 10.00);
INSERT INTO `t_order_detail` VALUES (21, 10, 1, '麻辣烫（大碗）', 'https://picsum.photos/seed/d1/400/300', 15.00, 1, 15.00);
INSERT INTO `t_order_detail` VALUES (22, 10, 3, '冒菜套餐', 'https://picsum.photos/seed/d3/400/300', 18.00, 1, 18.00);
INSERT INTO `t_order_detail` VALUES (23, 11, 1, '麻辣烫（大碗）', 'https://picsum.photos/seed/d1/400/300', 15.00, 1, 15.00);
INSERT INTO `t_order_detail` VALUES (24, 11, 3, '冒菜套餐', 'https://picsum.photos/seed/d3/400/300', 18.00, 1, 18.00);
INSERT INTO `t_order_detail` VALUES (25, 12, 6, '红烧肉套餐', 'https://picsum.photos/seed/d6/400/300', 18.00, 1, 18.00);
INSERT INTO `t_order_detail` VALUES (26, 12, 7, '鸡腿饭', 'https://picsum.photos/seed/d7/400/300', 16.00, 1, 16.00);
INSERT INTO `t_order_detail` VALUES (27, 13, 17, '珍珠奶茶', 'https://picsum.photos/seed/d17/400/300', 8.00, 1, 8.00);
INSERT INTO `t_order_detail` VALUES (28, 13, 18, '杨枝甘露', 'https://picsum.photos/seed/d18/400/300', 12.00, 1, 12.00);
INSERT INTO `t_order_detail` VALUES (29, 14, 23, '煎饼果子', 'https://picsum.photos/seed/d23/400/300', 7.00, 1, 7.00);
INSERT INTO `t_order_detail` VALUES (30, 14, 21, '炸鸡腿', 'https://picsum.photos/seed/d21/400/300', 8.00, 1, 8.00);
INSERT INTO `t_order_detail` VALUES (31, 14, 22, '烤面筋（5串）', 'https://picsum.photos/seed/d22/400/300', 6.00, 1, 6.00);
INSERT INTO `t_order_detail` VALUES (32, 15, 3, '冒菜套餐', 'https://picsum.photos/seed/d3/400/300', 18.00, 1, 18.00);
INSERT INTO `t_order_detail` VALUES (33, 16, 17, '珍珠奶茶', 'https://picsum.photos/seed/d17/400/300', 8.00, 1, 8.00);
INSERT INTO `t_order_detail` VALUES (34, 16, 18, '杨枝甘露', 'https://picsum.photos/seed/d18/400/300', 12.00, 1, 12.00);
INSERT INTO `t_order_detail` VALUES (35, 16, 19, '美式咖啡', 'https://picsum.photos/seed/d19/400/300', 10.00, 1, 10.00);
INSERT INTO `t_order_detail` VALUES (36, 17, 18, '杨枝甘露', 'https://picsum.photos/seed/d18/400/300', 12.00, 1, 12.00);
INSERT INTO `t_order_detail` VALUES (37, 17, 19, '美式咖啡', 'https://picsum.photos/seed/d19/400/300', 10.00, 1, 10.00);
INSERT INTO `t_order_detail` VALUES (38, 18, 2, '麻辣烫（小碗）', 'https://picsum.photos/seed/d2/400/300', 10.00, 1, 10.00);
INSERT INTO `t_order_detail` VALUES (39, 18, 1, '麻辣烫（大碗）', 'https://picsum.photos/seed/d1/400/300', 15.00, 1, 15.00);
INSERT INTO `t_order_detail` VALUES (40, 19, 12, '牛肉水饺（15个）', 'https://picsum.photos/seed/d12/400/300', 16.00, 1, 16.00);
INSERT INTO `t_order_detail` VALUES (41, 19, 11, '老北京炸酱面', 'https://picsum.photos/seed/d11/400/300', 12.00, 2, 24.00);
INSERT INTO `t_order_detail` VALUES (42, 19, 10, '刀削面（油泼）', 'https://picsum.photos/seed/d10/400/300', 13.00, 2, 26.00);
INSERT INTO `t_order_detail` VALUES (43, 19, 9, '兰州牛肉拉面', 'https://picsum.photos/seed/d9/400/300', 14.00, 1, 14.00);
INSERT INTO `t_order_detail` VALUES (44, 20, 14, '砂锅丸子', 'https://picsum.photos/seed/d14/400/300', 15.00, 1, 15.00);
INSERT INTO `t_order_detail` VALUES (45, 21, 4, '关东煮（10串）', 'https://picsum.photos/seed/d4/400/300', 12.00, 8, 96.00);
INSERT INTO `t_order_detail` VALUES (46, 21, 3, '冒菜套餐', 'https://picsum.photos/seed/d3/400/300', 18.00, 15, 270.00);
INSERT INTO `t_order_detail` VALUES (47, 21, 2, '麻辣烫（小碗）', 'https://picsum.photos/seed/d2/400/300', 10.00, 13, 130.00);
INSERT INTO `t_order_detail` VALUES (48, 21, 1, '麻辣烫（大碗）', 'https://picsum.photos/seed/d1/400/300', 15.00, 32, 480.00);
INSERT INTO `t_order_detail` VALUES (49, 22, 6, '红烧肉套餐', 'https://picsum.photos/seed/d6/400/300', 18.00, 1, 18.00);
INSERT INTO `t_order_detail` VALUES (50, 22, 8, '番茄炒蛋盖饭', 'https://picsum.photos/seed/d8/400/300', 12.00, 1, 12.00);
INSERT INTO `t_order_detail` VALUES (51, 22, 7, '鸡腿饭', 'https://picsum.photos/seed/d7/400/300', 16.00, 1, 16.00);
INSERT INTO `t_order_detail` VALUES (52, 23, 1, '麻辣烫（大碗）', 'https://picsum.photos/seed/d1/400/300', 15.00, 1, 15.00);
INSERT INTO `t_order_detail` VALUES (53, 24, 1, '麻辣烫（大碗）', 'https://picsum.photos/seed/d1/400/300', 15.00, 1, 15.00);
INSERT INTO `t_order_detail` VALUES (54, 25, 2, '麻辣烫（小碗）', 'https://picsum.photos/seed/d2/400/300', 10.00, 1, 10.00);
INSERT INTO `t_order_detail` VALUES (55, 26, 10, '刀削面（油泼）', 'https://picsum.photos/seed/d10/400/300', 13.00, 1, 13.00);
INSERT INTO `t_order_detail` VALUES (56, 26, 9, '兰州牛肉拉面', 'https://picsum.photos/seed/d9/400/300', 14.00, 1, 14.00);

-- ----------------------------
-- Table structure for t_seckill_activity
-- ----------------------------
-- ⚠️ 本表原属阶段 3 的增量脚本 migrate_seckill.sql，曾长时间**只存在于线上库、
--    不在本全量脚本里**——照本脚本建新库会少一张表，秒杀模块直接报"表不存在"。
--    2026-07-30 阶段 5 收尾时补入（与 t_order 缺列是同一类漂移）。
DROP TABLE IF EXISTS `t_seckill_activity`;
CREATE TABLE `t_seckill_activity`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '活动ID',
  `name` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '活动名称',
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
  INDEX `idx_dish_id`(`dish_id` ASC) USING BTREE,
  INDEX `idx_time`(`start_time` ASC, `end_time` ASC) USING BTREE,
  INDEX `idx_status`(`status` ASC) USING BTREE,
  CONSTRAINT `t_seckill_activity_ibfk_1` FOREIGN KEY (`dish_id`) REFERENCES `t_dish` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE = InnoDB AUTO_INCREMENT = 1 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '秒杀活动表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for t_user
-- ----------------------------
DROP TABLE IF EXISTS `t_user`;
CREATE TABLE `t_user`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '用户ID',
  `user_id` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '学号',
  `username` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '用户名',
  `password` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '密码(BCrypt加密)',
  `real_name` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '真实姓名',
  `phone` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '手机号',
  `email` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '邮箱',
  `role` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL DEFAULT 'student' COMMENT '角色: student/canteen_admin/system_admin',
  `avatar` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '头像URL',
  `status` tinyint NULL DEFAULT 1 COMMENT '状态 1-正常 0-禁用',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `user_id`(`user_id` ASC) USING BTREE,
  INDEX `idx_role`(`role` ASC) USING BTREE,
  INDEX `idx_status`(`status` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 12 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '用户表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Records of t_user
-- ----------------------------
-- 演示账号口令约定：学生 = 123456，食堂管理员 / 系统管理员 = admin123。
-- （bcrypt 每次加盐结果都不同，所以下面两批 hash 长得不一样是正常的，不代表口令不同。）
-- 管理员账号 1020 / 1021 不在这里——它们由后端 AdminInitializer 在首次启动时创建。
INSERT INTO `t_user` VALUES (1, '2024000', '测试同学', '$2a$10$TGnqRhspIHCw3CK0xJlote.uyWuW4FrSZpesuLVszlhQ/ilBprndW', '测试同学', '13800000001', '', 'student', '', 1, '2026-06-17 14:39:43', '2026-06-17 14:39:43');
INSERT INTO `t_user` VALUES (3, '2024001', '张三', '$2a$10$TGnqRhspIHCw3CK0xJlote.uyWuW4FrSZpesuLVszlhQ/ilBprndW', '张三', '13811111111', 'zhangsan@edu.cn', 'student', NULL, 1, '2025-09-01 08:30:00', '2026-06-17 14:45:12');
INSERT INTO `t_user` VALUES (4, '2024002', '李四', '$2a$10$TGnqRhspIHCw3CK0xJlote.uyWuW4FrSZpesuLVszlhQ/ilBprndW', '李四', '13822222222', 'lisi@edu.cn', 'student', NULL, 1, '2025-09-02 09:00:00', '2026-06-17 14:45:12');
INSERT INTO `t_user` VALUES (5, '2024003', '王五', '$2a$10$TGnqRhspIHCw3CK0xJlote.uyWuW4FrSZpesuLVszlhQ/ilBprndW', '王五', '13833333333', 'wangwu@edu.cn', 'student', NULL, 1, '2025-09-03 10:00:00', '2026-06-17 14:45:12');
INSERT INTO `t_user` VALUES (6, '2024004', '赵六', '$2a$10$TGnqRhspIHCw3CK0xJlote.uyWuW4FrSZpesuLVszlhQ/ilBprndW', '赵六', '13844444444', 'zhaoliu@edu.cn', 'student', NULL, 1, '2025-09-04 11:00:00', '2026-06-17 14:45:12');
INSERT INTO `t_user` VALUES (7, 'A00001', '赵师傅', '$2a$10$xKUFYi/k1vDrg0ubAGpqtuBCVaYo7OGWXo56lquycZFFW4HDX4HOO', '赵师傅', '13855555555', 'zhaoshifu@campus.cn', 'canteen_admin', NULL, 1, '2025-08-15 08:00:00', '2026-06-19 20:55:05');
INSERT INTO `t_user` VALUES (8, 'A00002', '钱师傅', '$2a$10$xKUFYi/k1vDrg0ubAGpqtuBCVaYo7OGWXo56lquycZFFW4HDX4HOO', '钱师傅', '13866666666', 'qianshifu@campus.cn', 'canteen_admin', NULL, 1, '2025-08-15 08:00:00', '2026-06-19 21:38:50');

-- ----------------------------
-- Table structure for t_window
-- ----------------------------
DROP TABLE IF EXISTS `t_window`;
CREATE TABLE `t_window`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '窗口ID',
  `canteen_id` bigint NOT NULL COMMENT '所属食堂ID',
  `name` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '窗口名称',
  `description` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '窗口描述',
  `admin_id` bigint NULL DEFAULT NULL COMMENT '管理员用户ID',
  `image` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '窗口图片',
  `status` tinyint NULL DEFAULT 1 COMMENT '状态 1-营业 0-歇业',
  `sort_order` int NULL DEFAULT 0 COMMENT '排序序号',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `admin_id`(`admin_id` ASC) USING BTREE,
  INDEX `idx_canteen_id`(`canteen_id` ASC) USING BTREE,
  CONSTRAINT `t_window_ibfk_1` FOREIGN KEY (`canteen_id`) REFERENCES `t_canteen` (`id`) ON DELETE CASCADE ON UPDATE RESTRICT,
  CONSTRAINT `t_window_ibfk_2` FOREIGN KEY (`admin_id`) REFERENCES `t_user` (`id`) ON DELETE SET NULL ON UPDATE RESTRICT
) ENGINE = InnoDB AUTO_INCREMENT = 7 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '窗口表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Records of t_window
-- ----------------------------
INSERT INTO `t_window` VALUES (1, 1, '1号窗口-小吃', '麻辣烫、冒菜、关东煮', 7, 'https://picsum.photos/seed/w1/400/300', 1, 1, '2025-08-15 08:00:00', '2026-06-17 14:45:12');
INSERT INTO `t_window` VALUES (2, 1, '2号窗口·精品快餐', '两荤一素套餐、盖浇饭', 8, 'https://picsum.photos/seed/w2/400/300', 1, 2, '2025-08-15 08:00:00', '2026-06-17 14:45:12');
INSERT INTO `t_window` VALUES (3, 2, '3号窗口·兰州拉面', '牛肉拉面、刀削面、炸酱面', NULL, 'https://picsum.photos/seed/w3/400/300', 1, 1, '2025-08-15 08:00:00', '2026-06-17 14:45:12');
INSERT INTO `t_window` VALUES (4, 2, '4号窗口·砂锅居', '砂锅豆腐、砂锅丸子、砂锅鸡', NULL, 'https://picsum.photos/seed/w4/400/300', 1, 2, '2025-08-15 08:00:00', '2026-06-17 14:45:12');
INSERT INTO `t_window` VALUES (5, 3, '5号窗口·快乐饮品', '奶茶、果茶、咖啡、冰沙', NULL, 'https://picsum.photos/seed/w5/400/300', 1, 1, '2025-08-20 08:00:00', '2026-06-17 14:45:12');
INSERT INTO `t_window` VALUES (6, 3, '6号窗口·风味小吃', '炸鸡、烤串、煎饼果子、手抓饼', NULL, 'https://picsum.photos/seed/w6/400/300', 1, 2, '2025-08-20 08:00:00', '2026-06-17 14:45:12');

-- ----------------------------
-- 演示秒杀活动（与 migrate_seckill.sql 第 4 节一致）
--   用 NOW() 相对时间：导入即开抢，12 小时后结束——保证新库建好就能演示秒杀
-- ----------------------------
INSERT INTO `t_seckill_activity` (`name`, `dish_id`, `seckill_price`, `seckill_stock`, `sold`, `start_time`, `end_time`, `status`)
SELECT '限时特价：冒菜套餐 5 折', 3, 9.00, 50, 0, NOW(), NOW() + INTERVAL 12 HOUR, 1
FROM dual
WHERE NOT EXISTS (SELECT 1 FROM `t_seckill_activity` WHERE `dish_id` = 3 AND `end_time` > NOW());

SET FOREIGN_KEY_CHECKS = 1;
