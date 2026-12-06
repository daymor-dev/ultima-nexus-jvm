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

package dev.daymor.ultimanexus.jvm.configuration.spring.hateoas;

import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;

import dev.daymor.ultimanexus.jvm.adapter.input.web.hateoas.LinkBag;
import dev.daymor.ultimanexus.jvm.adapter.input.web.hateoas.LinkContribution;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.hateoas.HateoasLinkContextResolver;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.hateoas.LinkContributionRegistry;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Slice tests for {@link HateoasAutoConfig} verifying that the
 * {@link LinkContributionRegistry} is built correctly across the
 * zero / one / many-bean scenarios served by the
 * {@code ObjectProvider} parameter, and that user-supplied
 * replacements for either bean are respected via
 * {@code @ConditionalOnMissingBean}. Regression here would either
 * skip user contributions at startup or hide the registry behind a
 * stale wiring.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class HateoasAutoConfigTest {

    /** {@code @Order} value for the first contribution. */
    private static final int ORDER_FIRST = 1;

    /** {@code @Order} value for the second contribution. */
    private static final int ORDER_SECOND = 2;

    /** {@code @Order} value for the third contribution. */
    private static final int ORDER_THIRD = 3;

    /** Application-context runner with the HATEOAS auto-config under test. */
    private final ApplicationContextRunner runner
        = new ApplicationContextRunner().withConfiguration(AutoConfigurations.of(HateoasAutoConfig.class));

    @Test
    void shouldRegisterEmptyRegistryWhenNoLinkContributionBeans() {

        runner.run(context -> {

            assertThat(context).hasSingleBean(LinkContributionRegistry.class)
                .hasSingleBean(HateoasLinkContextResolver.class);
            assertThat(context.getBean(LinkContributionRegistry.class).isEmpty()).isTrue();
        });
    }

    @Test
    void shouldRegisterSingleContributionWhenOneBeanPresent() {

        runner.withUserConfiguration(SingleContributionConfig.class).run(context -> {

            assertThat(context).hasSingleBean(LinkContributionRegistry.class);
            final LinkContributionRegistry registry = context.getBean(LinkContributionRegistry.class);
            assertThat(registry.isEmpty()).isFalse();
            assertThat(registry.size()).isEqualTo(1);
        });
    }

    @Test
    void shouldAggregateAllContributionsWhenMultipleBeansPresent() {

        runner.withUserConfiguration(MultipleContributionsConfig.class).run(context -> {

            assertThat(context).hasSingleBean(LinkContributionRegistry.class);
            final LinkContributionRegistry registry = context.getBean(LinkContributionRegistry.class);
            final int expectedContributions = 3;
            assertThat(registry.size()).isEqualTo(expectedContributions);
        });
    }

    @Test
    void shouldRespectUserSuppliedRegistryBean() {

        runner.withUserConfiguration(UserSuppliedRegistryConfig.class)
            .run(context -> assertThat(context).hasSingleBean(LinkContributionRegistry.class)
                .hasBean("userLinkContributionRegistry"));
    }

    @Test
    void shouldRespectUserSuppliedResolverBean() {

        runner.withUserConfiguration(UserSuppliedResolverConfig.class)
            .run(context -> assertThat(context).hasSingleBean(HateoasLinkContextResolver.class)
                .hasBean("userHateoasLinkContextResolver"));
    }

    /** Stub domain model required by {@link LinkContribution}'s type parameters. */
    static final class SampleEntity implements Identifiable<UUID> {

        private static final long serialVersionUID = 1L;

        @Override
        @Nullable
        public UUID getId() {

            return null;
        }

        @Override
        public int compareTo(final Identifiable<UUID> other) {

            return Objects.compare(getId(), other.getId(), Comparator.nullsFirst(Comparator.naturalOrder()));
        }

        @Override
        public boolean equals(final Object other) {

            return this == other;
        }

        @Override
        public int hashCode() {

            return System.identityHashCode(this);
        }
    }

    /** Concrete contribution exposing reified generic types the registry can resolve. */
    static class SampleContribution implements LinkContribution<UUID, SampleEntity> {

        @Override
        public LinkBag contribute(final SampleEntity entity, final String urlPrefix) {

            return LinkBag.empty();
        }
    }

    /** Second concrete contribution to differentiate from the first by class identity. */
    static class SecondContribution implements LinkContribution<UUID, SampleEntity> {

        @Override
        public LinkBag contribute(final SampleEntity entity, final String urlPrefix) {

            return LinkBag.empty();
        }
    }

    /** Third concrete contribution to differentiate from the others by class identity. */
    static class ThirdContribution implements LinkContribution<UUID, SampleEntity> {

        @Override
        public LinkBag contribute(final SampleEntity entity, final String urlPrefix) {

            return LinkBag.empty();
        }
    }

    /** Single-bean configuration exercising the one-bean code path. */
    @Configuration
    static class SingleContributionConfig {

        @Bean
        SampleContribution singleContribution() {

            return new SampleContribution();
        }
    }

    /** Multi-bean configuration exercising the many-bean code path. */
    @Configuration
    static class MultipleContributionsConfig {

        @Bean
        @Order(ORDER_FIRST)
        SampleContribution firstContribution() {

            return new SampleContribution();
        }

        @Bean
        @Order(ORDER_SECOND)
        SecondContribution secondContribution() {

            return new SecondContribution();
        }

        @Bean
        @Order(ORDER_THIRD)
        ThirdContribution thirdContribution() {

            return new ThirdContribution();
        }
    }

    /** Supplies a user-defined {@link LinkContributionRegistry} bean. */
    @Configuration
    static class UserSuppliedRegistryConfig {

        @Bean
        LinkContributionRegistry userLinkContributionRegistry() {

            return new LinkContributionRegistry(List.of());
        }
    }

    /** Supplies a user-defined {@link HateoasLinkContextResolver} bean. */
    @Configuration
    static class UserSuppliedResolverConfig {

        @Bean
        HateoasLinkContextResolver userHateoasLinkContextResolver() {

            return new HateoasLinkContextResolver("");
        }
    }
}
