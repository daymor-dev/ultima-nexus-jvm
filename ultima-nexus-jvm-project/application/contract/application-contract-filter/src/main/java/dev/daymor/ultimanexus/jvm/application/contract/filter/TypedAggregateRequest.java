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

package dev.daymor.ultimanexus.jvm.application.contract.filter;

/**
 * Marker interface for typed aggregate-request records bound from
 * an external request representation (REST query parameters).
 *
 * <p>
 * A typed aggregate request carries a closed allowlist of
 * aggregate projections and group-by paths declared by the
 * generated {@code {Entity}AggregateRequest} record. The wire form
 * binds two repeatable parameters:
 * </p>
 * <ul>
 * <li>{@code ?aggregate=...} — repeatable, each value is an
 * {@code [alias:][field.]function()} expression.</li>
 * <li>{@code ?groupBy=...} — comma-separated dotted property paths
 * (or repeatable, both forms accepted).</li>
 * </ul>
 *
 * <p>
 * Implementing records expose {@link #toAggregateRequest()} which
 * folds the parsed components into the framework-neutral
 * {@link AggregateRequest} consumed by the persistence chain. The
 * record itself stays vendor-neutral — it has no Spring, Jakarta,
 * or persistence-backend dependencies — so the same record can be
 * bound by any framework that supports record data binding.
 * </p>
 *
 * <p>
 * The record IS the allowlist: {@link #toAggregateRequest()} rejects
 * projections naming fields outside the entity's declared
 * {@code @Aggregatable} surface and group-by paths outside the declared
 * {@code @Groupable} surface, as well as malformed projections. Every
 * rejection is an
 * {@link dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException}
 * that the web layer maps to a {@code 400 Bad Request}.
 * </p>
 *
 * <p>
 * The interface is deliberately not parameterised by the entity: the record
 * is paired with its entity by the code that binds it, and a type parameter
 * no member refers to would only restate that pairing.
 * </p>
 *
 * {@snippet :
 *
 * public record SaleAggregateRequest(@Nullable List<String> aggregate, @Nullable List<String> groupBy)
 *     implements TypedAggregateRequest {
 *
 *     @Override
 *     public AggregateRequest toAggregateRequest() {
 *
 *         return AggregateValidation.toAggregateRequest(AggregateValidation.validate(aggregate, AGGREGATABLE_FIELDS),
 *             AggregateValidation.validateGroupBy(groupBy, GROUPABLE_FIELDS));
 *     }
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    AggregateRequest
 * @since  0.9.0
 */
public interface TypedAggregateRequest {

    /**
     * Folds this typed aggregate request into a framework-neutral
     * {@link AggregateRequest} that the persistence chain consumes.
     *
     * @return the structured aggregate request; never {@code null}.
     */
    AggregateRequest toAggregateRequest();
}
