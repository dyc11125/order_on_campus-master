-- 秒杀抢购 Lua 脚本（原子执行：Redis 单线程串行执行脚本，天然无竞态）
-- KEYS[1]: 秒杀库存 key   seckill:stock:{activityId}
-- KEYS[2]: 一人一单 key   seckill:user:{activityId}:{userId}
-- ARGV[1]: 一人一单 key 的 TTL（秒）
-- 返回值:
--   -1 库存不足（已抢光）
--   -2 已抢过（一人一单）
--   -3 库存 key 不存在（未预热）
--   >=0 抢购成功，返回扣减后的剩余库存
local stock = redis.call('GET', KEYS[1])
if not stock then
    return -3
end
if tonumber(stock) <= 0 then
    return -1
end
-- SET NX EX：占位成功才继续，天然实现一人一单
if redis.call('SET', KEYS[2], '1', 'NX', 'EX', ARGV[1]) == false then
    return -2
end
redis.call('DECR', KEYS[1])
return tonumber(stock) - 1
