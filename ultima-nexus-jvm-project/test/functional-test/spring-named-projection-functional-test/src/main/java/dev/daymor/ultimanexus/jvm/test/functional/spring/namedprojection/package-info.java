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
 * Functional test interfaces for the named-projection endpoints.
 *
 * <p>
 * Provides {@link FTNamedProjectionsTest} — default tests asserting
 * that each projection record listed in
 * {@code @Queryable(projections = {...})} contributes a by-id endpoint
 * ({@code GET {basePath}/{id}/{view}}) and a collection endpoint
 * ({@code GET {basePath}/{views}}), each serving the projection's
 * declared component keys, with a {@code 404} on a by-id miss.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.test.functional.spring.namedprojection;

import org.jspecify.annotations.NullMarked;
