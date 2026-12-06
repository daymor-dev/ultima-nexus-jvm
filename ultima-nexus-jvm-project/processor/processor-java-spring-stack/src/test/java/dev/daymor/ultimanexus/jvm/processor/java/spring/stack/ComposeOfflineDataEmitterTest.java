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

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.kmp.KmpOutput;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * One offline bundle per module, wherever its entities live and whether or not any of them renders screens.
 */
class ComposeOfflineDataEmitterTest {

    /** The bundle's file name. */
    private static final String BUNDLE_FILE = ComposeOfflineDataGenerator.BUNDLE_NAME + ".kt";

    /** The directory the bundle lands in: the compose package of the packages the entities share. */
    private static final String BUNDLE_DIRECTORY = "com/example/frontend/compose";

    @Test
    void shouldWriteOneBundleAtTheSharedPackageListingEveryRepository(@TempDir final Path root) throws IOException {

        final FakeSourceEnvironment environment = environment(root);
        final ComposeOfflineDataEmitter emitter = new ComposeOfflineDataEmitter();
        note(emitter, OfflineBundleFixtures.TICKET, OfflineBundleFixtures.SUPPORT_PACKAGE, true,
            ComposeStoreGenerator.Mode.SYNCED);
        note(emitter, OfflineBundleFixtures.PLAY_EVENT, OfflineBundleFixtures.MUSIC_PACKAGE, false,
            ComposeStoreGenerator.Mode.QUEUE_ONLY);

        emitter.writeIfNotEmpty(environment);

        final String source = Files.readString(root.resolve(BUNDLE_DIRECTORY).resolve(BUNDLE_FILE));
        assertThat(source).startsWith("package com.example.frontend.compose")
            .containsSubsequence("public val playEvent:", "public val ticket:");

        try (Stream<Path> files = Files.walk(root)) {

            assertThat(files.filter(Files::isRegularFile)).as("exactly one bundle").hasSize(1);
        }
    }

    @Test
    void shouldWriteTheSameBundleWhicheverOrderTheEntitiesWereSeenIn(@TempDir final Path root) throws IOException {

        final ComposeOfflineDataEmitter forward = new ComposeOfflineDataEmitter();
        note(forward, OfflineBundleFixtures.TICKET, OfflineBundleFixtures.SUPPORT_PACKAGE, true,
            ComposeStoreGenerator.Mode.SYNCED);
        note(forward, OfflineBundleFixtures.PLAY_EVENT, OfflineBundleFixtures.MUSIC_PACKAGE, false,
            ComposeStoreGenerator.Mode.QUEUE_ONLY);
        final ComposeOfflineDataEmitter backward = new ComposeOfflineDataEmitter();
        note(backward, OfflineBundleFixtures.PLAY_EVENT, OfflineBundleFixtures.MUSIC_PACKAGE, false,
            ComposeStoreGenerator.Mode.QUEUE_ONLY);
        note(backward, OfflineBundleFixtures.TICKET, OfflineBundleFixtures.SUPPORT_PACKAGE, true,
            ComposeStoreGenerator.Mode.SYNCED);

        forward.writeIfNotEmpty(environment(root.resolve("a")));
        backward.writeIfNotEmpty(environment(root.resolve("b")));

        assertThat(Files.readString(root.resolve("a").resolve(BUNDLE_DIRECTORY).resolve(BUNDLE_FILE)))
            .isEqualTo(Files.readString(root.resolve("b").resolve(BUNDLE_DIRECTORY).resolve(BUNDLE_FILE)));
    }

    @Test
    void shouldRegenerateTheBundleOnEveryBuildBecauseNothingInItIsTheApplicationsToEdit(@TempDir final Path root)
        throws IOException {

        final Path directory = Files.createDirectories(root.resolve("com/example/support/frontend/compose"));
        Files.writeString(directory.resolve(BUNDLE_FILE), "stale");
        final ComposeOfflineDataEmitter emitter = new ComposeOfflineDataEmitter();
        note(emitter, OfflineBundleFixtures.TICKET, OfflineBundleFixtures.SUPPORT_PACKAGE, true,
            ComposeStoreGenerator.Mode.SYNCED);

        emitter.writeIfNotEmpty(environment(root));

        assertThat(Files.readString(directory.resolve(BUNDLE_FILE))).contains("public class OfflineData(");
    }

    @Test
    void shouldWriteNothingWhenNoEntityHasAnOfflineRepository(@TempDir final Path root) throws IOException {

        final ComposeOfflineDataEmitter emitter = new ComposeOfflineDataEmitter();

        emitter.writeIfNotEmpty(environment(root));

        assertThat(emitter.isEmpty()).isTrue();

        try (Stream<Path> files = Files.walk(root)) {

            assertThat(files.filter(Files::isRegularFile)).isEmpty();
        }
    }

    @Test
    void shouldWriteNothingWhenTheBuildNamedNoOutput() {

        final FakeSourceEnvironment environment = FakeSourceEnvironment.builder().build();
        final ComposeOfflineDataEmitter emitter = new ComposeOfflineDataEmitter();
        note(emitter, OfflineBundleFixtures.TICKET, OfflineBundleFixtures.SUPPORT_PACKAGE, true,
            ComposeStoreGenerator.Mode.SYNCED);

        emitter.writeIfNotEmpty(environment);

        assertThat(environment.recorded().errors()).isEmpty();
    }

    @Test
    void shouldRefuseTwoEntitiesSharingOnePropertyAndWriteNothing(@TempDir final Path root) throws IOException {

        final FakeSourceEnvironment environment = environment(root);
        final ComposeOfflineDataEmitter emitter = new ComposeOfflineDataEmitter();
        note(emitter, OfflineBundleFixtures.TICKET, OfflineBundleFixtures.SUPPORT_PACKAGE, true,
            ComposeStoreGenerator.Mode.SYNCED);
        note(emitter, OfflineBundleFixtures.TICKET, OfflineBundleFixtures.MUSIC_PACKAGE, false,
            ComposeStoreGenerator.Mode.SYNCED);

        emitter.writeIfNotEmpty(environment);

        assertThat(environment.recorded().errors()).singleElement().asString().contains("Ticket", "`ticket`");

        try (Stream<Path> files = Files.walk(root)) {

            assertThat(files.filter(Files::isRegularFile)).isEmpty();
        }
    }

    @Test
    void shouldBeWrittenByTheThemeEmitterEvenWhenNoEntityRendersScreens(@TempDir final Path root) throws IOException {

        final ComposeThemeEmitter themes = new ComposeThemeEmitter();
        note(themes.offlineDataEmitter(), OfflineBundleFixtures.PLAY_EVENT, OfflineBundleFixtures.MUSIC_PACKAGE, false,
            ComposeStoreGenerator.Mode.QUEUE_ONLY);

        themes.writeIfNotEmpty(environment(root));

        assertThat(root.resolve("com/example/music/frontend/compose").resolve(BUNDLE_FILE)).exists();
    }

    private static void note(
        final ComposeOfflineDataEmitter emitter, final String entity, final String packageName, final boolean versioned,
        final ComposeStoreGenerator.Mode mode) {

        final EntityMetadata metadata = OfflineBundleFixtures.metadata(entity, packageName, versioned, versioned);
        final ComposeStoreGenerator generator = ComposeStoreGenerator.of(metadata, ClientCapabilities.none(), mode);

        emitter.note(packageName, packageName + '.' + entity, ComposeOfflineDataGenerator.Entry.of(entity, generator));
    }

    private static FakeSourceEnvironment environment(final Path root) {

        return FakeSourceEnvironment.builder()
            .withOption(KmpOutput.OPTION, root.toString())
            .withType(FakeSourceType.of(OfflineBundleFixtures.SUPPORT_PACKAGE + '.' + OfflineBundleFixtures.TICKET,
                SourceShape.RECORD, List.of(), List.of()))
            .withType(FakeSourceType.of(OfflineBundleFixtures.MUSIC_PACKAGE + '.' + OfflineBundleFixtures.TICKET,
                SourceShape.RECORD, List.of(), List.of()))
            .build();
    }
}
