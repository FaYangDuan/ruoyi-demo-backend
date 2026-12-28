package com.ruoyi.common.core.redis;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.regex.Pattern;
import jakarta.annotation.PreDestroy;
import org.springframework.stereotype.Component;

/**
 * 纯 Java 内存 TTL 缓存实现（零 Redis 本地演示替代）
 *
 * @author ruoyi
 **/
@SuppressWarnings(value = { "unchecked", "rawtypes" })
@Component
public class RedisCache
{
    private static final long NO_EXPIRE = -1L;

    private final ConcurrentHashMap<String, CacheEntry> store = new ConcurrentHashMap<>();

    private final ScheduledExecutorService cleaner;

    public RedisCache()
    {
        this.cleaner = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread thread = new Thread(r, "in-memory-redis-cache-cleaner");
            thread.setDaemon(true);
            return thread;
        });
        this.cleaner.scheduleAtFixedRate(this::evictExpired, 60, 60, TimeUnit.SECONDS);
    }

    @PreDestroy
    public void destroy()
    {
        this.cleaner.shutdownNow();
    }

    private static final class CacheEntry
    {
        final Object value;
        volatile long expireAtMillis;

        CacheEntry(Object value, long expireAtMillis)
        {
            this.value = value;
            this.expireAtMillis = expireAtMillis;
        }

        boolean isExpired(long now)
        {
            return expireAtMillis != NO_EXPIRE && now >= expireAtMillis;
        }
    }

    private CacheEntry getValidEntry(final String key)
    {
        if (key == null)
        {
            return null;
        }
        CacheEntry entry = store.get(key);
        if (entry == null)
        {
            return null;
        }
        if (entry.isExpired(System.currentTimeMillis()))
        {
            store.remove(key, entry);
            return null;
        }
        return entry;
    }

    private void evictExpired()
    {
        long now = System.currentTimeMillis();
        store.entrySet().removeIf(e -> e.getValue().isExpired(now));
    }

    /**
     * 缓存基本的对象，Integer、String、实体类等
     *
     * @param key 缓存的键值
     * @param value 缓存的值
     */
    public <T> void setCacheObject(final String key, final T value)
    {
        store.put(key, new CacheEntry(value, NO_EXPIRE));
    }

    /**
     * 缓存基本的对象，Integer、String、实体类等
     *
     * @param key 缓存的键值
     * @param value 缓存的值
     * @param timeout 时间
     * @param timeUnit 时间颗粒度
     */
    public <T> void setCacheObject(final String key, final T value, final Integer timeout, final TimeUnit timeUnit)
    {
        long expireAt = NO_EXPIRE;
        if (timeout != null && timeout > 0 && timeUnit != null)
        {
            expireAt = System.currentTimeMillis() + timeUnit.toMillis(timeout);
        }
        store.put(key, new CacheEntry(value, expireAt));
    }

    /**
     * 设置有效时间
     *
     * @param key 缓存键
     * @param timeout 超时时间（秒）
     * @return true=设置成功；false=设置失败
     */
    public boolean expire(final String key, final long timeout)
    {
        return expire(key, timeout, TimeUnit.SECONDS);
    }

    /**
     * 设置有效时间
     *
     * @param key 缓存键
     * @param timeout 超时时间
     * @param unit 时间单位
     * @return true=设置成功；false=设置失败
     */
    public boolean expire(final String key, final long timeout, final TimeUnit unit)
    {
        CacheEntry entry = getValidEntry(key);
        if (entry == null)
        {
            return false;
        }
        if (timeout <= 0)
        {
            store.remove(key, entry);
            return true;
        }
        entry.expireAtMillis = System.currentTimeMillis() + unit.toMillis(timeout);
        return true;
    }

    /**
     * 获取有效时间（秒）
     *
     * @param key 缓存键
     * @return 有效时间（-1 表示永不过期，-2 表示不存在）
     */
    public long getExpire(final String key)
    {
        CacheEntry entry = getValidEntry(key);
        if (entry == null)
        {
            return -2L;
        }
        if (entry.expireAtMillis == NO_EXPIRE)
        {
            return -1L;
        }
        long remaining = entry.expireAtMillis - System.currentTimeMillis();
        return remaining <= 0 ? 0L : TimeUnit.MILLISECONDS.toSeconds(remaining);
    }

    /**
     * 判断 key 是否存在
     *
     * @param key 键
     * @return true 存在 false 不存在
     */
    public Boolean hasKey(String key)
    {
        return getValidEntry(key) != null;
    }

    /**
     * 获得缓存的基本对象。
     *
     * @param key 缓存键值
     * @return 缓存键值对应的数据
     */
    public <T> T getCacheObject(final String key)
    {
        CacheEntry entry = getValidEntry(key);
        return entry == null ? null : (T) entry.value;
    }

    /**
     * 删除单个对象
     *
     * @param key 键
     */
    public boolean deleteObject(final String key)
    {
        return key != null && store.remove(key) != null;
    }

    /**
     * 删除集合对象
     *
     * @param collection 多个对象
     * @return 是否删除了至少一个键
     */
    public boolean deleteObject(final Collection collection)
    {
        if (collection == null || collection.isEmpty())
        {
            return false;
        }
        boolean removed = false;
        for (Object key : collection)
        {
            if (key != null && store.remove(String.valueOf(key)) != null)
            {
                removed = true;
            }
        }
        return removed;
    }

    /**
     * 缓存List数据
     *
     * @param key 缓存的键值
     * @param dataList 待缓存的List数据
     * @return 缓存的对象个数
     */
    public <T> long setCacheList(final String key, final List<T> dataList)
    {
        if (dataList == null)
        {
            return 0L;
        }
        List<T> copy = Collections.synchronizedList(new ArrayList<>(dataList));
        store.put(key, new CacheEntry(copy, NO_EXPIRE));
        return copy.size();
    }

    /**
     * 获得缓存的list对象
     *
     * @param key 缓存的键值
     * @return 缓存键值对应的数据
     */
    public <T> List<T> getCacheList(final String key)
    {
        CacheEntry entry = getValidEntry(key);
        if (entry == null || !(entry.value instanceof List))
        {
            return Collections.emptyList();
        }
        return new ArrayList<>((List<T>) entry.value);
    }

    /**
     * 缓存Set
     *
     * @param key 缓存键值
     * @param dataSet 缓存的数据
     * @return 缓存的数据集合
     */
    public <T> Set<T> setCacheSet(final String key, final Set<T> dataSet)
    {
        Set<T> copy = ConcurrentHashMap.newKeySet();
        if (dataSet != null)
        {
            copy.addAll(dataSet);
        }
        store.put(key, new CacheEntry(copy, NO_EXPIRE));
        return copy;
    }

    /**
     * 获得缓存的set
     *
     * @param key 键
     * @return Set 数据
     */
    public <T> Set<T> getCacheSet(final String key)
    {
        CacheEntry entry = getValidEntry(key);
        if (entry == null || !(entry.value instanceof Set))
        {
            return Collections.emptySet();
        }
        return new HashSet<>((Set<T>) entry.value);
    }

    /**
     * 缓存Map
     *
     * @param key 键
     * @param dataMap Map 数据
     */
    public <T> void setCacheMap(final String key, final Map<String, T> dataMap)
    {
        if (dataMap != null)
        {
            ConcurrentHashMap<String, Object> map = new ConcurrentHashMap<>(dataMap);
            store.put(key, new CacheEntry(map, NO_EXPIRE));
        }
    }

    /**
     * 获得缓存的Map
     *
     * @param key 键
     * @return Map 数据
     */
    public <T> Map<String, T> getCacheMap(final String key)
    {
        CacheEntry entry = getValidEntry(key);
        if (entry == null || !(entry.value instanceof Map))
        {
            return Collections.emptyMap();
        }
        return new HashMap<>((Map<String, T>) entry.value);
    }

    /**
     * 往Hash中存入数据
     *
     * @param key 缓存键
     * @param hKey Hash键
     * @param value 值
     */
    public <T> void setCacheMapValue(final String key, final String hKey, final T value)
    {
        CacheEntry entry = store.compute(key, (k, existing) -> {
            long now = System.currentTimeMillis();
            if (existing == null || existing.isExpired(now) || !(existing.value instanceof ConcurrentHashMap))
            {
                return new CacheEntry(new ConcurrentHashMap<String, Object>(), NO_EXPIRE);
            }
            return existing;
        });
        ((ConcurrentHashMap<String, Object>) entry.value).put(hKey, value);
    }

    /**
     * 获取Hash中的数据
     *
     * @param key 缓存键
     * @param hKey Hash键
     * @return Hash中的对象
     */
    public <T> T getCacheMapValue(final String key, final String hKey)
    {
        CacheEntry entry = getValidEntry(key);
        if (entry == null || !(entry.value instanceof Map))
        {
            return null;
        }
        return (T) ((Map<String, Object>) entry.value).get(hKey);
    }

    /**
     * 获取多个Hash中的数据
     *
     * @param key 缓存键
     * @param hKeys Hash键集合
     * @return Hash对象集合
     */
    public <T> List<T> getMultiCacheMapValue(final String key, final Collection<Object> hKeys)
    {
        List<T> result = new ArrayList<>();
        if (hKeys == null)
        {
            return result;
        }
        CacheEntry entry = getValidEntry(key);
        Map<String, Object> map = (entry != null && entry.value instanceof Map) ? (Map<String, Object>) entry.value : null;
        for (Object hKey : hKeys)
        {
            result.add(map == null ? null : (T) map.get(String.valueOf(hKey)));
        }
        return result;
    }

    /**
     * 删除Hash中的某条数据
     *
     * @param key 缓存键
     * @param hKey Hash键
     * @return 是否成功
     */
    public boolean deleteCacheMapValue(final String key, final String hKey)
    {
        CacheEntry entry = getValidEntry(key);
        if (entry == null || !(entry.value instanceof Map))
        {
            return false;
        }
        return ((Map<String, Object>) entry.value).remove(hKey) != null;
    }

    /**
     * 获得缓存的基本对象列表（支持 * 与 ? 通配符）
     *
     * @param pattern 字符串前缀或通配模式
     * @return 匹配的键集合
     */
    public Collection<String> keys(final String pattern)
    {
        evictExpired();
        if (pattern == null || "*".equals(pattern))
        {
            return new HashSet<>(store.keySet());
        }
        Pattern regex = globToRegex(pattern);
        Set<String> matched = new HashSet<>();
        long now = System.currentTimeMillis();
        for (Map.Entry<String, CacheEntry> e : store.entrySet())
        {
            if (!e.getValue().isExpired(now) && regex.matcher(e.getKey()).matches())
            {
                matched.add(e.getKey());
            }
        }
        return matched;
    }

    /**
     * 原子自增并在首次创建/过期重建时设置 TTL（供限流切面使用）
     */
    public long incrementWithExpire(final String key, final long timeoutSeconds)
    {
        long now = System.currentTimeMillis();
        long expireAt = timeoutSeconds > 0 ? now + TimeUnit.SECONDS.toMillis(timeoutSeconds) : NO_EXPIRE;
        AtomicLong counter = (AtomicLong) store.compute(key, (k, existing) -> {
            if (existing == null || existing.isExpired(now) || !(existing.value instanceof AtomicLong))
            {
                return new CacheEntry(new AtomicLong(0L), expireAt);
            }
            return existing;
        }).value;
        return counter.incrementAndGet();
    }

    /**
     * 获取当前有效缓存条目数
     */
    public long size()
    {
        evictExpired();
        return store.size();
    }

    private static Pattern globToRegex(String glob)
    {
        StringBuilder sb = new StringBuilder("^");
        for (int i = 0; i < glob.length(); i++)
        {
            char c = glob.charAt(i);
            switch (c)
            {
                case '*':
                    sb.append(".*");
                    break;
                case '?':
                    sb.append('.');
                    break;
                case '\\':
                case '.':
                case '[':
                case ']':
                case '{':
                case '}':
                case '(':
                case ')':
                case '+':
                case '-':
                case '^':
                case '$':
                case '|':
                    sb.append('\\').append(c);
                    break;
                default:
                    sb.append(c);
            }
        }
        sb.append('$');
        return Pattern.compile(sb.toString());
    }
}
