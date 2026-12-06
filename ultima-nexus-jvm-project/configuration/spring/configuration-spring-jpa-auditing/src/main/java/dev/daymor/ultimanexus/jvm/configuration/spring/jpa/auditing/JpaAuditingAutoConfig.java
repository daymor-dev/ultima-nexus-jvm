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

package dev.daymor.ultimanexus.jvm.configuration.spring.jpa.auditing;

import jakarta.persistence.EntityManagerFactory;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.data.auditing.AuditingHandler;
import org.springframework.data.domain.AuditorAware;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;

/**
 * Spring Boot auto-configuration that enables Spring Data JPA
 * auditing for the application context.
 *
 * <p>
 * Activation is conditional: the auto-configuration is applied only
 * when Spring Data JPA is on the classpath
 * ({@link EnableJpaAuditing}), the context has an
 * {@link EntityManagerFactory} <b>and</b> the context does not
 * already declare an {@link AuditingHandler} bean. This lets any
 * downstream application override or disable the behaviour without
 * having to exclude the auto-configuration explicitly — either by
 * declaring its own {@code @EnableJpaAuditing} or by registering a
 * custom {@code AuditingHandler}, both of which satisfy the
 * {@code @ConditionalOnMissingBean} guard and cause this class to
 * back off silently.
 * </p>
 *
 * <p>
 * <b>Why it needs an entity-manager factory:</b> Spring Data JPA's
 * auditing handler reads the JPA metamodel of the factories in the
 * context ({@code jpaMappingContext}). A Spring Data JDBC or jOOQ
 * application still has Spring Data JPA on its class path, brought by
 * the shared framework starters, but runs no JPA; enabling JPA auditing
 * there failed the start with "JPA metamodel must not be empty". Such
 * an application stamps its audit columns through its own store, with
 * the same {@link AuditorAware}. The class runs after Spring Boot's
 * Hibernate auto-configuration, so the factory it registers is seen.
 * </p>
 *
 * <p>
 * <b>Why this lives in the configuration layer</b> and not in the
 * annotation processor: enabling JPA auditing is a per-application
 * infrastructure concern, not a per-entity code-generation concern.
 * Having the processor emit its own {@code @EnableJpaAuditing}
 * config class per auditable entity caused duplicate bean
 * registrations when a project contained more than one auditable
 * entity. Centralising the registration here removes that
 * coupling and aligns with Spring Boot's standard auto-configuration
 * idioms.
 * </p>
 *
 * <p>
 * A companion auto-config,
 * {@code SpringSecurityAuditorAwareAutoConfig} of the store-independent {@code configuration-spring-auditing} module,
 * registers a
 * Spring-Security-backed {@link AuditorAware AuditorAware&lt;String&gt;}
 * that populates the generated {@code @CreatedBy} /
 * {@code @LastModifiedBy} fields when Spring Security is on the
 * classpath.
 * </p>
 *
 * {@snippet :
 * // Include this module (directly or transitively via a starter)
 * // on the classpath:
 * // implementation(projects.configurationSpringJpaAuditing)
 * //
 * // The framework then wires @CreatedDate / @LastModifiedDate on
 * // entities generated with:
 * // @GenerateStack(entity = @EntityConfig(auditable = true))
 * //
 * // To override, declare your own handler or @EnableJpaAuditing
 * // in an application @Configuration class — this auto-config
 * // backs off.
 * }
 *
 * @author Malcolm Rozé
 * @see    EnableJpaAuditing
 * @see    AuditingHandler
 * @since  0.9.0
 */
@AutoConfiguration(afterName = "org.springframework.boot.hibernate.autoconfigure.HibernateJpaAutoConfiguration")
@ConditionalOnClass(EnableJpaAuditing.class)
@ConditionalOnBean(EntityManagerFactory.class)
@ConditionalOnMissingBean(AuditingHandler.class)
@EnableJpaAuditing
public class JpaAuditingAutoConfig {}
