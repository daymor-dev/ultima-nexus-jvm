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
 * Spring Data repository fragments implementing the filter-aware
 * output port contracts — both the read-side queries and the
 * predicate-driven bulk writes.
 *
 * <p>
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.data.filter.RepositoryFindAllFiltered}
 * (plus {@code RepositoryCountFiltered} / {@code RepositoryAggregateFiltered})
 * extends Spring Data {@code Repository} +
 * {@code JpaSpecificationExecutor} and implements
 * {@link dev.daymor.ultimanexus.jvm.application.port.output.filter.OutputPortFindAllFiltered}
 * by translating the framework
 * {@link dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest}
 * to a JPA {@code Specification<E>} via
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.data.filter.FilterSpecificationBuilder}
 * — optionally composed with a hand-rolled custom specification
 * via the {@code customSpec()} hook — and routing offset and
 * cursor pagination through
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.data.pagination.SpringDataPaginationBridge}.
 * </p>
 *
 * <p>
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.data.filter.RepositoryUpdateFiltered}
 * / {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.data.filter.RepositoryPatchFiltered}
 * / {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.data.filter.RepositoryDeleteFiltered}
 * implement the predicate-driven write-side output ports against
 * the transaction-bound {@link jakarta.persistence.EntityManager}
 * resolved by
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.data.filter.FilteredWriteExecutorHolder}.
 * The {@code WHERE} predicate is built by
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.data.filter.FilteredWritePredicateBuilder}
 * (scalar-path criteria only); {@code RepositoryDeleteFiltered}
 * issues a single {@code CriteriaDelete} unless the entity
 * cascades, in which case it loads-and-removes; {@code RepositoryUpdateFiltered}
 * loads the rows and applies the replacement template's scalar
 * state via the generated {@code applyTemplate(...)} override;
 * {@code RepositoryPatchFiltered} issues a single {@code CriteriaUpdate}
 * when the entity's {@code PatchApplier} flattens the document into
 * {@link dev.daymor.ultimanexus.jvm.application.contract.patch.ScalarAssignment}s,
 * else loads-and-applies row by row.
 * </p>
 *
 * <p>
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.data.filter.JpaConditionalWriter}
 * is the compare-and-set write a generated persistence adapter offers:
 * it locks the addressed row only while it matches the caller's
 * {@link dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest}
 * and writes it through the persistence context, so of two concurrent
 * callers exactly one wins.
 * </p>
 *
 * <p>
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.data.filter.CriterionPredicateFactory}
 * is the canonical
 * {@link dev.daymor.ultimanexus.jvm.application.contract.filter.FilterCriterion}-to-{@code Predicate}
 * renderer, public so generated {@code {Entity}Specifications}
 * utilities and any hand-rolled spec composition share one source
 * of truth for escape rules and null handling.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.infrastructure.spring.data.filter;

import org.jspecify.annotations.NullMarked;
