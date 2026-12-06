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

package dev.daymor.ultimanexus.jvm.processor.common.projection;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ProjectionEndpointNaming}: stripping the
 * entity prefix, kebab-casing the view name, the by-id segment,
 * and the minimal pluralisation of the collection segment.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ProjectionEndpointNamingTest {

    /** Sample entity simple name. */
    private static final String COMPANY = "Company";

    /** Another sample entity simple name. */
    private static final String ORDER = "Order";

    /** Sample entity simple name for the multi-word case. */
    private static final String DEPARTMENT = "Department";

    /** A multi-word projection name not prefixed by its entity. */
    private static final String DEPARTMENT_WITH_COMPANY = "DepartmentWithCompany";

    /** A projection name not prefixed by the entity at all. */
    private static final String BRIEF_VIEW = "BriefView";

    /** Expected collection segment for a {@code CompanySummary} projection. */
    private static final String SUMMARIES = "summaries";

    /** Expected by-id segment for a {@code CompanySummary} projection. */
    private static final String SUMMARY = "summary";

    /** A second view name, in record-name (capitalised) form. */
    private static final String DETAIL = "Detail";

    @Test
    void shouldStripEntityPrefixAndDeriveBothSegments() {

        assertThat(ProjectionEndpointNaming.collectionSegment(COMPANY + SUMMARY, COMPANY)).isEqualTo(SUMMARIES);
        assertThat(ProjectionEndpointNaming.byIdSegment(COMPANY + SUMMARY, COMPANY)).isEqualTo(SUMMARY);
        assertThat(ProjectionEndpointNaming.collectionSegment(COMPANY + DETAIL, COMPANY)).isEqualTo("details");
        assertThat(ProjectionEndpointNaming.byIdSegment(COMPANY + DETAIL, COMPANY)).isEqualTo("detail");
    }

    @Test
    void shouldKebabCaseMultiWordViewNames() {

        assertThat(ProjectionEndpointNaming.collectionSegment(DEPARTMENT_WITH_COMPANY, DEPARTMENT))
            .isEqualTo("with-companies");
        assertThat(ProjectionEndpointNaming.byIdSegment(DEPARTMENT_WITH_COMPANY, DEPARTMENT)).isEqualTo("with-company");
    }

    @Test
    void shouldFallBackToTheWholeNameWhenItDoesNotStartWithTheEntityName() {

        assertThat(ProjectionEndpointNaming.collectionSegment(BRIEF_VIEW, COMPANY)).isEqualTo("brief-views");
        assertThat(ProjectionEndpointNaming.byIdSegment(BRIEF_VIEW, COMPANY)).isEqualTo("brief-view");
    }

    @Test
    void shouldPluraliseSibilantAndConsonantStemEndings() {

        assertThat(ProjectionEndpointNaming.collectionSegment(ORDER + "Box", ORDER)).isEqualTo("boxes");
        assertThat(ProjectionEndpointNaming.collectionSegment(ORDER + "Sketch", ORDER)).isEqualTo("sketches");
        assertThat(ProjectionEndpointNaming.collectionSegment(ORDER + "Inventory", ORDER)).isEqualTo("inventories");
        assertThat(ProjectionEndpointNaming.collectionSegment(ORDER + "Overlay", ORDER)).isEqualTo("overlays");
    }

    @Test
    void shouldCaseInsensitivelyStripTheEntityPrefix() {

        assertThat(ProjectionEndpointNaming.collectionSegment("companySummary", COMPANY)).isEqualTo(SUMMARIES);
    }
}
