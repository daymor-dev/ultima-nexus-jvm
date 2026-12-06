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

package dev.daymor.ultimanexus.jvm.infrastructure.relational;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.Operator;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterCriterion;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;

/**
 * Extracts the full-text search term a filter request carries.
 *
 * <p>
 * The framework models full-text search as a {@code MATCHES} criterion. No
 * relational backend can express it through Spring Data's {@code Criteria}
 * — there is no {@code tsvector} comparator — so each backend lifts the
 * term out of the filter and resolves the match its own way, leaving the
 * remaining criteria to the ordinary predicate translation.
 * </p>
 *
 * {@snippet :
 *
 * String term = FullTextTerm.of(filter);
 *
 * if (term != null) {
 *
 *     // resolve the tsvector match for this term
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    RelationalCriteriaFactory
 * @since  0.9.0
 */
public final class FullTextTerm {

    private FullTextTerm() {

        // Not instantiable
    }

    /**
     * Returns the {@code MATCHES} term the filter carries, or {@code null}
     * when it asks for no full-text search.
     *
     * @param  filter the framework filter request.
     * @return        the search term, or {@code null}.
     */
    public static @Nullable String of(final FilterRequest filter) {

        for (final FilterCriterion criterion: filter.criteria()) {

            if (criterion.operator() == Operator.MATCHES && !criterion.values().isEmpty()) {

                final Object value = criterion.values().get(0);

                if (value != null) {

                    return value.toString();
                }
            }
        }
        return null;
    }
}
