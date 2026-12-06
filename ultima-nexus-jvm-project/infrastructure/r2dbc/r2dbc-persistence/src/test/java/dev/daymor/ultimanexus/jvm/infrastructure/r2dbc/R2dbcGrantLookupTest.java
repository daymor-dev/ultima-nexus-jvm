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

package dev.daymor.ultimanexus.jvm.infrastructure.r2dbc;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the issuer rule of {@link R2dbcGrantLookup}: a grant counts only when whoever wrote it owns the
 * row it points at.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class R2dbcGrantLookupTest {

    /** The owner of the owned row. */
    private static final String ALICE = "alice";

    /** A subject who owns nothing. */
    private static final String MALLORY = "mallory";

    /** The identifier of the owned row. */
    private static final String PLAYLIST = "playlist-1";

    @Test
    void shouldKeepOneGrantIssuedByTheOwnerOfTheRow() {

        final List<Object> kept = R2dbcGrantLookup
            .retainIssuedByOwner(List.of(new R2dbcGrantLookup.Issued(PLAYLIST, ALICE)), Map.of(PLAYLIST, ALICE));

        assertThat(kept).containsExactly(PLAYLIST);
    }

    @Test
    void shouldDropOneGrantIssuedBySomeoneWhoDoesNotOwnTheRow() {

        final List<Object> kept = R2dbcGrantLookup
            .retainIssuedByOwner(List.of(new R2dbcGrantLookup.Issued(PLAYLIST, MALLORY)), Map.of(PLAYLIST, ALICE));

        assertThat(kept).isEmpty();
    }

    @Test
    void shouldDropOneGrantWithoutAnIssuer() {

        final List<Object> kept = R2dbcGrantLookup
            .retainIssuedByOwner(List.of(new R2dbcGrantLookup.Issued(PLAYLIST, null)), Map.of(PLAYLIST, ALICE));

        assertThat(kept).isEmpty();
    }

    @Test
    void shouldDropOneGrantWhoseRowIsGone() {

        final List<Object> kept
            = R2dbcGrantLookup.retainIssuedByOwner(List.of(new R2dbcGrantLookup.Issued(PLAYLIST, ALICE)), Map.of());

        assertThat(kept).isEmpty();
    }

    @Test
    void shouldListOneRowOnceHoweverManyGrantsOpenIt() {

        final List<Object> kept = R2dbcGrantLookup.retainIssuedByOwner(
            List.of(new R2dbcGrantLookup.Issued(PLAYLIST, ALICE), new R2dbcGrantLookup.Issued(PLAYLIST, ALICE)),
            Map.of(PLAYLIST, ALICE));

        assertThat(kept).containsExactly(PLAYLIST);
    }
}
