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

package dev.daymor.ultimanexus.jvm.configuration.spring.filter;

import jakarta.persistence.EntityManagerFactory;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import dev.daymor.ultimanexus.jvm.infrastructure.spring.data.filter.AggregateExecutorRegistrar;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.data.filter.FilterRuntimePropertiesHolder;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.data.filter.FilteredWriteExecutorRegistrar;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/**
 * Unit tests for {@link FilterAutoConfig} verifying property
 * binding and conditional-on-bean / conditional-on-missing-bean
 * semantics across the holder beans.
 *
 * <p>
 * Uses Spring Boot's {@link ApplicationContextRunner} so each
 * scenario boots a tiny isolated context with only the
 * auto-configuration under test (and any user-supplied beans the
 * scenario provides).
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FilterAutoConfigTest {

    /** Property key for the criteria-list cap. */
    private static final String MAX_CRITERIA_PROPERTY = "ultima-nexus.filter.max-filter-criteria=";

    /** Property key for the {@code IN}-cardinality cap. */
    private static final String MAX_IN_PROPERTY = "ultima-nexus.filter.max-in-clause-size=";

    /** Custom criteria cap supplied via override property. */
    private static final int CUSTOM_MAX_CRITERIA = 128;

    /** Custom IN cap supplied via override property. */
    private static final int CUSTOM_MAX_IN = 250;

    /** The auto-context runner with the auto-config under test. */
    private final ApplicationContextRunner runner
        = new ApplicationContextRunner().withConfiguration(AutoConfigurations.of(FilterAutoConfig.class));

    @Test
    void shouldBindDefaultConfigurationProperties() {

        runner.run(context -> assertThat(context).hasSingleBean(FilterConfigurationProperties.class)
            .getBean(FilterConfigurationProperties.class)
            .satisfies(properties -> {

                assertThat(properties.maxFilterCriteria())
                    .isEqualTo(FilterConfigurationProperties.DEFAULT_MAX_FILTER_CRITERIA);
                assertThat(properties.maxInClauseSize())
                    .isEqualTo(FilterConfigurationProperties.DEFAULT_MAX_IN_CLAUSE_SIZE);
            }));
    }

    @Test
    void shouldBindOverriddenCapsFromProperties() {

        runner.withPropertyValues(MAX_CRITERIA_PROPERTY + CUSTOM_MAX_CRITERIA, MAX_IN_PROPERTY + CUSTOM_MAX_IN)
            .run(context -> assertThat(context).getBean(FilterConfigurationProperties.class).satisfies(properties -> {

                assertThat(properties.maxFilterCriteria()).isEqualTo(CUSTOM_MAX_CRITERIA);
                assertThat(properties.maxInClauseSize()).isEqualTo(CUSTOM_MAX_IN);
            }));
    }

    @Test
    void shouldRegisterFilterRuntimePropertiesHolderBackedByBoundProperties() {

        runner.withPropertyValues(MAX_CRITERIA_PROPERTY + CUSTOM_MAX_CRITERIA, MAX_IN_PROPERTY + CUSTOM_MAX_IN)
            .run(context -> assertThat(context).hasSingleBean(FilterRuntimePropertiesHolder.class)
                .getBean(FilterRuntimePropertiesHolder.class)
                .satisfies(holder -> {

                    assertThat(holder.maxFilterCriteria()).isEqualTo(CUSTOM_MAX_CRITERIA);
                    assertThat(holder.maxInClauseSize()).isEqualTo(CUSTOM_MAX_IN);
                }));
    }

    @Test
    void shouldNotRegisterEntityManagerFactoryDependentHoldersWhenNoEntityManagerFactoryBean() {

        runner.run(context -> assertThat(context).doesNotHaveBean(AggregateExecutorRegistrar.class)
            .doesNotHaveBean(FilteredWriteExecutorRegistrar.class));
    }

    @Test
    void shouldRegisterAggregateAndFilteredWriteHoldersWhenEntityManagerFactoryBeanPresent() {

        runner.withUserConfiguration(EntityManagerFactoryConfig.class)
            .run(context -> assertThat(context).hasSingleBean(AggregateExecutorRegistrar.class)
                .hasSingleBean(FilteredWriteExecutorRegistrar.class));
    }

    @Test
    void shouldBackOffFilterRuntimePropertiesHolderWhenUserBeanPresent() {

        runner.withUserConfiguration(UserHolderConfig.class)
            .run(context -> assertThat(context).hasSingleBean(FilterRuntimePropertiesHolder.class)
                .getBean(FilterRuntimePropertiesHolder.class)
                .isSameAs(context.getBean("userHolder")));
    }

    /** Supplies a stub {@link EntityManagerFactory} for the conditional-on-bean tests. */
    @Configuration
    static class EntityManagerFactoryConfig {

        @Bean
        EntityManagerFactory entityManagerFactory() {

            return mock(EntityManagerFactory.class);
        }
    }

    /** Supplies a user-defined {@link FilterRuntimePropertiesHolder} bean to verify the back-off path. */
    @Configuration
    static class UserHolderConfig {

        @Bean
        FilterRuntimePropertiesHolder userHolder() {

            return new FilterRuntimePropertiesHolder(CUSTOM_MAX_CRITERIA, CUSTOM_MAX_IN);
        }
    }
}
