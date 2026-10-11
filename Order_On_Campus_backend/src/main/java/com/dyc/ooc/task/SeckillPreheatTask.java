package com.dyc.ooc.task;

import com.dyc.ooc.service.TSeckillActivityService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 秒杀库存预热定时任务
 * <p>
 * 每 30 秒扫描一次：开抢前 60 秒内、且未结束的启用活动 → 把库存预热进 Redis。
 * 预热幂等（setIfAbsent），后端重启/Redis 数据丢失后也能靠它自动补预热。
 * 库存 key 带 TTL（活动结束 + 1h），活动结束后自动过期，无需手动清理。
 */
@Slf4j
@Component
public class SeckillPreheatTask {

    @Autowired
    private TSeckillActivityService tSeckillActivityService;

    @Scheduled(fixedDelay = 30_000, initialDelay = 5_000)
    public void scanAndPreheat() {
        tSeckillActivityService.preheatUpcoming();
    }
}
