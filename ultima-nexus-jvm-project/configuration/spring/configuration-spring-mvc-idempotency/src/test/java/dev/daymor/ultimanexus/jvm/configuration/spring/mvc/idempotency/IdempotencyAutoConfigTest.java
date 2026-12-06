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
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.HandlerMapping;

import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk.InFlightKeys;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.idempotency.CachedIdempotentResponse;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.idempotency.IdempotencyKeyFilter;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.idempotency.IdempotencyStore;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Slice tests for {@link IdempotencyAutoConfig} verifying default
 * bean registration, the {@code @ConditionalOnMissingBean} back-off
 * when the application supplies its own
 * {@link IdempotencyStore}, and the
 * {@code ultima-nexus.idempotency.enabled=false} kill-switch.
 * Regression here would silently override a clustered Redis
 * replacement store with the in-memory Caffeine default, leading to
 * inconsistent idempotency state across replicas.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class IdempotencyAutoConfigTest {

    /** Seconds the in-flight timeout is set to in the binding test. */
    private static final long IN_FLIGHT_SECONDS = 5L;

    /** Expected TTL minutes used in the property-binding test. */
    private static final long EXPECTED_TTL_MINUTES = 30L;

    /** Stub-only context runner that satisfies the {@code List<HandlerMapping>} dependency. */
    private final ApplicationContextRunner runner
        = new ApplicationContextRunner().withUserConfiguration(HandlerMappingsConfig.class)
            .withConfiguration(AutoConfigurations.of(IdempotencyAutoConfig.class));

    @Test
    void shouldRegisterDefaultStoreAndFilterWhenEnabledImplicitly() {

        runner.run(context -> assertThat(context).hasSingleBean(IdempotencyStore.class)
            .hasSingleBean(IdempotencyKeyFilter.class));
    }

    @Test
    void shouldRegisterDefaultStoreAndFilterWhenEnabledExplicitly() {

        runner.withPropertyValues("ultima-nexus.idempotency.enabled=true")
            .run(context -> assertThat(context).hasSingleBean(IdempotencyStore.class)
                .hasSingleBean(IdempotencyKeyFilter.class));
    }

    @Test
    void shouldBindTheInFlightTimeout() {

        runner.withPropertyValues("ultima-nexus.idempotency.in-flight-timeout=PT5S")
            .run(context -> assertThat(context.getBean(IdempotencyProperties.class).inFlightTimeout())
                .isEqualTo(Duration.ofSeconds(IN_FLIGHT_SECONDS)));
    }

    @Test
    void shouldBackOffWhenEnabledPropertyFalse() {

        runner.withPropertyValues("ultima-nexus.idempotency.enabled=false")
            .run(context -> assertThat(context).doesNotHaveBean(IdempotencyAutoConfig.class)
                .doesNotHaveBean(IdempotencyStore.class)
                .doesNotHaveBean(IdempotencyKeyFilter.class));
    }

    @Test
    void shouldRespectUserSuppliedIdempotencyStoreBean() {

        runner.withUserConfiguration(UserSuppliedStoreConfig.class).run(context -> {

            assertThat(context).hasSingleBean(IdempotencyStore.class);
            assertThat(context.getBean(IdempotencyStore.class)).isInstanceOf(NoopIdempotencyStore.class);
        });
    }

    @Test
    void shouldBindCustomTtlAndMaxSizeProperties() {

        runner.withPropertyValues("ultima-nexus.idempotency.ttl=PT30M", "ultima-nexus.idempotency.max-size=5000")
            .run(context -> {

                final IdempotencyProperties properties = context.getBean(IdempotencyProperties.class);
                assertThat(properties.ttl()).isEqualTo(Duration.ofMinutes(EXPECTED_TTL_MINUTES));
                final long expectedMaxSize = 5000L;
                assertThat(properties.maxSize()).isEqualTo(expectedMaxSize);
            });
    }

    /** Supplies a stub {@code List<HandlerMapping>} so the filter bean can be constructed. */
    @Configuration
    static class HandlerMappingsConfig {

        @Bean
        List<HandlerMapping> stubHandlerMappings() {

            return List.of();
        }
    }

    /** Supplies a user-defined {@link IdempotencyStore} exercising {@code @ConditionalOnMissingBean}. */
    @Configuration
    static class UserSuppliedStoreConfig {

        @Bean
        IdempotencyStore userIdempotencyStore() {

            return new NoopIdempotencyStore();
        }
    }

    /** No-op store used as a fixture distinguishable from the framework default. */
    static final class NoopIdempotencyStore implements IdempotencyStore {

        @Override
        public Optional<CachedIdempotentResponse> lookup(final String idempotencyKey) {

            return Optional.empty();
        }

        @Override
        public void store(final String idempotencyKey, final CachedIdempotentResponse response) {

            // no-op
        }

        @Override
        public InFlightKeys.Outcome claim(final String idempotencyKey) {

            return InFlightKeys.Outcome.ACQUIRED;
        }

        @Override
        public void release(final String idempotencyKey) {

            // no-op
        }
    }
}
