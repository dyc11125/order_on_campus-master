#!/usr/bin/env bash
# 秒杀压测重置脚本（幂等，可重复执行）
# 用法：bash reset-seckill.sh [活动ID，默认8] [菜品库存，默认300]
# 1. 清 Redis 秒杀 key  2. 删秒杀订单+活动已售归零  3. 菜品库存重置
set -e
ACTIVITY_ID=${1:-8}
DISH_ID=19
DISH_STOCK=${2:-300}

echo "[1/3] 清理 Redis 秒杀 key..."
docker exec ooc-redis redis-cli DEL "seckill:stock:${ACTIVITY_ID}" >/dev/null
keys=$(docker exec ooc-redis redis-cli --scan --pattern "seckill:user:${ACTIVITY_ID}:*")
for k in $keys; do docker exec ooc-redis redis-cli DEL "$k" >/dev/null; done
echo "      已清理 $(echo "$keys" | wc -l) 个占位 key"

echo "[2/3] 清理秒杀订单并重置已售（同时把活动窗口拉到当前时间，保证可重复压测）..."
docker exec ooc-mysql mysql -uroot -proot order_on_campus -e "
DELETE FROM t_order WHERE seckill_activity_id=${ACTIVITY_ID};
UPDATE t_seckill_activity
   SET sold=0,
       start_time=DATE_SUB(NOW(), INTERVAL 1 HOUR),
       end_time=DATE_ADD(NOW(), INTERVAL 2 HOUR),
       status=1
 WHERE id=${ACTIVITY_ID};" 2>/dev/null

echo "[3/3] 重置菜品库存（dish ${DISH_ID} -> ${DISH_STOCK}）..."
docker exec ooc-mysql mysql -uroot -proot order_on_campus -e "
UPDATE t_dish SET stock=${DISH_STOCK} WHERE id=${DISH_ID};" 2>/dev/null

echo "重置完成。重新预热：后端重启 30 秒内定时任务自动预热；或调 POST /api/v1/seckill/activities/${ACTIVITY_ID}/preheat（需管理员 token）"
