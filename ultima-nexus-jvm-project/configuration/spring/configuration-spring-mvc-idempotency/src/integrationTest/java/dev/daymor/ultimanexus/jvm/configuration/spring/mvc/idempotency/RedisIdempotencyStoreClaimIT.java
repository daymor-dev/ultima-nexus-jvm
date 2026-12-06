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

import java.time.Duration;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.springframework.data.redis.connection.RedisStandaloneConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.serializer.JacksonJsonRedisSerializer;
import org.springframework.data.redis.serializer.StringRedisSerializer;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.utility.DockerImageName;

import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.idempotency.CachedIdempotentResponse;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.idempotency.IdempotencyStore;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.idempotency.RedisIdempotencyStore;

/** Runs the claim contract against the Redis store, on a real Redis in a container. */
class RedisIdempotencyStoreClaimIT extends AbstractIdempotencyStoreClaimTest {

    /** The port Redis listens on in its container. */
    private static final int REDIS_PORT = 6379;

    /** The Redis the store runs against. */
    private static final GenericContainer<?> REDIS
        = new GenericContainer<>(DockerImageName.parse("redis:7-alpine")).withExposedPorts(REDIS_PORT);

    /** The connection factory shared by the stores of the tests. */
    private static LettuceConnectionFactory connectionFactory;

    @BeforeAll
    static void startRedis() {

        REDIS.start();
        connectionFactory = new LettuceConnectionFactory(
            new RedisStandaloneConfiguration(REDIS.getHost(), REDIS.getMappedPort(REDIS_PORT)));
        connectionFactory.afterPropertiesSet();
    }

    @AfterAll
    static void stopRedis() {

        connectionFactory.destroy();
        REDIS.stop();
    }

    @Override
    IdempotencyStore newStore(final Duration claimTimeout) {

        final RedisTemplate<String, CachedIdempotentResponse> template = new RedisTemplate<>();
        template.setConnectionFactory(connectionFactory);
        template.setKeySerializer(new StringRedisSerializer());
        template.setValueSerializer(new JacksonJsonRedisSerializer<>(CachedIdempotentResponse.class));
        template.afterPropertiesSet();
        return new RedisIdempotencyStore(template, RESPONSE_TTL, claimTimeout);
    }
}
