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
 * Relational query-translation runtime shared by the blocking Spring Data
 * JDBC and reactive Spring Data R2DBC persistence backends.
 *
 * <p>
 * Holds
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.relational.RelationalCriteriaFactory},
 * which translates the framework-agnostic {@code FilterRequest} into a
 * Spring Data {@code Criteria}, and
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.relational.RelationalKeysetCriteriaFactory},
 * which translates a cursor keyset into the lexicographic seek predicate.
 * Both speak only {@code spring-data-relational} types, which Spring Data
 * JDBC and Spring Data R2DBC share, so the translation lives here once
 * instead of being duplicated per backend.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.infrastructure.relational;

import org.jspecify.annotations.NullMarked;
