package com.foxl0323.smartcampus.ai;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

/**
 * 单机内存滑动窗口限流器（按 userId）。窗口 60 秒，防瞬时刷接口。
 * 局限：重启清零、多实例不共享——当前单实例够用，多实例时换 Redis 方案。
 */
@Component
public class BurstRateLimiter {

    private static final long WINDOW_MILLIS = 60_000;

    private final Map<Long, Deque<Long>> hits = new ConcurrentHashMap<>();

    /** 尝试获取一次配额：窗口内未超限则记录并返回 true */
    public boolean tryAcquire(Long userId, int maxPerWindow) {
        long now = System.currentTimeMillis();
        long cutoff = now - WINDOW_MILLIS;
        Deque<Long> queue = hits.computeIfAbsent(userId, k -> new ArrayDeque<>());
        synchronized (queue) {
            while (!queue.isEmpty() && queue.peekFirst() < cutoff) {
                queue.pollFirst();
            }
            if (queue.size() >= maxPerWindow) {
                return false;
            }
            queue.addLast(now);
        }
        return true;
    }
}
