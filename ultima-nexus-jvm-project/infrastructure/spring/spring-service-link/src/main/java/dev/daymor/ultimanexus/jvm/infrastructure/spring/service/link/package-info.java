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
 * Spring-managed service interface for the link / unlink
 * vocabulary on a join entity.
 *
 * <p>
 * The single service type
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.service.link.ServiceLink}
 * extends
 * {@link dev.daymor.ultimanexus.jvm.application.port.input.link.InputPortLink}
 * with class-level
 * {@link org.springframework.transaction.annotation.Transactional}{@code (readOnly = true)}
 * boundaries and writable {@code @Transactional} on the
 * mutating {@code link} / {@code unlink} methods so they run
 * within a read-write transaction.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.infrastructure.spring.service.link;

import org.jspecify.annotations.NullMarked;
