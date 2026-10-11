#!/usr/bin/env bash
# DB 直连基线压测重置脚本（幂等）
# 删掉压测菜 dish 27 产生的订单，重置库存 50 / 销量 0
set -e
DISH_ID=27

echo "[1/2] 删除压测菜相关订单（订单详情随外键级联删除）..."
docker exec ooc-mysql mysql -uroot -proot order_on_campus -e "
DELETE o FROM t_order o
JOIN t_order_detail od ON od.order_id = o.id
WHERE od.dish_id = ${DISH_ID};" 2>/dev/null

echo "[2/2] 重置压测菜库存与销量..."
docker exec ooc-mysql mysql -uroot -proot order_on_campus -e "
UPDATE t_dish SET stock=50, sales=0 WHERE id=${DISH_ID};" 2>/dev/null

echo "基线重置完成。"
