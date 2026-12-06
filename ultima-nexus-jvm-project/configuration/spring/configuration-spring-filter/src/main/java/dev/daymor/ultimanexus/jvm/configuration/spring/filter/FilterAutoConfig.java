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

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;

import dev.daymor.ultimanexus.jvm.infrastructure.spring.data.filter.AggregateExecutorRegistrar;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.data.filter.FilterRuntimePropertiesHolder;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.data.filter.FilterSpecificationBuilder;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.data.filter.FilteredWriteExecutorRegistrar;

/**
 * Spring Boot auto-configuration for the Specification-based
 * filter runtime.
 *
 * <p>
 * Binds {@link FilterConfigurationProperties} from
 * {@code ultima-nexus.filter.*} application properties so the
 * filter caps and the LIKE-escape toggle become tunable per
 * environment without recompiling. Registers the bridge holders
 * that connect the application's
 * {@link EntityManagerFactory} to the framework's static-accessor
 * filter runtime ({@code AggregateExecutorHolder} for tuple-based
 * aggregate queries, {@code FilteredWriteExecutorHolder} for
 * predicate-driven bulk writes — both consumed by Spring Data
 * fragment interfaces that cannot hold a Spring context reference).
 * </p>
 *
 * <p>
 * Each bean uses {@link ConditionalOnMissingBean} so applications
 * may override individual elements without disabling the
 * auto-configuration as a whole. The persistence-bridge holders
 * are additionally gated on
 * {@link ConditionalOnBean ConditionalOnBean(EntityManagerFactory.class)}
 * so non-JPA stacks wire the rest of the filter runtime cleanly.
 * </p>
 *
 * {@snippet :
 * @Configuration
 * @Import(FilterAutoConfig.class)
 * public class MyFilterConfig {
 *
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FilterConfigurationProperties
 * @see    FilterSpecificationBuilder
 * @since  0.9.0
 */
@AutoConfiguration(afterName = "org.springframework.boot.hibernate.autoconfigure.HibernateJpaAutoConfiguration")
@EnableConfigurationProperties(FilterConfigurationProperties.class)
@ConditionalOnClass(FilterSpecificationBuilder.class)
public class FilterAutoConfig {

    /**
     * Registers this context's {@link EntityManagerFactory} with
     * {@code AggregateExecutorHolder}, the static bridge the
     * {@code RepositoryAggregateFiltered} fragments open their entity
     * manager on — repositories are interfaces, so they cannot be
     * injected. Backs off when an application registers its own
     * registrar bean.
     *
     * @param  entityManagerFactory the application's JPA factory.
     * @return                      the registrar.
     */
    @Bean
    @ConditionalOnBean(EntityManagerFactory.class)
    @ConditionalOnMissingBean
    public AggregateExecutorRegistrar aggregateExecutorRegistrar(final EntityManagerFactory entityManagerFactory) {

        return new AggregateExecutorRegistrar(entityManagerFactory);
    }

    /**
     * Registers this context's {@link EntityManagerFactory} with
     * {@code FilteredWriteExecutorHolder}, the static bridge the
     * {@code RepositoryUpdateFiltered}, {@code RepositoryPatchFiltered},
     * and {@code RepositoryDeleteFiltered} fragments resolve their
     * entity manager through — repositories are interfaces, so they
     * cannot be injected. Gated on the presence of an
     * {@link EntityManagerFactory} bean (a real Spring bean — unlike
     * the shared {@code EntityManager} proxy, whose by-type
     * {@code @ConditionalOnBean} match is unreliable) so applications
     * without JPA do not fail at startup.
     *
     * @param  entityManagerFactory the application's JPA factory.
     * @return                      the registrar.
     */
    @Bean
    @ConditionalOnBean(EntityManagerFactory.class)
    @ConditionalOnMissingBean
    public
        FilteredWriteExecutorRegistrar filteredWriteExecutorRegistrar(final EntityManagerFactory entityManagerFactory) {

        return new FilteredWriteExecutorRegistrar(entityManagerFactory);
    }

    /**
     * Default {@link FilterRuntimePropertiesHolder} carrying the
     * caps bound from {@code ultima-nexus.filter.*} properties
     * across to the static-accessor consumers
     * ({@link FilterSpecificationBuilder},
     * {@code CriterionPredicateFactory}). Backs off when an
     * application registers its own holder bean — for example to
     * publish caps that vary per tenant.
     *
     * @param  properties The bound configuration properties.
     * @return            The default holder.
     */
    @Bean
    @ConditionalOnMissingBean
    public FilterRuntimePropertiesHolder filterRuntimePropertiesHolder(final FilterConfigurationProperties properties) {

        return new FilterRuntimePropertiesHolder(properties.maxFilterCriteria(), properties.maxInClauseSize());
    }
}
