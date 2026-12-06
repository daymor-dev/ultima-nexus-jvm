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
 * The web transport serving an entity's audit trail.
 *
 * <p>
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.history.MvcControllerHistory}
 * is the base a generated history controller implements: it exposes the
 * entity's recorded revisions at {@code GET /{id}/history} — newest
 * first, paginated — and a single past revision at
 * {@code GET /{id}/history/{revision}}, reading through the neutral
 * history port so the same controller serves any persistence backend.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.history;

import org.jspecify.annotations.NullMarked;
