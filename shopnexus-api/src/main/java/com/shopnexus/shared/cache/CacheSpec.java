package com.shopnexus.shared.cache;

import java.time.Duration;

import tools.jackson.core.type.TypeReference;

/**
 * Declares one Redis cache: its name, time-to-live and the exact Java type stored in it. Modules contribute
 * {@code CacheSpec} beans; {@link CacheConfig} turns them into typed, JSON-serialised Redis caches so cached values
 * are readable in Redis and deserialise to the right type without polymorphic type metadata.
 */
public record CacheSpec(String name, Duration ttl, TypeReference<?> type) {

    public static CacheSpec of(String name, Duration ttl, TypeReference<?> type) {
        return new CacheSpec(name, ttl, type);
    }
}
