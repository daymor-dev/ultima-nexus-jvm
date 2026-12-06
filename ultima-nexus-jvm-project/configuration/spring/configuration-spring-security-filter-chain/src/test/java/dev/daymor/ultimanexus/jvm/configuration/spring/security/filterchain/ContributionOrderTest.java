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

package dev.daymor.ultimanexus.jvm.configuration.spring.security.filterchain;

import java.util.List;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.security.EntitySecurityContribution;
import dev.daymor.ultimanexus.jvm.application.contract.security.SecurityContributionRules;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the order entity security contributions are registered in.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ContributionOrderTest {

    /** The track entity's own path. */
    private static final String TRACKS = "/tracks";

    /** Another entity's path, at the same depth. */
    private static final String TAGS = "/tags";

    /** The link below it, guarded by the linked type's roles. */
    private static final String TRACK_TAGS = "/tracks/*/tags";

    /** The audit trail below it, guarded by the history read roles. */
    private static final String TRACK_HISTORY = "/tracks/*/history";

    @Test
    void shouldRegisterNestedPathBeforeThePathItIsNestedUnder() {

        // Registered in bean order the entity's /tracks/** would match first and the link rule never apply.
        final List<EntitySecurityContribution> ordered
            = ContributionOrder.mostSpecificFirst(List.of(contribution(TRACKS), contribution(TRACK_TAGS)));

        assertThat(ordered).extracting(EntitySecurityContribution::basePath).containsExactly(TRACK_TAGS, TRACKS);
    }

    @Test
    void shouldRegisterTheHistoryPathBeforeTheEntityPathWhateverTheBeanOrder() {

        final List<EntitySecurityContribution> ordered
            = ContributionOrder.mostSpecificFirst(List.of(contribution(TRACKS), contribution(TRACK_HISTORY)));

        assertThat(ordered).extracting(EntitySecurityContribution::basePath).containsExactly(TRACK_HISTORY, TRACKS);
    }

    @Test
    void shouldKeepTheOrderOfPathsAtTheSameDepth() {

        final List<EntitySecurityContribution> ordered
            = ContributionOrder.mostSpecificFirst(List.of(contribution(TAGS), contribution(TRACKS)));

        assertThat(ordered).extracting(EntitySecurityContribution::basePath).containsExactly(TAGS, TRACKS);
    }

    private static EntitySecurityContribution contribution(final String path) {

        return new EntitySecurityContribution() {

            @Override
            public String entityName() {

                return path;
            }

            @Override
            public String basePath() {

                return path;
            }

            @Override
            public SecurityContributionRules rules() {

                return new SecurityContributionRules(List.of(), List.of(), List.of(), true);
            }
        };
    }
}
