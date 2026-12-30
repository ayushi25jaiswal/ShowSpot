package com.example.showspot.service;

import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.*;
import org.springframework.data.redis.RedisConnectionFailureException;
import tools.jackson.databind.ObjectMapper;
import java.time.Duration;
import java.util.List;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class InventoryCacheTests {
    private final StringRedisTemplate redis = mock(StringRedisTemplate.class);
    private final InventoryCache cache = new InventoryCache(redis, new ObjectMapper());

    @Test
    @SuppressWarnings("unchecked")
    void cacheHitSkipsQueryAndChangesEvictTheShow() {
        ValueOperations<String, String> values = mock(ValueOperations.class);
        when(redis.opsForValue()).thenReturn(values);
        String key = "showspot:v1:seats:1";
        when(values.get(key)).thenReturn(null, "[]");
        cache.read(1L, List::of);
        verify(values).set(key, "[]", Duration.ofSeconds(15));
        assertThat(cache.read(1L, () -> { throw new AssertionError("Unexpected query"); })).isEmpty();
        cache.invalidate(new InventoryCache.Changed(1L));
        verify(redis).delete(key);
    }

    @Test
    void databaseStillServesInventoryWhenRedisIsOffline() {
        when(redis.opsForValue()).thenThrow(new RedisConnectionFailureException("offline"));
        assertThat(cache.read(1L, List::of)).isEmpty();
    }
}
