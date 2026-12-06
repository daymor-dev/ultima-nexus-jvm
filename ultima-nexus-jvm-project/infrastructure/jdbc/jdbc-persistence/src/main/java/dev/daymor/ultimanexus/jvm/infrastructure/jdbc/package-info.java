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
 * Spring Data JDBC persistence runtime for generated blocking output
 * adapters.
 *
 * <p>
 * Holds
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.jdbc.JdbcQueryExecutor},
 * which translates the framework-agnostic {@code FilterRequest} and
 * {@code FindAllQuery} into a Spring Data {@code Query} with offset or
 * keyset pagination over {@code JdbcAggregateTemplate}, so a generated JDBC
 * output adapter stays thin and the application's output ports stay free of
 * any ORM shape. The filter, keyset, and sort translations themselves live
 * in the shared relational runtime, which the reactive R2DBC backend reads
 * too.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.infrastructure.jdbc;

import org.jspecify.annotations.NullMarked;
