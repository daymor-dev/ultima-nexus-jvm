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
 * Functional test interfaces for the on-the-fly {@code ?fields=}
 * projection surface.
 *
 * <p>
 * Provides {@link FTOnTheFlyFieldsTest} — default tests asserting that
 * an entity opting into querying (via {@code @Queryable}) exposes the
 * ad-hoc sparse-fieldset surface on both its {@code findById} and
 * {@code findAll} endpoints: {@code GET {basePath}/{id}?fields=...}
 * returns a single projected row, {@code GET {basePath}?fields=...}
 * returns a page of projected rows, each carrying only the requested
 * leaves, and an unknown field name produces a 400.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.test.functional.spring.projection;

import org.jspecify.annotations.NullMarked;
