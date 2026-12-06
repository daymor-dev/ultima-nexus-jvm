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

package dev.daymor.ultimanexus.jvm.configuration.spring.webflux.bulk;

import java.time.Duration;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.test.context.runner.ReactiveWebApplicationContextRunner;

import dev.daymor.ultimanexus.jvm.configuration.spring.bulk.core.BulkCoreAutoConfig;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk.BulkPreferHeaderParser;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk.BulkProperties;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk.BulkResponseEncoder;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk.BulkSafetyValidator;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.bulk.IdempotencyWebFilter;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.bulk.InMemoryReactiveIdempotencyStore;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.bulk.ReactiveBulkItemValidationAdvice;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.bulk.ReactiveIdempotencyStore;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests {@link ReactiveBulkAutoConfig}: the reactive web application gets the bulk collaborators the generated
 * controller injects and the item-validation advice; a non-web application gets neither the advice nor a
 * failure.
 */
class ReactiveBulkAutoConfigTest {

    /** The item cap the property test binds. */
    private static final int ITEM_CAP = 7;

    /** The auto-configurations under test. */
    private static final AutoConfigurations CONFIGURATIONS
        = AutoConfigurations.of(BulkCoreAutoConfig.class, ReactiveBulkAutoConfig.class);

    @Test
    @DisplayName("Should register the bulk collaborators and the item-validation advice in a reactive application")
    void shouldRegisterCollaboratorsAndAdviceInReactiveApplication() {

        new ReactiveWebApplicationContextRunner().withConfiguration(CONFIGURATIONS).run(context -> {

            assertThat(context).hasSingleBean(BulkProperties.class)
                .hasSingleBean(BulkPreferHeaderParser.class)
                .hasSingleBean(BulkSafetyValidator.class)
                .hasSingleBean(BulkResponseEncoder.class)
                .hasSingleBean(ReactiveBulkItemValidationAdvice.class);
        });
    }

    @Test
    @DisplayName("Should bind the item cap from the application properties")
    void shouldBindTheItemCapFromTheApplicationProperties() {

        new ReactiveWebApplicationContextRunner().withConfiguration(CONFIGURATIONS)
            .withPropertyValues("ultima-nexus.bulk.safety.max-items-per-request=" + ITEM_CAP)
            .run(context -> assertThat(context.getBean(BulkProperties.class).toBulkLimits().maxItems())
                .isEqualTo(ITEM_CAP));
    }

    @Test
    @DisplayName("Should leave the advice out of an application that is not a reactive web application")
    void shouldLeaveTheAdviceOutOfNonReactiveApplication() {

        new ApplicationContextRunner().withConfiguration(CONFIGURATIONS)
            .run(context -> assertThat(context).hasSingleBean(BulkProperties.class)
                .doesNotHaveBean(ReactiveBulkItemValidationAdvice.class));
    }

    @Test
    @DisplayName("Should register the idempotency store and filter, and let an application supply its own store")
    void shouldRegisterIdempotencyStoreAndFilterAndYieldToOwnStore() {

        new ReactiveWebApplicationContextRunner().withConfiguration(CONFIGURATIONS).run(context -> {

            assertThat(context).hasSingleBean(ReactiveIdempotencyStore.class).hasSingleBean(IdempotencyWebFilter.class);
            assertThat(context.getBean(ReactiveIdempotencyStore.class))
                .isInstanceOf(InMemoryReactiveIdempotencyStore.class);
        });

        final ReactiveIdempotencyStore own
            = new InMemoryReactiveIdempotencyStore(Duration.ofSeconds(1), 1, Duration.ofSeconds(1));

        new ReactiveWebApplicationContextRunner().withConfiguration(CONFIGURATIONS)
            .withBean(ReactiveIdempotencyStore.class, () -> own)
            .run(context -> assertThat(context.getBean(ReactiveIdempotencyStore.class)).isSameAs(own));
    }

    @Test
    @DisplayName("Should register neither the store nor the filter when idempotency is switched off")
    void shouldRegisterNoIdempotencyWhenDisabled() {

        new ReactiveWebApplicationContextRunner().withConfiguration(CONFIGURATIONS)
            .withPropertyValues("ultima-nexus.idempotency.enabled=false")
            .run(context -> assertThat(context).doesNotHaveBean(ReactiveIdempotencyStore.class)
                .doesNotHaveBean(IdempotencyWebFilter.class));
    }
}
