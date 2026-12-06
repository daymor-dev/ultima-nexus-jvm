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

package dev.daymor.ultimanexus.jvm.application.contract.ui;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for a list's filter selection and the options a filter offers.
 *
 * <p>
 * The count on the filter button is the only sign a closed filter leaves that the list is narrowed, so it must count
 * chosen values rather than filters; and a related row must be labelled by the property named for it whether its
 * type is a record or a class, since the list cannot know which when it is generated.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FrontendListFilterTest {

    /** The enum filter. */
    private static final String SEVERITY = "severity";

    /** The relationship filter. */
    private static final String TEAM = "team";

    /** A second severity. */
    private static final String MAJOR = "MAJOR";

    /** A team's identifier. */
    private static final String OPS = "ops";

    /** A team's name. */
    private static final String OPERATIONS = "Operations";

    /** Another team's name. */
    private static final String DOCS = "Docs";

    /** A chosen identifier no longer offered. */
    private static final String GONE = "gone";

    /** How many values the counting case chooses. */
    private static final int THREE_CHOSEN = 3;

    /** A value chosen and then removed again. */
    private static final String CRITICAL = "CRITICAL";

    @Test
    void shouldCountChosenValuesAcrossEveryFilter() {

        final FrontendListFilter filter
            = FrontendListFilter.empty().toggled(SEVERITY, CRITICAL).toggled(SEVERITY, MAJOR).toggled(TEAM, OPS);

        assertThat(filter.count()).isEqualTo(THREE_CHOSEN);
        assertThat(filter.values(SEVERITY)).containsExactly(CRITICAL, MAJOR);
    }

    @Test
    void shouldRemoveValueChosenAgainAndForgetFilterLeftEmpty() {

        final FrontendListFilter filter
            = FrontendListFilter.empty().toggled(SEVERITY, CRITICAL).toggled(SEVERITY, CRITICAL);

        assertThat(filter.isEmpty()).isTrue();
        assertThat(filter.selected()).doesNotContainKey(SEVERITY);
    }

    @Test
    void shouldLabelRecordRowsAndClassRowsByTheNamedProperty() {

        final UUID ops = UUID.randomUUID();
        final UUID docs = UUID.randomUUID();

        final List<FrontendOption> options
            = FrontendOptions.of(List.of(new TeamRecord(ops, OPERATIONS), new TeamBean(docs, DOCS)), "name");

        assertThat(options).containsExactly(new FrontendOption(ops.toString(), OPERATIONS),
            new FrontendOption(docs.toString(), DOCS));
    }

    @Test
    void shouldLabelRowByItsIdentifierWhenNoPropertyIsNamed() {

        final UUID ops = UUID.randomUUID();

        assertThat(FrontendOptions.of(List.of(new TeamRecord(ops, OPERATIONS)), ""))
            .containsExactly(new FrontendOption(ops.toString(), ops.toString()));
    }

    @Test
    void shouldShowChosenValueNoLongerOfferedAsItself() {

        final FrontendFacet facet = new FrontendFacet(TEAM, "ultima-nexus.field.ticket.team", "Team",
            List.of(new FrontendOption(OPS, OPERATIONS)), Set.of(OPS, GONE));

        assertThat(facet.chosen()).containsExactly(new FrontendOption(OPS, OPERATIONS), new FrontendOption(GONE, GONE));
    }

    /**
     * A related row whose accessors are its components.
     *
     * @param id   the identifier.
     * @param name the label.
     */
    record TeamRecord(UUID id, String name) {}

    /**
     * A related row exposing getters.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    public static final class TeamBean {

        /** The identifier. */
        private final UUID id;

        /** The label. */
        private final String name;

        TeamBean(final UUID id, final String name) {

            this.id = id;
            this.name = name;
        }

        /**
         * Returns the identifier.
         *
         * @return the identifier.
         */
        public UUID getId() {

            return id;
        }

        /**
         * Returns the label.
         *
         * @return the label.
         */
        public String getName() {

            return name;
        }
    }
}
