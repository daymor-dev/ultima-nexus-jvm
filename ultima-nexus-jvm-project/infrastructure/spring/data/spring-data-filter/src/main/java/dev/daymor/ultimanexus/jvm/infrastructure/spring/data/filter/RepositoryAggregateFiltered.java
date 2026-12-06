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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.data.filter;

import java.io.Serializable;
import java.util.List;
import java.util.Map;

import jakarta.persistence.PersistenceException;

import org.jspecify.annotations.Nullable;
import org.springframework.dao.InvalidDataAccessApiUsageException;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.repository.NoRepositoryBean;
import org.springframework.data.repository.Repository;

import dev.daymor.ultimanexus.jvm.application.contract.filter.AggregateRequest;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException;
import dev.daymor.ultimanexus.jvm.application.port.output.filter.OutputPortAggregateFiltered;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Spring Data repository fragment implementing the filter-aware
 * aggregate output port.
 *
 * <p>
 * Extend this interface in your Spring Data repository to expose
 * {@link #aggregate(AggregateRequest, FilterRequest)} which
 * translates the framework request into a JPA Criteria
 * {@code CriteriaQuery<Tuple>} via {@link AggregateExecutorHolder}
 * and executes it as a single
 * {@code SELECT ... GROUP BY ...} statement against the persistence
 * context. The {@link FilterRequest} is composed via the existing
 * {@link FilterSpecificationBuilder} so the same predicate
 * machinery used by the find / count chain participates in
 * aggregation.
 * </p>
 *
 * <p>
 * Implementing repositories may override {@link #customSpec()} to
 * layer a hand-rolled {@link Specification} (tenant scoping,
 * soft-delete filters) on top of the request-driven filter via
 * {@link Specification#and(Specification)}, and may override
 * {@link #inverseRegistry()} to thread their per-entity inverse
 * registry into the aggregate's predicate composition. Defaults
 * mirror the count fragment.
 * </p>
 *
 * {@snippet :
 * public interface SaleRepository extends RepositoryAggregateFiltered<UUID, SaleEntity> {
 *
 *     @Override
 *     default Class<SaleEntity> entityClass() {
 *
 *         return SaleEntity.class;
 *     }
 * }
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <E> The entity type.
 * @author     Malcolm Rozé
 * @see        OutputPortAggregateFiltered
 * @see        AggregateExecutorHolder
 * @since      0.9.0
 */
@NoRepositoryBean
public interface RepositoryAggregateFiltered<I extends Comparable<? super I> & Serializable, E extends Identifiable<I>>
    extends Repository<E, I>, OutputPortAggregateFiltered<I> {

    /** Prefix for HTTP-400 messages produced when the runtime rejects a malformed aggregate request. */
    String INVALID_AGGREGATE_PREFIX = "Invalid aggregate request: ";

    /**
     * Returns the entity class the aggregate targets — required so
     * the runtime can build a {@code CriteriaQuery<Tuple>} rooted
     * on the entity. Generated repositories override this to
     * return the {@code {Entity}Entity.class} literal.
     *
     * @return the entity class.
     */
    Class<E> entityClass();

    /**
     * Returns an optional hand-rolled {@link Specification} to
     * compose with the request-driven filter via
     * {@link Specification#and(Specification)}. The default
     * returns {@code null} — no custom spec is applied.
     *
     * @return the custom specification, or {@code null}.
     */
    default @Nullable Specification<E> customSpec() {

        return null;
    }

    /**
     * Returns the per-entity {@link InverseRelationshipRegistry}
     * the {@link FilterSpecificationBuilder} consults when
     * composing the filter predicate. The default returns
     * {@link InverseRelationshipRegistry#empty()}.
     *
     * @return the inverse-relationship registry.
     */
    default InverseRelationshipRegistry inverseRegistry() {

        return InverseRelationshipRegistry.empty();
    }

    @Override
    default
        List<Map<String, @Nullable Object>> aggregate(final AggregateRequest aggregate, final FilterRequest filter) {

        try {

            return AggregateExecutorHolder.execute(entityClass(), aggregate, filter, inverseRegistry(), customSpec());
        } catch (final IllegalArgumentException | InvalidDataAccessApiUsageException | PersistenceException ex) {

            throw new InvalidInputException(INVALID_AGGREGATE_PREFIX + ex.getMessage(), ex);
        }
    }
}
