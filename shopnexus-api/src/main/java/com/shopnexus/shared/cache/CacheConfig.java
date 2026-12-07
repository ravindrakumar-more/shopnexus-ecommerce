package com.shopnexus.shared.cache;

import java.time.Duration;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.cache.autoconfigure.RedisCacheManagerBuilderCustomizer;
import org.springframework.cache.Cache;
import org.springframework.cache.annotation.CachingConfigurer;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.interceptor.CacheErrorHandler;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.cache.RedisCacheConfiguration;
import org.springframework.data.redis.serializer.JacksonJsonRedisSerializer;
import org.springframework.data.redis.serializer.RedisSerializationContext.SerializationPair;
import org.springframework.data.redis.serializer.StringRedisSerializer;

import tools.jackson.databind.json.JsonMapper;

/**
 * Redis cache configuration.
 * <ul>
 * <li>every cache is declared by a {@link CacheSpec} bean (name, TTL, value type)</li>
 * <li>keys are namespaced with {@code shopnexus::} and values stored as plain JSON</li>
 * <li>cache failures never break a request: they are logged and the call falls through to the database</li>
 * </ul>
 */
@Configuration(proxyBeanMethods = false)
@EnableCaching
public class CacheConfig implements CachingConfigurer {

    private static final Logger log = LoggerFactory.getLogger(CacheConfig.class);

    @Bean
    RedisCacheManagerBuilderCustomizer shopnexusCaches(List<CacheSpec> specs, JsonMapper jsonMapper,
            @Value("${shopnexus.cache.key-prefix:shopnexus::}") String prefix) {
        return builder -> {
            builder.cacheDefaults(base(prefix, Duration.ofMinutes(10)));
            builder.enableStatistics(); // hit/miss metrics per cache → Prometheus/Grafana
            for (CacheSpec spec : specs) {
                var type = jsonMapper.getTypeFactory().constructType(spec.type());
                var serializer = new JacksonJsonRedisSerializer<>(jsonMapper, type);
                builder.withCacheConfiguration(spec.name(),
                        base(prefix, spec.ttl()).serializeValuesWith(SerializationPair.fromSerializer(serializer)));
            }
        };
    }

    private static RedisCacheConfiguration base(String prefix, Duration ttl) {
        return RedisCacheConfiguration.defaultCacheConfig()
                .entryTtl(ttl)
                .disableCachingNullValues()
                .prefixCacheNameWith(prefix)
                .serializeKeysWith(SerializationPair.fromSerializer(new StringRedisSerializer()));
    }

    @Override
    public CacheErrorHandler errorHandler() {
        return new CacheErrorHandler() {
            @Override
            public void handleCacheGetError(RuntimeException e, Cache cache, Object key) {
                log.warn("Cache GET failed for {}::{} — falling back to source: {}", cache.getName(), key, e.getMessage());
            }

            @Override
            public void handleCachePutError(RuntimeException e, Cache cache, Object key, Object value) {
                log.warn("Cache PUT failed for {}::{}: {}", cache.getName(), key, e.getMessage());
            }

            @Override
            public void handleCacheEvictError(RuntimeException e, Cache cache, Object key) {
                log.warn("Cache EVICT failed for {}::{}: {}", cache.getName(), key, e.getMessage());
            }

            @Override
            public void handleCacheClearError(RuntimeException e, Cache cache) {
                log.warn("Cache CLEAR failed for {}: {}", cache.getName(), e.getMessage());
            }
        };
    }
}
