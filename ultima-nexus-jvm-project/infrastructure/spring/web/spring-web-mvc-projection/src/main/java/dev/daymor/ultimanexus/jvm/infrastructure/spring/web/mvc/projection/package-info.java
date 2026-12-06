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
 * Spring MVC controller interfaces for projected read-only
 * endpoints.
 *
 * <p>
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.projection.MvcControllerFindByIdProjected}
 * and
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.projection.MvcControllerFindAllProjected}
 * provide the by-id and paginated projected read logic — the
 * adapter call plus a {@code 200 OK} wrap. They carry no
 * {@code @GetMapping}; the generated controller adds a
 * {@code @GetMapping}-annotated override supplying the
 * projection's path segment, and falls back to emitting the
 * methods inline when the entity declares more than one
 * projection.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.projection;

import org.jspecify.annotations.NullMarked;
