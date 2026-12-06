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

package dev.daymor.ultimanexus.jvm.configuration.spring.pagination;

import jakarta.persistence.EntityManagerFactory;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;

import dev.daymor.ultimanexus.jvm.infrastructure.spring.data.pagination.FetchPlanResolverHolder;

/**
 * The JPA part of the pagination wiring: the bridge handing the application's {@link EntityManagerFactory} to the
 * static fetch-plan accessor the Spring Data repository fragments read.
 *
 * <p>
 * It is a configuration of its own, selected by class names, so an application with no JPA jar (Spring Data JDBC,
 * jOOQ, R2DBC) loads no JPA type from this module.
 * </p>
 *
 * {@snippet :
 *
 * FetchPlanResolverHolder holder = new JpaPaginationAutoConfig().fetchPlanResolverHolder(entityManagerFactory);
 * }
 *
 * @author Malcolm Rozé
 * @see    PaginationAutoConfig
 * @since  0.9.0
 */
@AutoConfiguration(afterName = "org.springframework.boot.hibernate.autoconfigure.HibernateJpaAutoConfiguration")
@ConditionalOnClass(name = {
    "jakarta.persistence.EntityManagerFactory",
    "dev.daymor.ultimanexus.jvm.infrastructure.spring.data.pagination.FetchPlanResolverHolder"
})
public class JpaPaginationAutoConfig {

    /**
     * Registers this context's {@link EntityManagerFactory} with {@link FetchPlanResolverHolder}. Backs off when an
     * application registers its own holder bean.
     *
     * @param  entityManagerFactory the application's JPA factory.
     * @return                      the holder.
     */
    @Bean
    @ConditionalOnBean(EntityManagerFactory.class)
    @ConditionalOnMissingBean(FetchPlanResolverHolder.class)
    public FetchPlanResolverHolder fetchPlanResolverHolder(final EntityManagerFactory entityManagerFactory) {

        return new FetchPlanResolverHolder(entityManagerFactory);
    }
}
