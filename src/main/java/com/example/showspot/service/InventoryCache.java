package com.example.showspot.service;

import com.example.showspot.service.BookingService.SeatView;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;
import tools.jackson.databind.ObjectMapper;
import java.time.Duration;
import java.util.*;
import java.util.function.Supplier;

@Component
@Profile("redis")
@RequiredArgsConstructor
@Slf4j
public class InventoryCache {
    private final StringRedisTemplate redis;
    private final ObjectMapper mapper;

    public record Changed(Long showId) {}

    private String key(Long id) {
        return "showspot:v1:seats:" + id;
    }

    public List<SeatView> read(Long id, Supplier<List<SeatView>> load) {
        try {
            var json = redis.opsForValue().get(key(id));
            if (json != null) return List.of(mapper.readValue(json, SeatView[].class));
        } catch (DataAccessException | tools.jackson.core.JacksonException e) {
            log.warn("Inventory cache read failed for show {}", id);
            return load.get();
        }
        var seats = load.get();
        try {
            redis.opsForValue().set(key(id), mapper.writeValueAsString(seats), Duration.ofSeconds(15));
        } catch (DataAccessException | tools.jackson.core.JacksonException e) {
            log.warn("Inventory cache write failed for show {}", id);
        }
        return seats;
    }

    @TransactionalEventListener
    public void invalidate(Changed event) {
        try {
            redis.delete(key(event.showId()));
        } catch (DataAccessException e) {
            log.warn("Inventory cache eviction failed for show {}", event.showId());
        }
    }
}
