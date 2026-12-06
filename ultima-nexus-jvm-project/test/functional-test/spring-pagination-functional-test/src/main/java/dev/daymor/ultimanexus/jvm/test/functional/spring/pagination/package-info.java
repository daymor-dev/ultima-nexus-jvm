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
 * Functional test interfaces for paginated {@code findAll}
 * endpoints.
 *
 * <p>
 * Provides {@link FTFindAllTest} for end-to-end testing of the
 * {@code GET /{base}?page=&size=&sort=} endpoint emitted by
 * {@code @GenerateStack} / {@code @GenerateApplication}, plus
 * {@link FTCursorPaginationTest} for cursor-walk round-trip
 * integrity and {@link FTFilterableFindAllTest} for the
 * auto-derived filter-operator matrix carried on every
 * {@code @Queryable(filterable = true)} entity.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.test.functional.spring.pagination;

import org.jspecify.annotations.NullMarked;
