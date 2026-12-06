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

package dev.daymor.ultimanexus.jvm.configuration.spring.filter;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Spring-binding record carrying the filter runtime caps.
 *
 * <p>
 * Bound from {@code ultima-nexus.filter.*} application properties
 * by Spring Boot constructor-based binding. Caps the worst-case
 * size of a single filter request to protect the persistence
 * layer from pathological client inputs. Both caps reject
 * exceeding requests with a 400 Bad Request response carrying a
 * descriptive Problem Detail body.
 * </p>
 *
 * {@snippet lang=properties :
 * ultima-nexus.filter.max-filter-criteria = 64
 * ultima-nexus.filter.max-in-clause-size  = 100
 * }
 *
 * @param  maxFilterCriteria Maximum number of
 *                           {@code FilterCriterion} entries the
 *                           framework will accept in a single
 *                           filter request. Caps the worst-case
 *                           {@code Specification} tree depth.
 * @param  maxInClauseSize   Maximum cardinality of a single
 *                           {@code IN} clause's value list. Many
 *                           database vendors choke on {@code IN}
 *                           clauses past a few hundred entries.
 * @author                   Malcolm Rozé
 * @since                    0.9.0
 */
@ConfigurationProperties(prefix = "ultima-nexus.filter")
public record FilterConfigurationProperties(int maxFilterCriteria, int maxInClauseSize) {

    /** Default value for {@link #maxFilterCriteria()}. */
    public static final int DEFAULT_MAX_FILTER_CRITERIA = 64;

    /** Default value for {@link #maxInClauseSize()}. */
    public static final int DEFAULT_MAX_IN_CLAUSE_SIZE = 100;

    /**
     * Compact constructor applying defaults when fields are absent
     * or non-positive.
     */
    public FilterConfigurationProperties {

        if (maxFilterCriteria <= 0) {

            maxFilterCriteria = DEFAULT_MAX_FILTER_CRITERIA;
        }

        if (maxInClauseSize <= 0) {

            maxInClauseSize = DEFAULT_MAX_IN_CLAUSE_SIZE;
        }
    }

    /**
     * Returns a properties record populated with defaults.
     *
     * @return The default-valued properties record.
     */
    public static FilterConfigurationProperties defaults() {

        return new FilterConfigurationProperties(DEFAULT_MAX_FILTER_CRITERIA, DEFAULT_MAX_IN_CLAUSE_SIZE);
    }
}
