-- 秒杀库存扣减 Lua 脚本
-- 参数: KEYS[1] = 库存Key, KEYS[2] = 用户已下单Key, ARGV[1] = userId
-- 返回: 0-成功, 1-库存不足, 2-重复下单

local stockKey = KEYS[1]
local orderedKey = KEYS[2]
local userId = ARGV[1]

-- 1. 检查用户是否已下单（一人一单）
local isOrdered = redis.call('GET', orderedKey)
if isOrdered then
    return 2  -- 重复下单
end

-- 2. 获取当前库存
local stock = tonumber(redis.call('GET', stockKey))
if not stock or stock <= 0 then
    return 1  -- 库存不足
end

-- 3. 扣减库存（原子操作）
redis.call('DECRBY', stockKey, 1)

-- 4. 标记用户已下单
redis.call('SET', orderedKey, '1', 'EX', 86400)  -- 24小时过期

return 0  -- 成功
