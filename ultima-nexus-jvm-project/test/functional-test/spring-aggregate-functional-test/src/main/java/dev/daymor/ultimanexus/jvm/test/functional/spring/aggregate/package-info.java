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
 * Functional test interfaces for the aggregate query endpoint.
 *
 * <p>
 * Provides {@link FTAggregateTest} — default tests asserting that
 * the {@code GET /aggregate} endpoint emitted by
 * {@code @Queryable(aggregate = true)} returns the scalar
 * {@code count()} total as a single row, one bucket per distinct
 * group value under {@code ?groupBy=<field>}, and that the typed
 * filter parameters compose with the aggregate so a filtered call
 * reduces the bucket totals to the matching subset.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.test.functional.spring.aggregate;

import org.jspecify.annotations.NullMarked;
