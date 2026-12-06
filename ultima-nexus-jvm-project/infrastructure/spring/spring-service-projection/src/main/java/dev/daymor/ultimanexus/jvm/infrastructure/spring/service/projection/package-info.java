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
 * Transactional service interfaces for projected read-side use
 * cases.
 *
 * <p>
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.service.projection.ServiceFindByIdProjected}
 * and
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.service.projection.ServiceFindAllProjected}
 * extend the projected input ports with a read-only
 * {@code @Transactional} boundary; concrete {@code @Service}
 * beans supply the projected output port.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.infrastructure.spring.service.projection;

import org.jspecify.annotations.NullMarked;
