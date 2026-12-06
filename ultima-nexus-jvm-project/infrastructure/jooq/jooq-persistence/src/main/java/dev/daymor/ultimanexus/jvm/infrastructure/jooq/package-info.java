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
 * jOOQ persistence runtime for the generated jOOQ output adapter.
 *
 * <p>
 * Holds
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.jooq.JooqQueryExecutor}
 * and
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.jooq.JooqConditionFactory},
 * which translate the framework's neutral
 * {@link dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest}
 * and
 * {@link dev.daymor.ultimanexus.jvm.application.contract.pagination.FindAllQuery}
 * into a jOOQ {@code Condition} and offset / keyset-cursor pagination. A
 * generated {@code {Entity}OutputPort} delegates its filtered find and
 * count to this runtime, keeping the adapter thin and the framework's
 * persistence ports free of any ORM shape.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.infrastructure.jooq;

import org.jspecify.annotations.NullMarked;
