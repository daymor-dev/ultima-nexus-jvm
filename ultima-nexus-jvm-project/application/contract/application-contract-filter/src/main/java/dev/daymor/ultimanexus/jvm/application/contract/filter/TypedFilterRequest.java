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
 * Marker interface for typed filter-request records bound from
 * an external request representation (most commonly REST query
 * parameters).
 *
 * <p>
 * A typed filter request carries one nullable component per
 * {@code (property, operator)} pair that may be filtered on a
 * given entity. The component type matches the filtered
 * property's Java type; an absent (null) component means "do not
 * apply this predicate." This shape makes the inbound REST
 * surface compile-time safe — a typo on a field name is a
 * compile error in the calling code rather than a runtime
 * {@code 400} — and allows generated client SDKs (TypeScript,
 * Kotlin, Java) to expose the filter surface with autocomplete.
 * </p>
 *
 * <p>
 * Implementing records expose {@link #toFilterRequest()} which
 * folds non-null components into the framework-neutral
 * {@link FilterRequest} consumed by the persistence chain. The
 * record itself stays vendor-neutral — it has no Spring,
 * Jakarta, or persistence-backend dependencies — so the same
 * record can be bound by any framework that supports record
 * data binding (Spring MVC, Jakarta REST, plain Java clients).
 * </p>
 *
 * {@snippet :
 *
 * public record CompanyFilterRequest(
 *     @Nullable String nameEq, @Nullable String nameStartsWith, @Nullable List<Status> statusIn)
 *     implements TypedFilterRequest {
 *
 *     @Override
 *     public FilterRequest toFilterRequest() {
 *
 *         final List<FilterCriterion> criteria = new ArrayList<>();
 *
 *         if (nameEq != null) {
 *
 *             criteria.add(FilterCriterion.of("name", Operator.EQ, nameEq));
 *         }
 *
 *         if (nameStartsWith != null) {
 *
 *             criteria.add(FilterCriterion.of("name", Operator.STARTS_WITH, nameStartsWith));
 *         }
 *
 *         if (statusIn != null) {
 *
 *             criteria.add(FilterCriterion.in("status", Operator.IN, List.copyOf(statusIn)));
 *         }
 *         return FilterRequest.of(criteria);
 *     }
 * }
 * }
 *
 * <p>
 * The interface is deliberately not parameterised by the entity: the record
 * is paired with its entity by the code that binds it, and a type parameter
 * no member refers to would only restate that pairing.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    FilterRequest
 * @see    FilterCriterion
 * @since  0.9.0
 */
public interface TypedFilterRequest {

    /**
     * Folds this typed request into a framework-neutral
     * {@link FilterRequest} that the persistence chain consumes.
     *
     * <p>
     * Implementations build a list of {@link FilterCriterion}
     * from non-null components and return
     * {@link FilterRequest#of(java.util.List)}. An all-null
     * record returns {@link FilterRequest#empty()} (matches every
     * row).
     * </p>
     *
     * @return The structured filter request; never {@code null}.
     */
    FilterRequest toFilterRequest();
}
