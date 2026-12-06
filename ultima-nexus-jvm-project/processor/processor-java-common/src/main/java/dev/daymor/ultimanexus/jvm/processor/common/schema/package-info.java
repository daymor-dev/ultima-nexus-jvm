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
 * Backend-neutral schema constraints resolved from an entity's source.
 *
 * <p>
 * Uniqueness, indexes and check constraints are properties of the table, not of
 * one persistence vendor's mapping, so they are resolved here and consumed by
 * every backend — the migration renderer included. Placing them in a vendor
 * module is what previously let {@code @Unique} reach a JPA annotation while
 * never reaching the generated DDL.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.processor.common.schema;

import org.jspecify.annotations.NullMarked;
