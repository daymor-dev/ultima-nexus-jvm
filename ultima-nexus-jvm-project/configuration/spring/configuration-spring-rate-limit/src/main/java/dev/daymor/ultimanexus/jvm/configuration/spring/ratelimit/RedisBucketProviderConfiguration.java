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

package dev.daymor.ultimanexus.jvm.configuration.spring.ratelimit;

import io.lettuce.core.RedisClient;
import io.lettuce.core.RedisURI;
import io.lettuce.core.api.StatefulRedisConnection;
import io.lettuce.core.codec.ByteArrayCodec;
import io.lettuce.core.codec.RedisCodec;
import io.lettuce.core.codec.StringCodec;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.data.redis.autoconfigure.DataRedisConnectionDetails;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit.BucketProvider;

/**
 * Configuration registering the Redis-backed provider over
 * Bucket4j's Lettuce proxy manager, activated only when the
 * Bucket4j Lettuce module is on the classpath and
 * {@code ultima-nexus.rate-limit.backend=redis}. Imported by
 * {@link RateLimitCoreAutoConfig}.
 *
 * {@snippet lang=properties :
 *
 * ultima-nexus.rate-limit.backend = redis
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnClass({
    RedisClient.class, DataRedisConnectionDetails.class
})
@ConditionalOnProperty(prefix = RateLimitProperties.PREFIX, name = "backend", havingValue = "redis")
class RedisBucketProviderConfiguration {

    /** Redis ACL username assumed when only a password is configured. */
    private static final String DEFAULT_USERNAME = "default";

    /**
     * Registers a dedicated Lettuce {@link RedisClient} for the
     * rate-limit buckets, built from the application's resolved
     * Redis connection details. Spring closes it on shutdown.
     *
     * @param  connectionDetails the application's Redis
     *                           connection details.
     * @return                   the Lettuce client.
     */
    @Bean(destroyMethod = "shutdown")
    @ConditionalOnMissingBean(name = "ultimaNexusRateLimitRedisClient")
    RedisClient ultimaNexusRateLimitRedisClient(final DataRedisConnectionDetails connectionDetails) {

        final DataRedisConnectionDetails.Standalone standalone = connectionDetails.getStandalone();
        final RedisURI.Builder uri = RedisURI.builder()
            .withHost(standalone.getHost())
            .withPort(standalone.getPort())
            .withDatabase(standalone.getDatabase());
        final String password = connectionDetails.getPassword();

        if (password != null) {

            uri.withAuthentication(resolveUsername(connectionDetails.getUsername()), password.toCharArray());
        }
        return RedisClient.create(uri.build());
    }

    /**
     * Registers the long-lived Lettuce connection backing the
     * rate-limit buckets, keyed by {@code String} and valued by
     * {@code byte[]}. Spring closes it on shutdown.
     *
     * @param  client the Lettuce client.
     * @return        the open connection.
     */
    @Bean(destroyMethod = "close")
    @ConditionalOnMissingBean(name = "ultimaNexusRateLimitRedisConnection")
    StatefulRedisConnection<String, byte[]> ultimaNexusRateLimitRedisConnection(final RedisClient client) {

        final RedisCodec<String, byte[]> codec = RedisCodec.of(StringCodec.UTF8, ByteArrayCodec.INSTANCE);
        return client.connect(codec);
    }

    /**
     * Registers the Redis-backed bucket provider over the
     * supplied long-lived Lettuce connection.
     *
     * @param  connection the open Lettuce connection (a managed
     *                    bean Spring closes on shutdown).
     * @param  properties the resolved runtime properties.
     * @return            the Redis-backed provider.
     */
    @Bean
    @ConditionalOnMissingBean
    BucketProvider ultimaNexusRedisBucketProvider(
        final StatefulRedisConnection<String, byte[]> connection, final RateLimitProperties properties) {

        return new RedisBucketProvider(connection.async(), properties.buckets().maxIdle());
    }

    private static String resolveUsername(final @Nullable String username) {

        if (username == null) {

            return DEFAULT_USERNAME;
        }
        return username;
    }
}
