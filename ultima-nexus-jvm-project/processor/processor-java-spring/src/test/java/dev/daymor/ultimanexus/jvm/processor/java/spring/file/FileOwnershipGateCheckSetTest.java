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

package dev.daymor.ultimanexus.jvm.processor.java.spring.file;

import java.util.List;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests that a scoped attachment controller carries exactly the checks its routes call: a controller with no write
 * route (a rendition, a derived file) carries no write check that nothing would call.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FileOwnershipGateCheckSetTest {

    /** The uploaded artwork attachment. */
    private static final String ARTWORK = "TrackArtwork";

    /** The artwork's segment. */
    private static final String ARTWORK_SEGMENT = "artwork";

    /** The artwork's bucket. */
    private static final String ARTWORK_BUCKET = "track_artwork";

    /** The derived rendition attachment. */
    private static final String RENDITION = "TrackArtworkRendition";

    /** The rendition's segment. */
    private static final String RENDITION_SEGMENT = "artwork-rendition";

    /** The rendition's bucket. */
    private static final String RENDITION_BUCKET = "track_artwork_rendition";

    @Test
    void shouldAddOnlyTheReadCheckToTheReadOnlyControllerOfOwnedDerivedAttachment() {

        final List<String> methods = methodNamesOf(new FileSubResourceControllerGenerator(
            FileGeneratorFixtures.ownedConfig(RENDITION, RENDITION_SEGMENT, RENDITION_BUCKET),
            FileGeneratorFixtures.rendition()));

        assertThat(methods).contains(FileOwnershipGate.REQUIRE_READABLE)
            .doesNotContain(FileOwnershipGate.REQUIRE_WRITABLE);
    }

    @Test
    void shouldAddOnlyTheReadCheckToTheReadOnlyControllerOfTenantScopedDerivedAttachment() {

        final List<String> methods = methodNamesOf(new FileSubResourceControllerGenerator(
            FileGeneratorFixtures.tenantConfig(RENDITION, RENDITION_SEGMENT, RENDITION_BUCKET),
            FileGeneratorFixtures.rendition()));

        assertThat(methods).contains(FileOwnershipGate.REQUIRE_READABLE)
            .doesNotContain(FileOwnershipGate.REQUIRE_WRITABLE);
    }

    @Test
    void shouldAddBothChecksToTheControllerOfOwnedUploadedAttachment() {

        final List<String> methods = methodNamesOf(new FileSubResourceControllerGenerator(
            FileGeneratorFixtures.ownedConfig(ARTWORK, ARTWORK_SEGMENT, ARTWORK_BUCKET),
            FileGeneratorFixtures.artwork()));

        assertThat(methods).contains(FileOwnershipGate.REQUIRE_READABLE, FileOwnershipGate.REQUIRE_WRITABLE);
    }

    private static List<String> methodNamesOf(final FileSubResourceControllerGenerator generator) {

        return generator.generate().typeSpec.methodSpecs.stream().map(method -> method.name).toList();
    }
}
