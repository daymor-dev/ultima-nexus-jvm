/*
 * Copyright (C) 2025 daymor.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package dev.daymor.ultimanexus.jvm.configuration.spring.mvc.idempotency;

import java.util.List;

import javax.sql.DataSource;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.serializer.JacksonJsonRedisSerializer;
import org.springframework.data.redis.serializer.StringRedisSerializer;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.servlet.HandlerMapping;

import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.idempotency.CachedIdempotentResponse;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.idempotency.IdempotencyKeyFilter;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.idempotency.IdempotencyStore;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.idempotency.JdbcIdempotencyStore;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.idempotency.RedisIdempotencyStore;

/**
 * Spring Boot auto-configuration registering the framework's
 * {@link IdempotencyKeyFilter} and the {@link IdempotencyStore}
 * backend selected by {@code ultima-nexus.idempotency.store}.
 *
 * <p>
 * Activation is conditional on the framework's
 * {@link IdempotencyKeyFilter} being on the classpath and on the
 * {@code ultima-nexus.idempotency.enabled} runtime toggle being unset
 * or {@code true}. A single {@link IdempotencyStore} bean is shared by
 * the single-resource write path (this filter) and the bulk path, so
 * the chosen backend and time-to-live apply uniformly.
 * </p>
 *
 * <p>
 * The store backend is selected by the
 * {@code ultima-nexus.idempotency.store} property:
 * </p>
 * <ul>
 * <li>{@code in-memory} (default) — a Caffeine cache, single-instance
 * only;</li>
 * <li>{@code redis} — a shared Redis cache, requiring Spring Data
 * Redis (and a {@link RedisConnectionFactory}) on the classpath;</li>
 * <li>{@code database} — a relational table, requiring Spring JDBC
 * (and a {@link DataSource}) on the classpath.</li>
 * </ul>
 *
 * <p>
 * The Redis and database stores live in nested configurations guarded
 * by {@link ConditionalOnClass}, so the auto-configuration parses
 * cleanly even when neither driver is on the classpath. Every store
 * bean is {@link ConditionalOnMissingBean}, so an application may
 * still register its own {@link IdempotencyStore} to override the
 * selection entirely.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    IdempotencyKeyFilter
 * @see    IdempotencyProperties
 * @since  0.9.0
 */
@AutoConfiguration
@ConditionalOnClass(IdempotencyKeyFilter.class)
@ConditionalOnProperty(prefix = IdempotencyAutoConfig.PROPERTY_PREFIX, name = "enabled", matchIfMissing = true)
@EnableConfigurationProperties(IdempotencyProperties.class)
public class IdempotencyAutoConfig {

    /** Root prefix of the framework's idempotency configuration properties. */
    static final String PROPERTY_PREFIX = "ultima-nexus.idempotency";

    /**
     * Registers the in-memory Caffeine store — the default backend,
     * selected when {@code ultima-nexus.idempotency.store} is unset or
     * {@code in-memory}.
     *
     * @param  properties the resolved runtime properties.
     * @return            the Caffeine-backed store.
     */
    @Bean
    @ConditionalOnMissingBean
    @ConditionalOnProperty(prefix = PROPERTY_PREFIX, name = "store", havingValue = "in-memory", matchIfMissing = true)
    public IdempotencyStore ultimaNexusIdempotencyStore(final IdempotencyProperties properties) {

        return new CaffeineIdempotencyStore(properties.ttl(), properties.maxSize(), properties.inFlightTimeout());
    }

    /**
     * Registers the framework's {@link IdempotencyKeyFilter} bean.
     * Spring Boot picks it up automatically and wires it into the
     * filter chain.
     *
     * @param  handlerMappings the Spring MVC handler mappings.
     * @param  store           the configured store.
     * @return                 the registered filter.
     */
    @Bean
    @ConditionalOnMissingBean
    public IdempotencyKeyFilter ultimaNexusIdempotencyKeyFilter(
        final List<HandlerMapping> handlerMappings, final IdempotencyStore store) {

        return new IdempotencyKeyFilter(handlerMappings, store);
    }

    /**
     * Nested configuration registering the Redis-backed store,
     * activated only when Spring Data Redis is on the classpath and
     * {@code ultima-nexus.idempotency.store=redis}.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass(RedisConnectionFactory.class)
    @ConditionalOnProperty(prefix = PROPERTY_PREFIX, name = "store", havingValue = "redis")
    static class RedisStoreConfiguration {

        /**
         * Registers the Redis-backed store. The backing
         * {@link RedisTemplate} serializes the cached response as JSON
         * so no JDK-serialization reachability metadata is required for
         * native image.
         *
         * @param  properties        the resolved runtime properties.
         * @param  connectionFactory the auto-configured Redis
         *                           connection factory.
         * @return                   the Redis-backed store.
         */
        @Bean
        @ConditionalOnMissingBean
        IdempotencyStore ultimaNexusRedisIdempotencyStore(
            final IdempotencyProperties properties, final RedisConnectionFactory connectionFactory) {

            final RedisTemplate<String, CachedIdempotentResponse> template = new RedisTemplate<>();
            template.setConnectionFactory(connectionFactory);
            template.setKeySerializer(new StringRedisSerializer());
            template.setValueSerializer(new JacksonJsonRedisSerializer<>(CachedIdempotentResponse.class));
            template.afterPropertiesSet();
            return new RedisIdempotencyStore(template, properties.ttl(), properties.inFlightTimeout());
        }
    }

    /**
     * Nested configuration registering the database-backed store,
     * activated only when Spring JDBC is on the classpath and
     * {@code ultima-nexus.idempotency.store=database}.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass(JdbcTemplate.class)
    @ConditionalOnProperty(prefix = PROPERTY_PREFIX, name = "store", havingValue = "database")
    static class JdbcStoreConfiguration {

        /**
         * Registers the database-backed store. The application must
         * provision the {@code un_idempotency_keys} table; see
         * {@link JdbcIdempotencyStore} for the DDL.
         *
         * @param  properties the resolved runtime properties.
         * @param  dataSource the application's data source.
         * @return            the database-backed store.
         */
        @Bean
        @ConditionalOnMissingBean
        IdempotencyStore
            ultimaNexusJdbcIdempotencyStore(final IdempotencyProperties properties, final DataSource dataSource) {

            return new JdbcIdempotencyStore(new JdbcTemplate(dataSource), properties.ttl(),
                properties.inFlightTimeout());
        }
    }
}
