package com.ruoyi;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Collection;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import com.ruoyi.common.core.redis.RedisCache;

/**
 * 纯 Java 内存 TTL RedisCache 单元测试
 */
class RedisCacheTest
{
    private final RedisCache redisCache = new RedisCache();

    @AfterEach
    void tearDown()
    {
        redisCache.destroy();
    }

    @Test
    void shouldStoreExpireAndMatchKeys() throws InterruptedException
    {
        redisCache.setCacheObject("login_tokens:u1", "token-alpha", 60, TimeUnit.SECONDS);
        redisCache.setCacheObject("login_tokens:u2", "token-beta", 60, TimeUnit.SECONDS);
        redisCache.setCacheObject("sys_config:captcha", "false");

        assertEquals("token-alpha", redisCache.getCacheObject("login_tokens:u1"));
        assertTrue(redisCache.hasKey("sys_config:captcha"));

        Collection<String> matched = redisCache.keys("login_tokens:*");
        assertEquals(2, matched.size());
        assertTrue(matched.contains("login_tokens:u1"));
        assertTrue(matched.contains("login_tokens:u2"));

        redisCache.setCacheObject("ephemeral:key", "bye", 50, TimeUnit.MILLISECONDS);
        assertEquals("bye", redisCache.getCacheObject("ephemeral:key"));
        Thread.sleep(80L);
        assertNull(redisCache.getCacheObject("ephemeral:key"));
        assertFalse(redisCache.hasKey("ephemeral:key"));

        redisCache.setCacheList("dict:list", List.of("a", "b"));
        assertEquals(List.of("a", "b"), redisCache.getCacheList("dict:list"));

        assertTrue(redisCache.deleteObject("login_tokens:u1"));
        assertFalse(redisCache.hasKey("login_tokens:u1"));
    }
}
