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
 * Functional test interfaces for the {@code GET /count} surface.
 *
 * <p>
 * Provides {@link FTCountQueryStatisticsTest} — default tests asserting
 * that an entity exposing {@code @Queryable(count = true)} answers
 * {@code GET {basePath}/count} with the seeded row count and executes
 * exactly one prepared statement (a single {@code SELECT COUNT}, no
 * N+1).
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.test.functional.spring.count;

import org.jspecify.annotations.NullMarked;
