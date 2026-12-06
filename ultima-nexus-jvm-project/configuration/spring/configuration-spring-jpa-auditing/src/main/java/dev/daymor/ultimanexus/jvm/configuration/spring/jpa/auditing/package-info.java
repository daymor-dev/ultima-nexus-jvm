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

/**
 * Provides Spring Boot auto-configuration for Spring Data JPA
 * auditing.
 *
 * <p>
 * {@link dev.daymor.ultimanexus.jvm.configuration.spring.jpa.auditing.JpaAuditingAutoConfig} registers
 * {@link org.springframework.data.jpa.repository.config.EnableJpaAuditing} when Spring Data JPA is on the classpath,
 * the context has a JPA {@code EntityManagerFactory} (a Spring Data JDBC or jOOQ application has none) and no
 * {@link org.springframework.data.auditing.AuditingHandler} is already declared. The author the audit columns
 * record is not decided here: the store-independent {@code configuration-spring-auditing} module, which this module
 * brings along, registers the Spring Security {@link org.springframework.data.domain.AuditorAware} every store reads.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.configuration.spring.jpa.auditing;

import org.jspecify.annotations.NullMarked;
