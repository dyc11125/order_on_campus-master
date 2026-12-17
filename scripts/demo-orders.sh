#!/usr/bin/env bash
# ============================================
# 演示订单数据：prepare / restore
#
# 用法：
#   bash scripts/demo-orders.sh prepare   # 灌 14 天演示订单，并重算评分
#   bash scripts/demo-orders.sh restore   # 删掉全部 DEMO 订单，重算 + 重建榜单
#
# 环境变量（可选）：
#   OOC_BASE_URL    默认 http://localhost:8099
#   OOC_ADMIN_USER  默认 1021（系统管理员演示账号）
#   OOC_ADMIN_PASS  默认 admin123
#
# 说明：
#   * 只操作 order_no LIKE 'DEMO-%' 的订单，真实订单不受影响；
#   * 后端未启动时会跳过 API 调用，提示到 /system/ops 手动点重算/重建；
#   * 演示数据不是真实订单，勿用于统计或对外宣称。
# ============================================
set -euo pipefail

MODE="${1:-}"
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
BASE_URL="${OOC_BASE_URL:-http://localhost:8099}"
ADMIN_USER="${OOC_ADMIN_USER:-1021}"
ADMIN_PASS="${OOC_ADMIN_PASS:-admin123}"

case "$MODE" in
  prepare)
    echo "[1/2] 灌入演示订单（14 天 × 2 单，order_no 前缀 DEMO-）..."
    docker exec -i ooc-mysql mysql -uroot -proot order_on_campus \
      < "$ROOT/docs/sql/demo_orders_prepare.sql"
    ;;
  restore)
    echo "[1/2] 删除全部 DEMO 演示订单..."
    docker exec -i ooc-mysql mysql -uroot -proot order_on_campus \
      < "$ROOT/docs/sql/demo_orders_restore.sql"
    ;;
  *)
    echo "用法: bash scripts/demo-orders.sh prepare|restore"
    exit 1
    ;;
esac

# 触发评分重算（准时率写入快照）；后端不在线时只提示，不失败
LOGIN="$(curl -s -X POST "$BASE_URL/api/v1/auth/login" \
  -H "Content-Type: application/json" \
  -d "{\"userId\":\"$ADMIN_USER\",\"password\":\"$ADMIN_PASS\"}" || true)"
TOKEN="$(printf '%s' "$LOGIN" | sed -n 's/.*"token":"\([^"]*\)".*/\1/p')"

if [ -z "$TOKEN" ]; then
  echo "⚠️ 后端未启动或管理员登录失败，已跳过 API 调用。"
  echo "   请打开 $BASE_URL/system/ops 手动点「重算今日评分」$([ "$MODE" = "restore" ] && echo '和「重建本周榜单」')。"
  exit 0
fi

echo "[2/2] 触发评分重算..."
curl -s -X POST "$BASE_URL/api/v1/windows/scores/recalc" \
  -H "Authorization: $TOKEN" >/dev/null
echo "✅ 评分快照已重算"

if [ "$MODE" = "restore" ]; then
  TODAY="$(date +%F)"
  echo "       重建 $TODAY 榜单..."
  curl -s -X POST "$BASE_URL/api/v1/rankings/rebuild?date=$TODAY" \
    -H "Authorization: $TOKEN" >/dev/null
  echo "✅ 榜单已重建"
fi

echo "完成。演示订单数："
docker exec ooc-mysql mysql -uroot -proot -N order_on_campus \
  -e "SELECT COUNT(*) FROM t_order WHERE order_no LIKE 'DEMO-%';" 2>/dev/null