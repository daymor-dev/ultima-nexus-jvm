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

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the many-owner attachment lookup controller.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FileLookupControllerGeneratorTest {

    /** The attachment stem. */
    private static final String AUDIO = "TrackAudio";

    /** The attachment segment. */
    private static final String SEGMENT = "audio";

    /** The attachment bucket. */
    private static final String BUCKET = "track_audio";

    /** Each owner is listed through the helper turning a refusal into no rows. */
    private static final String LISTED_OR_NONE = ".flatMap(id -> listedOrNone(id).stream()";

    /** The refusal the helper turns into no rows. */
    private static final String OUT_OF_REACH = "catch (final NotFoundException outOfReach) {";

    private static String source(final boolean reactive) {

        return new FileLookupControllerGenerator(FileGeneratorFixtures.config(AUDIO, SEGMENT, BUCKET), reactive)
            .generate()
            .toString();
    }

    private static String ownedSource(final boolean reactive) {

        return new FileLookupControllerGenerator(FileGeneratorFixtures.ownedConfig(AUDIO, SEGMENT, BUCKET), reactive)
            .generate()
            .toString();
    }

    // The delegated listing refuses an owner the caller cannot read as it refuses a missing one; the lookup answers
    // both with no rows, so one request naming many owners cannot probe which of them exist.
    @Test
    void shouldListNothingForAnOwnerOutOfReachWhenTheEntityIsOwned() {

        assertThat(ownedSource(false)).contains(LISTED_OR_NONE)
            .contains("private List<StoredFile> listedOrNone(final UUID ownerId) {")
            .contains("return files.list(ownerId);")
            .contains(OUT_OF_REACH)
            .contains("return List.of();");
    }

    @Test
    void shouldStreamNothingForAnOwnerOutOfReachWhenTheEntityIsOwnedAndReactive() {

        assertThat(ownedSource(true))
            .contains("files.list(id).onErrorResume(NotFoundException.class, outOfReach -> Flux.empty())");
    }

    // Another tenant's row is refused by the delegated listing as a missing one, so naming it lists nothing.
    @Test
    void shouldListNothingForAnotherTenantsRowWhenTheEntityIsTenantScoped() {

        final String source
            = new FileLookupControllerGenerator(FileGeneratorFixtures.tenantConfig(AUDIO, SEGMENT, BUCKET), false)
                .generate()
                .toString();

        assertThat(source).contains(LISTED_OR_NONE).contains(OUT_OF_REACH);
    }

    @Test
    void shouldKeepTheLookupOfAnUnownedEntityAsItWas() {

        assertThat(source(false) + source(true)).doesNotContain("NotFoundException").doesNotContain("listedOrNone");
    }

    @Test
    void shouldMapTheLookupBesideTheAttachmentCollectionNotUnderAnOwnerId() {

        assertThat(source(false)).contains("class TrackAudioFileLookupController")
            .contains("@RequestMapping(\"/api/tracks/audio/by-owners\")")
            .doesNotContain("{id}");
    }

    @Test
    void shouldListEveryOwnersFilesThroughTheSubResourceListingLabelledWithTheOwner() {

        assertThat(source(false)).contains("TrackAudioFileSubResourceController files")
            .contains("public List<StoredFile> listByOwners(@RequestParam List<UUID> ownerIds)")
            .contains("files.list(id).stream().map(file -> file.ownedBy(String.valueOf(id)))");
    }

    @Test
    void shouldRefuseMoreOwnersThanTheCap() {

        assertThat(source(false)).contains("ownerIds.size() > MAXIMUM_OWNERS")
            .contains("new ResponseStatusException(HttpStatus.BAD_REQUEST");
    }

    @Test
    void shouldStreamTheLookupOnTheReactiveStack() {

        assertThat(source(true)).contains("public Flux<StoredFile> listByOwners(@RequestParam List<UUID> ownerIds)")
            .contains("Flux.fromIterable(ownerIds.stream().distinct().toList())")
            .contains(".concatMap(id -> files.list(id).map(file -> file.ownedBy(String.valueOf(id))))")
            .contains("Flux.error(new ResponseStatusException(HttpStatus.BAD_REQUEST");
    }
}
