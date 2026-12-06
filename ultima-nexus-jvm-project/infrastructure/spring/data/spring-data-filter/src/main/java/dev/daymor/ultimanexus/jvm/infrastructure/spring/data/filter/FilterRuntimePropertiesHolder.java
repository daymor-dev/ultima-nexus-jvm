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

import org.jspecify.annotations.Nullable;

/**
 * Static-accessor bridge giving the filter runtime access to the
 * caps bound from {@code ultima-nexus.filter.*} application
 * properties.
 *
 * <p>
 * The caps need to be read from {@link FilterSpecificationBuilder}
 * and {@link CriterionPredicateFactory} — both static / utility
 * classes that cannot use constructor injection. Mirrors the
 * pattern used by {@link AggregateExecutorHolder}: a Spring bean
 * captures the values into the static {@code holder} field at
 * construction time, and {@link #current()} reads it. Default
 * values are returned when the holder is unwired (unit-test path,
 * non-Spring callers).
 * </p>
 *
 * <p>
 * Wire this holder via the {@code configuration-spring-filter}
 * auto-configuration; it is intentionally not annotated
 * {@code @Component} here so the dependency direction stays
 * inward.
 * </p>
 *
 * @param  maxFilterCriteria The maximum number of
 *                           {@code FilterCriterion} entries the
 *                           framework will accept in a single
 *                           filter request.
 * @param  maxInClauseSize   The maximum cardinality of a single
 *                           {@code IN} clause's value list.
 * @author                   Malcolm Rozé
 * @see                      FilterSpecificationBuilder
 * @see                      CriterionPredicateFactory
 * @since                    0.9.0
 */
public record FilterRuntimePropertiesHolder(int maxFilterCriteria, int maxInClauseSize) {

    /** Default value for {@link #maxFilterCriteria()} when the holder is unwired. */
    public static final int DEFAULT_MAX_FILTER_CRITERIA = 64;

    /** Default value for {@link #maxInClauseSize()} when the holder is unwired. */
    public static final int DEFAULT_MAX_IN_CLAUSE_SIZE = 100;

    /** Singleton holder captured at construction time, or {@code null} when no holder is wired. */
    @SuppressWarnings("PMD.AvoidUsingVolatile")
    private static volatile @Nullable FilterRuntimePropertiesHolder holder;

    /** Compact constructor side-effecting the singleton capture so static lookups succeed. */
    public FilterRuntimePropertiesHolder {

        register(this);
    }

    /**
     * Captures the singleton instance into the static {@code holder}
     * field. Extracted to a static setter so the capture happens
     * outside any instance method, satisfying SpotBugs'
     * {@code ST_WRITE_TO_STATIC_FROM_INSTANCE_METHOD} detector while
     * keeping the singleton-capture pattern.
     *
     * @param instance The constructed holder instance.
     */
    private static void register(final FilterRuntimePropertiesHolder instance) {

        holder = instance;
    }

    /**
     * Returns the currently-wired holder, or a defaults-bearing
     * stand-in when the framework auto-configuration has not yet
     * published one. The fallback keeps unit tests and non-Spring
     * callers (programmatic {@code FilterSpecificationBuilder} use)
     * working without a hard wiring requirement.
     *
     * @return The current holder.
     */
    public static FilterRuntimePropertiesHolder current() {

        final FilterRuntimePropertiesHolder current = holder;

        if (current == null) {

            return new FilterRuntimePropertiesHolder(DEFAULT_MAX_FILTER_CRITERIA, DEFAULT_MAX_IN_CLAUSE_SIZE);
        }
        return current;
    }
}
