-- 秒杀回补 Lua 脚本：MQ 投递失败 / 订单落库失败 / 订单取消时调用
-- KEYS[1]: 秒杀库存 key   seckill:stock:{activityId}
-- KEYS[2]: 一人一单 key   seckill:user:{activityId}:{userId}
-- 库存回补判两个条件（缺一不可），保证重复调用不会重复加库存（幂等）：
--   ① 库存 key 仍存在——活动结束后 key 已过期，防止"复活"脏库存；
--   ② 占位 key 仍存在——它是「这个名额还没释放」的存根，存根已不在说明已回补过
--      （如消费者落库成功后、ack 前崩溃 → 消息重投 → 第二次落库撞唯一索引再次回补）
-- 占位释放保持无条件删除（DEL 本身幂等，不存在时是空操作）
if redis.call('EXISTS', KEYS[1]) == 1 and redis.call('EXISTS', KEYS[2]) == 1 then
    redis.call('INCR', KEYS[1])
end
redis.call('DEL', KEYS[2])
return 1
