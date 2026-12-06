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
 * Spring Security infrastructure adapters implementing the
 * vendor-neutral application-layer security SPIs.
 *
 * <p>
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.security.SpringSecurityContextAccessor}
 * bridges {@code SecurityContextHolder} to
 * {@link dev.daymor.ultimanexus.jvm.application.contract.security.SecurityContextAccessor};
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.security.SpringSecurityFieldAuthorizer}
 * implements
 * {@link dev.daymor.ultimanexus.jvm.application.contract.security.FieldAuthorizer}
 * by consulting the accessor. Masking itself lives in the
 * vendor-neutral
 * {@link dev.daymor.ultimanexus.jvm.annotation.MaskApplier}
 * helper, consumed here (and by the Jackson / DSL-JSON serializer
 * customizers) through a {@code BiFunction} reference.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.infrastructure.spring.security;

import org.jspecify.annotations.NullMarked;
