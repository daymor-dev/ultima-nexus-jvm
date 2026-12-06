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

package dev.daymor.ultimanexus.jvm.processor.java.spring.stack;

import java.util.List;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.security.OwnershipConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests that the generated ownership contribution carries the second subject and the read grants to runtime as data.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class EntityOwnershipContributionNamedSubjectsTest {

    /** The text {@code owner}, which several cases share. */
    private static final String OWNER = "owner";

    /** The text {@code inviter}, which several cases share. */
    private static final String INVITER = "inviter";

    /** The text {@code invitee}, which several cases share. */
    private static final String INVITEE = "invitee";

    /** The text {@code com.example}, which several cases share. */
    private static final String PACKAGE = "com.example";

    /** Test processor identifier embedded in {@code @Generated}. */
    private static final String PROCESSOR = "com.example.TestProcessor";

    @Test
    void shouldCarryTheSecondSubjectColumnToRuntime() {

        final String source
            = EntityOwnershipContributionGenerator
                .generate(PACKAGE, "PlaylistShare",
                    new OwnershipConfig(true, INVITER, List.of(), false, "", "", INVITEE, List.of()), "", PROCESSOR,
                    INVITEE, List.of())
                .toString();

        assertThat(source).contains("OwnershipPolicy.direct(\"inviter\", \"inviter\", List.of(), false, \"\")")
            .contains(".withParty(\"invitee\", \"invitee\")")
            .doesNotContain("withGrants");
    }

    @Test
    void shouldCarryTheReadGrantsToRuntime() {

        final String source = render(grant(List.of(), List.of()));

        assertThat(source).contains(".withGrants(List.of(new OwnershipPolicy.ReadGrant(")
            .contains("\"com.example.PlaylistShareEntity\"")
            .contains("\"playlistId\"")
            .contains("List.of(\"ACCEPTED\")")
            .contains("\"inviter\"")
            .contains("\"com.example.PlaylistEntity\"")
            .doesNotContain("withParty");
    }

    @Test
    void shouldCarryThePreviewStatesAndFieldsToRuntime() {

        final String source = render(grant(List.of("PENDING"), List.of("name")));

        assertThat(source).contains("List.of(\"ACCEPTED\"), \"inviter\"")
            .contains("List.of(\"PENDING\")")
            .contains("List.of(\"name\")");
    }

    private static
        ReadGrantResolver.Resolved grant(final List<String> previewValues, final List<String> previewFields) {

        return new ReadGrantResolver.Resolved("com.example.PlaylistShareEntity", "playlistId", INVITEE, "status",
            List.of("ACCEPTED"), INVITER, "com.example.PlaylistEntity", OWNER, previewValues, previewFields);
    }

    private static String render(final ReadGrantResolver.Resolved grant) {

        return EntityOwnershipContributionGenerator
            .generate(PACKAGE, "Playlist", new OwnershipConfig(true, OWNER, List.of(), false, "", ""), "", PROCESSOR,
                "", List.of(grant))
            .toString();
    }
}
