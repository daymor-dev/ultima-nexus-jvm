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

package dev.daymor.ultimanexus.jvm.configuration.spring.naturalid;

import jakarta.persistence.EntityManagerFactory;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;

import dev.daymor.ultimanexus.jvm.infrastructure.spring.data.naturalid.NaturalIdExecutorHolder;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.data.naturalid.NaturalIdExecutorRegistrar;

/**
 * Spring Boot auto-configuration for the business-key (natural-id)
 * lookup runtime.
 *
 * <p>
 * Registers the {@link NaturalIdExecutorHolder} bridge that connects the
 * application's {@link EntityManagerFactory} to the generated
 * {@code RepositoryFindByBusinessKey} fragment — a Spring Data interface
 * that cannot hold a Spring context reference, so it reads the bound
 * factory through the static holder to load through Hibernate's
 * {@code bySimpleNaturalId} (and therefore the natural-id cache).
 * </p>
 *
 * <p>
 * The bean uses {@link ConditionalOnMissingBean} so an application may
 * override the holder, and {@link ConditionalOnBean ConditionalOnBean(EntityManagerFactory.class)}
 * so a non-JPA stack is unaffected.
 * </p>
 *
 * {@snippet :
 * @Configuration
 * @Import(NaturalIdAutoConfig.class)
 * public class MyNaturalIdConfig {
 *
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    NaturalIdExecutorHolder
 * @since  0.9.0
 */
@AutoConfiguration(afterName = "org.springframework.boot.hibernate.autoconfigure.HibernateJpaAutoConfiguration")
@ConditionalOnClass(NaturalIdExecutorHolder.class)
public class NaturalIdAutoConfig {

    /**
     * Registers this context's {@link EntityManagerFactory} with
     * {@link NaturalIdExecutorHolder}, the static bridge the
     * {@code RepositoryFindByBusinessKey} fragments resolve their entity
     * manager through — repositories are interfaces, so they cannot be
     * injected. Backs off when an application registers its own registrar.
     *
     * @param  entityManagerFactory the application's JPA factory.
     * @return                      the registrar.
     */
    @Bean
    @ConditionalOnBean(EntityManagerFactory.class)
    @ConditionalOnMissingBean
    public NaturalIdExecutorRegistrar naturalIdExecutorRegistrar(final EntityManagerFactory entityManagerFactory) {

        return new NaturalIdExecutorRegistrar(entityManagerFactory);
    }
}
