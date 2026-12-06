/*
 * Copyright (C) 2026 daymor.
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

package dev.daymor.ultimanexus.jvm.processor.java.spring.stack;

import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.client.ClientParameter;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ClientAggregateSurface}: a client offers the aggregate exactly when the server serves it.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ClientAggregateSurfaceTest {

    /** The first aggregable field in sorted order. */
    private static final String ALPHA = "alpha";

    /** The second aggregable field in sorted order. */
    private static final String ZETA = "zeta";

    /** The first groupable field in sorted order. */
    private static final String BETA = "beta";

    /** The second groupable field in sorted order. */
    private static final String OMEGA = "omega";

    /** The paged-list operation. */
    private static final String FIND_ALL = "FIND_ALL";

    @Test
    void shouldNameTheAllowlistsAndFiltersWhenTheEntityOptsIntoAggregation() {

        final Optional<ClientAggregateSurface> surface
            = ClientAggregateSurface.of(AggregateFixtures.play(), AggregateFixtures.aggregated());

        assertThat(surface).hasValueSatisfying(aggregate -> {

            assertThat(aggregate.aggregable()).containsExactly(AggregateFixtures.PLAYED_AT);
            assertThat(aggregate.groupable()).containsExactly(AggregateFixtures.TRACK);
            assertThat(aggregate.filters()).extracting(ClientParameter::wireName).containsExactly("trackEq", "or");
        });
    }

    @Test
    void shouldSortTheAllowlistsSoTheGeneratedSourceIsStable() {

        final Optional<ClientAggregateSurface> surface = ClientAggregateSurface.of(AggregateFixtures.play(),
            AggregateFixtures.aggregated(Set.of(ZETA, ALPHA), Set.of(OMEGA, BETA)));

        assertThat(surface).hasValueSatisfying(aggregate -> {

            assertThat(aggregate.aggregable()).containsExactly(ALPHA, ZETA);
            assertThat(aggregate.groupable()).containsExactly(BETA, OMEGA);
        });
    }

    @Test
    void shouldOfferTheRowCountAloneWhenTheOperationIsServedWithoutQueryable() {

        // The server serves the route for the AGGREGATE operation alone, with empty allowlists and the synthetic
        // filter record carrying only the or flag.
        final Optional<ClientAggregateSurface> surface
            = ClientAggregateSurface.of(AggregateFixtures.play(CrudOperationSet.all()), QueryConfig.disabled());

        assertThat(surface).hasValueSatisfying(aggregate -> {

            assertThat(aggregate.aggregable()).isEmpty();
            assertThat(aggregate.groupable()).isEmpty();
            assertThat(aggregate.filters()).extracting(ClientParameter::wireName).containsExactly("or");
        });
    }

    @Test
    void shouldOfferTheAggregateWhenQueryableAsksForItEvenIfTheOperationIsNotListed() {

        assertThat(ClientAggregateSurface.of(AggregateFixtures.play(CrudOperationSet.of(FIND_ALL)),
            AggregateFixtures.aggregated())).isPresent();
    }

    @Test
    void shouldOfferNoAggregateWhenTheServerServesNone() {

        assertThat(
            ClientAggregateSurface.of(AggregateFixtures.play(CrudOperationSet.of(FIND_ALL)), QueryConfig.disabled()))
            .isEmpty();
    }
}
