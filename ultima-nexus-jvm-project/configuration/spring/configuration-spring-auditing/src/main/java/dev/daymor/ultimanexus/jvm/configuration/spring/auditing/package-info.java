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
 * Provides the store-independent auditor auto-configuration: the author the audit columns of an auditable entity
 * record.
 *
 * <p>
 * Every store that stamps {@code createdBy} / {@code lastModifiedBy} reads the same hook, so the default lives here,
 * free of any store:
 * </p>
 * <ul>
 * <li>{@link dev.daymor.ultimanexus.jvm.configuration.spring.auditing.SpringSecurityAuditorAwareAutoConfig}
 * -- an {@link org.springframework.data.domain.AuditorAware} over the thread-bound security context, read by JPA,
 * Spring Data JDBC and jOOQ.</li>
 * <li>{@link dev.daymor.ultimanexus.jvm.configuration.spring.auditing.SpringSecurityReactiveAuditorAwareAutoConfig}
 * -- a {@link org.springframework.data.domain.ReactiveAuditorAware} over the Reactor context, read by Spring Data
 * R2DBC.</li>
 * </ul>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.configuration.spring.auditing;

import org.jspecify.annotations.NullMarked;
