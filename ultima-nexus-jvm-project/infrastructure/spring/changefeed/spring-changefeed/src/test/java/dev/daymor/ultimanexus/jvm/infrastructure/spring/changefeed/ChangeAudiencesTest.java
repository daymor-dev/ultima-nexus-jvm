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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.changefeed;

import java.util.List;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.changefeed.ChangeAudience;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipPolicy;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ChangeAudiences} verifying the owner, the related
 * owner, the published flag and the owned-through-parent reads, and the
 * fail-closed result for an unreadable row.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ChangeAudiencesTest {

    /** An owner. */
    private static final String ALICE = "alice";

    /** The owner property. */
    private static final String OWNER = "owner";

    /** The related owner property. */
    private static final String ACCOUNT = "account";

    /** The related owner's name. */
    private static final String CAROL = "carol";

    /** The parent property. */
    private static final String PLAYLIST = "playlist";

    /** The parent type. */
    private static final String PLAYLIST_TYPE = "Playlist";

    /** A property nothing declares. */
    private static final String NOBODY = "nobody";

    /** A scalar owner policy that publishes through a flag. */
    private static final OwnershipPolicy DIRECT = OwnershipPolicy.direct(OWNER, OWNER, List.of(), true, "shared");

    @Test
    void shouldReadScalarOwner() {

        assertThat(ChangeAudiences.of(DIRECT, new Playlist(ALICE, false)))
            .isEqualTo(ChangeAudience.owned(ALICE, false));
    }

    @Test
    void shouldReadThePublishedFlag() {

        assertThat(ChangeAudiences.of(DIRECT, new Playlist(ALICE, true))).isEqualTo(ChangeAudience.owned(ALICE, true));
    }

    @Test
    void shouldTreatRowWithoutOwnerAsShared() {

        assertThat(ChangeAudiences.of(DIRECT, new Playlist(null, false)))
            .isEqualTo(new ChangeAudience(null, false, true));
    }

    @Test
    void shouldReduceRelatedOwnerToItsIdentifier() {

        final UUID id = UUID.randomUUID();
        final OwnershipPolicy related = OwnershipPolicy.direct(ACCOUNT, ACCOUNT, List.of(), true, "");

        assertThat(ChangeAudiences.of(related, new Tag(new Account(id))))
            .isEqualTo(ChangeAudience.owned(id.toString(), false));
    }

    @Test
    void shouldFollowDottedOwnerPath() {

        final OwnershipPolicy dotted = OwnershipPolicy.direct(ACCOUNT, "account.name", List.of(), true, "");

        assertThat(ChangeAudiences.of(dotted, new Tag(new Account(UUID.randomUUID()))))
            .isEqualTo(ChangeAudience.owned(CAROL, false));
    }

    @Test
    void shouldReadThroughTheParentForRowOwnedThroughIt() {

        final OwnershipPolicy through = DIRECT.reachedThrough(PLAYLIST, PLAYLIST_TYPE);

        assertThat(ChangeAudiences.of(through, new Entry(new Playlist(ALICE, true))))
            .isEqualTo(ChangeAudience.owned(ALICE, true));
    }

    @Test
    void shouldFailClosedWhenTheOwnerPropertyCannotBeRead() {

        final OwnershipPolicy missing = OwnershipPolicy.direct(NOBODY, NOBODY, List.of(), true, "");

        assertThat(ChangeAudiences.of(missing, new Playlist(ALICE, false))).isEqualTo(ChangeAudience.unresolved());
    }

    @Test
    void shouldFailClosedWhenTheParentIsNotCarried() {

        final OwnershipPolicy through = DIRECT.reachedThrough(PLAYLIST, PLAYLIST_TYPE);

        assertThat(ChangeAudiences.of(through, new Entry(null))).isEqualTo(ChangeAudience.unresolved());
    }

    private record Playlist(@Nullable String owner, boolean shared) {}

    private record Account(UUID id) {

        public String name() {

            return CAROL;
        }
    }

    private record Tag(Account account) {}

    private record Entry(@Nullable Playlist playlist) {}
}
