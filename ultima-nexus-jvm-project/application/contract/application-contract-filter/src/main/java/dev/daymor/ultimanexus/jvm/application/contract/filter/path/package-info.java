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
 * Defines the type-safe programmatic path DSL that complements
 * the wire-form typed-record filter surface.
 *
 * <p>
 * The DSL gives developers a vendor-neutral, IDE-autocompleted
 * way to compose multi-hop filter predicates from generated
 * {@code {Entity}Paths} constants. Predicates produced here
 * compile to the same persistence primitives as the wire-form
 * surface (chained {@code path.get(...)} for scalar paths,
 * {@code EXISTS} subqueries for collection-boundary crossings).
 * </p>
 *
 * <p>
 * Primary types:
 * </p>
 * <ul>
 * <li>{@link dev.daymor.ultimanexus.jvm.application.contract.filter.path.ScalarPath}
 * — terminal path; carries operator methods.</li>
 * <li>{@link dev.daymor.ultimanexus.jvm.application.contract.filter.path.RelationPath}
 * — non-terminal path; carries {@code through(...)} chaining and
 * collection-level operators.</li>
 * <li>{@link dev.daymor.ultimanexus.jvm.application.contract.filter.path.EmbeddablePath}
 * — non-terminal path for {@code @Embeddable} value objects.</li>
 * <li>{@link dev.daymor.ultimanexus.jvm.application.contract.filter.path.FilterPredicate}
 * — sealed predicate-tree value produced by the DSL.</li>
 * <li>{@link dev.daymor.ultimanexus.jvm.application.contract.filter.path.FilterPredicates}
 * — boolean combinators ({@code and} / {@code or} / {@code not}).</li>
 * </ul>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.application.contract.filter.path;

import org.jspecify.annotations.NullMarked;
