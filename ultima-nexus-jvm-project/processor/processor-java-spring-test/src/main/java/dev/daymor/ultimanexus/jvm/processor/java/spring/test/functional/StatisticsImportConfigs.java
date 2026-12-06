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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test.functional;

import java.util.List;

import com.squareup.javapoet.ClassName;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.ControllerSurfaceFlags;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.SpringTestClassNames;

/**
 * Resolves the {@code @Import} test configs a generated {@code {Entity}FT}
 * needs because one of its mixins performs a Hibernate single-prepared-
 * statement assertion.
 *
 * <p>
 * The named-projection and expand suites both assert a query count via
 * {@code HibernateStatisticsTestConfig#assertQueryCount}, which only
 * observes statements when that config is imported. The config is added
 * exactly once when either suite applies.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class StatisticsImportConfigs {

    private StatisticsImportConfigs() {

        // Not instantiable
    }

    /**
     * Returns the Hibernate-statistics config when a query-count suite
     * applies to the entity, or an empty list otherwise.
     *
     * @param  metadata the entity metadata
     * @param  flags    the resolved surface flags
     * @param  plans    the resolved read-side seed recipes
     * @return          the configs to add to the FT's {@code @Import}
     */
    static List<ClassName> forEntity(
        final EntityMetadata metadata, final ControllerSurfaceFlags flags, final ReadSidePlans plans) {

        final boolean needsStatistics = ProjectionAccessMethods.countsStatements(metadata, plans.projections())
            || ExpandAccessMethods.applies(metadata, flags)
            || CountAccessMethods.applies(metadata, flags);

        if (needsStatistics) {

            return List.of(SpringTestClassNames.HIBERNATE_STATISTICS_TEST_CONFIG);
        }
        return List.of();
    }
}
