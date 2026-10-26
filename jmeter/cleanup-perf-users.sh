#!/usr/bin/env bash
# 演示环境清理：删掉压测脚本批量注册的 perf0001..perf0500 账号
#
# 为什么需要它：
#   jmeter/seckill-*.jmx 的第一个取样器就是「1-注册」（POST /api/v1/auth/register），
#   用户池来自 users.csv。也就是说**每跑一次压测，这 500 个账号就会被建回来一次**，
#   把登录页的「学号」下拉框冲成 500 多项。
#   所以「跑完压测之后 / 演示之前」执行一次本脚本，恢复成干净状态。
#
# 为什么删了是安全的（2026-10 实测）：
#   这些账号在 t_order / t_cart / t_evaluation / t_notification
#   以及 t_canteen.admin_id / t_window.admin_id 里的引用数**全是 0**，
#   没有产生过任何订单，删除不会触发外键错误。
#   注意本库**是有外键的**（子表 user_id → t_user.id），别拿这个脚本的结论
#   去删有订单的账号——那种会直接报 FK 错误。
#
# 幂等：可重复执行，删 0 行也算成功。
# 用法：bash cleanup-perf-users.sh
set -e

echo "[1/1] 删除压测账号 perf* ..."
docker exec ooc-mysql mysql --default-character-set=utf8mb4 -uroot -proot order_on_campus -e "
DELETE FROM t_user WHERE user_id LIKE 'perf%';
SELECT COUNT(*) AS remaining_perf FROM t_user WHERE user_id LIKE 'perf%';" 2>/dev/null

echo "剩余账号："
docker exec ooc-mysql mysql --default-character-set=utf8mb4 -uroot -proot order_on_campus -e "
SELECT role, COUNT(*) AS cnt FROM t_user GROUP BY role;" 2>/dev/null

echo "清理完成。"