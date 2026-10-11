-- 秒杀回补 Lua 脚本：MQ 投递失败 / 订单落库失败 / 订单取消时调用
-- KEYS[1]: 秒杀库存 key   seckill:stock:{activityId}
-- KEYS[2]: 一人一单 key   seckill:user:{activityId}:{userId}
-- 库存回补仅在 key 仍存在时 INCR（活动结束后 key 已过期，防止"复活"脏库存）
-- 一人一单占位直接删除（用户可重新参与或释放名额）
if redis.call('EXISTS', KEYS[1]) == 1 then
    redis.call('INCR', KEYS[1])
end
redis.call('DEL', KEYS[2])
return 1
