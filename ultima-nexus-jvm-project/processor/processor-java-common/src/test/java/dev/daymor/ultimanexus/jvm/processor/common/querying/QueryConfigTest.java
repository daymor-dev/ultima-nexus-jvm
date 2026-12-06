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

package dev.daymor.ultimanexus.jvm.processor.common.querying;

import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies the configuration an entity's stack is generated from.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class QueryConfigTest {

    /** The entity's package. */
    private static final String PACKAGE = "com.example";

    /** The entity's simple name. */
    private static final String ENTITY = "Shelf";

    /** The page operation. */
    private static final String FIND_ALL = "FIND_ALL";

    /** An entity that only looks rows up. */
    private static final CrudOperationSet LOOKUP_ONLY = CrudOperationSet.of("FIND_BY_ID");

    /** An entity that serves a page. */
    private static final CrudOperationSet PAGE = CrudOperationSet.of(FIND_ALL);

    /** An entity that serves a page and writes. */
    private static final CrudOperationSet PAGE_AND_WRITE = CrudOperationSet.of(FIND_ALL, "SAVE");

    @Test
    void shouldNameTheCountOnlyConfigurationAfterEntityDeclaringNoQuerySurface() {

        // Every class the count-only configuration generates is named after the entity; the unnamed marker
        // would put them in the default package under colliding names.
        final QueryConfig effective
            = QueryConfig.disabled().effectiveFor(PACKAGE, ENTITY, CrudOperationSet.all(), false);

        assertThat(effective.packageName()).isEqualTo(PACKAGE);
        assertThat(effective.entitySimpleName()).isEqualTo(ENTITY);
        assertThat(effective.countEnabled()).isTrue();
    }

    @Test
    void shouldKeepTheMarkerWhenTheEntityNeitherCountsNorAggregates() {

        assertThat(QueryConfig.disabled().effectiveFor(PACKAGE, ENTITY, LOOKUP_ONLY, false))
            .isSameAs(QueryConfig.disabled());
    }

    // A plain page read takes no predicate, so an owned entity's page can only be narrowed through the filter chain;
    // an entity declaring no query surface must still get the chain, with nothing else that a client could call.
    @Test
    void shouldImplyTheFilterChainAndNothingElseForAnOwnedPage() {

        final QueryConfig effective = QueryConfig.disabled().effectiveFor(PACKAGE, ENTITY, PAGE_AND_WRITE, true);

        assertThat(effective.enabled()).isTrue();
        assertThat(effective.ownedReads()).isTrue();
        assertThat(effective.packageName()).isEqualTo(PACKAGE);
        assertThat(effective.entitySimpleName()).isEqualTo(ENTITY);
        assertThat(effective.filterEnabled()).isFalse();
        assertThat(effective.countEnabled()).isFalse();
        assertThat(effective.aggregateEnabled()).isFalse();
        assertThat(effective.properties()).isEmpty();
    }

    @Test
    void shouldKeepTheOptInsTheOwnedPageConfigurationDoesNotReplace() {

        final QueryConfig declared = new QueryConfig("", "", List.of(), List.of(), List.of(), false, false, false,
            Set.of(), Set.of(), true, true, false);

        final QueryConfig effective = declared.effectiveFor(PACKAGE, ENTITY, PAGE, true);

        assertThat(effective.hateoasEnabled()).isTrue();
        assertThat(effective.cqrsEnabled()).isTrue();
    }

    @Test
    void shouldNotImplyTheChainWhenTheEntityServesNoOwnedPage() {

        assertThat(QueryConfig.disabled().effectiveFor(PACKAGE, ENTITY, LOOKUP_ONLY, false))
            .isSameAs(QueryConfig.disabled());
    }

    @Test
    void shouldPreferTheCountOnlyConfigurationWhenTheOwnedEntityAlsoCounts() {

        final QueryConfig effective
            = QueryConfig.disabled().effectiveFor(PACKAGE, ENTITY, CrudOperationSet.all(), true);

        assertThat(effective.countEnabled()).isTrue();
        assertThat(effective.ownedReads()).isFalse();
    }

    @Test
    void shouldLeaveDeclaredQuerySurfaceAsItIs() {

        final QueryConfig declared = QueryConfig.of(PACKAGE, ENTITY, List.of());

        assertThat(declared.effectiveFor(PACKAGE, ENTITY, PAGE, true)).isSameAs(declared);
    }
}
