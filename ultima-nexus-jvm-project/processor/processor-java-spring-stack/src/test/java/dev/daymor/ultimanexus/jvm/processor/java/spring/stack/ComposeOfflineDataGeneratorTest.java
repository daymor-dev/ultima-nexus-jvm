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
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.kmp.KotlinTypeNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.DomainTypes;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The generated offline bundle: every repository of a module opened over one set of stores.
 *
 * <p>
 * The rendered text is asserted here. That it compiles and behaves is proven by the checked-in copy of real output the
 * multiplatform store runtime compiles and runs, which
 * {@link #shouldMatchTheCheckedInRuntimeFixtureSoDriftFailsTestsInsteadOfHiding}
 * keeps equal to the template.
 * </p>
 */
class ComposeOfflineDataGeneratorTest {

    /** The package the bundle is generated into. */
    private static final String BUNDLE_PACKAGE = "com.example.frontend.compose";

    /** Splitting on the shared map's argument cuts two repositories' text into this many parts. */
    private static final int SPLIT_PARTS = 3;

    /** The package declaration keyword. */
    private static final String PACKAGE_KEYWORD = "package ";

    /** The suffix of a generated repository. */
    private static final String REPOSITORY_SUFFIX = "OfflineRepository";

    /** The suffix of a generated client. */
    private static final String CLIENT_SUFFIX = "Client";

    /** The system property naming the working directory the fixture is resolved from. */
    private static final String USER_DIR_PROPERTY = "user.dir";

    /** The checked-in copy of the bundle, relative to any ancestor of the working directory. */
    private static final String FIXTURE
        = "kmp/kmp-store/src/commonTest/kotlin/dev/daymor/ultimanexus/kmp/store/generated/OfflineData.kt";

    @Test
    void shouldExposeEveryRepositoryUnderTheEntityNameInTheGivenOrder() {

        final String source = generate(ticket(), playEvent());

        assertThat(source).contains("public class OfflineData(")
            .containsSubsequence("public val ticket: com.example.support.frontend.compose.TicketOfflineRepository,",
                "public val playEvent: com.example.music.frontend.compose.PlayEventOfflineRepository,");
    }

    @Test
    void shouldShareOneIdentityMapAmongAllRepositories() {

        final String source = generate(ticket(), playEvent());

        assertThat(source).containsOnlyOnce("val ids = factory.localIds()");
        assertThat(source.split("ids = ids,", -1)).as("each repository is given the shared map").hasSize(SPLIT_PARTS);
    }

    @Test
    void shouldGiveTheRepositoryKeepingRowsItsStoreAndProgressiveSwitch() {

        final String source = generate(ticket());

        assertThat(source)
            .contains("store = factory.store(\"Ticket\", "
                + KotlinTypeNames.render(DomainTypes.responseOf(ticketMetadata()))
                + ".serializer()) { it.id.orEmpty() },")
            .contains("queue = factory.pendingWrites(\"Ticket\"),")
            .contains("progressive = progressive,");
    }

    @Test
    void shouldGiveTheWriteOnlyRepositoryNeitherStoreNorProgressiveSwitch() {

        final String source = generate(playEvent());

        assertThat(source).contains("queue = factory.pendingWrites(\"PlayEvent\"),")
            .doesNotContain("factory.store(")
            .doesNotContain("progressive = progressive")
            .doesNotContain("conflicts");
    }

    @Test
    void shouldOpenLinkStoreOnlyWhereTheRepositoryKeepsLinks() {

        assertThat(generate(ticket())).contains("links = factory.links(\"Ticket\"),");
        assertThat(generate(playEvent())).doesNotContain("factory.links(");
    }

    @Test
    void shouldDismissConflictsOnlyWhereRowsAreKept() {

        final String source = generate(ticket(), playEvent());

        assertThat(source).contains("ticket.conflicts.value.forEach(ticket::dismissConflict)")
            .doesNotContain("playEvent.conflicts");
    }

    @Test
    void shouldSyncAndForgetEveryRepository() {

        final String source = generate(ticket(), playEvent());

        assertThat(source).contains("ticket.sync(),", "playEvent.sync(),", "ticket.forgetLocalData()",
            "playEvent.forgetLocalData()");
    }

    @Test
    void shouldBoundThePassesByTheNumberOfRepositories() {

        assertThat(generate(ticket(), playEvent())).contains("settle(2) {");
        assertThat(generate(ticket())).contains("settle(1) {");
    }

    @Test
    void shouldQuotePropertyNamedLikeKotlinKeyword() {

        final ComposeOfflineDataGenerator.Entry entry = new ComposeOfflineDataGenerator.Entry("Object", "p.ObjectRepo",
            "p.ObjectClient", "p.ObjectResponse", "null", new ComposeOfflineDataGenerator.Shape(false, false, false));

        assertThat(entry.property()).isEqualTo("`object`");
        assertThat(new ComposeOfflineDataGenerator(BUNDLE_PACKAGE, List.of(entry)).generate())
            .contains("public val `object`: p.ObjectRepo,");
    }

    @Test
    void shouldRefuseBundleWithoutRepositories() {

        assertThatThrownBy(() -> new ComposeOfflineDataGenerator(BUNDLE_PACKAGE, List.of()))
            .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldMatchTheCheckedInRuntimeFixtureSoDriftFailsTestsInsteadOfHiding() throws IOException {

        final String generated = generate(playEvent(), ticket());
        final String fixture = Files.readString(fixturePath(), StandardCharsets.UTF_8);

        // The fixture is verbatim generator output modulo the substitutions below: its package, and the repository,
        // client and DTO names flattened into the fixture's own package. Reversing them must reproduce the output.
        assertThat(generated).as("regenerate kmp-store's checked-in OfflineData.kt when the template changes")
            .isEqualTo(expandedFixture(fixture));
    }

    private static String expandedFixture(final String fixture) {

        String expanded = fixture.substring(fixture.indexOf(PACKAGE_KEYWORD))
            .replace(PACKAGE_KEYWORD + "dev.daymor.ultimanexus.kmp.store.generated", PACKAGE_KEYWORD + BUNDLE_PACKAGE);

        for (final EntityMetadata metadata: List.of(ticketMetadata(), playEventMetadata())) {

            final String entity = metadata.entitySimpleName();
            final String packageName = metadata.packageName();
            expanded = expanded
                .replace(entity + REPOSITORY_SUFFIX, packageName + ".frontend.compose." + entity + REPOSITORY_SUFFIX)
                .replace(entity + CLIENT_SUFFIX, packageName + ".client.kmp." + entity + CLIENT_SUFFIX)
                .replace(entity + "Response", KotlinTypeNames.render(DomainTypes.responseOf(metadata)));
        }
        return expanded;
    }

    private static String generate(final ComposeOfflineDataGenerator.Entry... entries) {

        return new ComposeOfflineDataGenerator(BUNDLE_PACKAGE, List.of(entries)).generate();
    }

    private static EntityMetadata ticketMetadata() {

        return OfflineBundleFixtures.metadata(OfflineBundleFixtures.TICKET, OfflineBundleFixtures.SUPPORT_PACKAGE, true,
            true);
    }

    private static EntityMetadata playEventMetadata() {

        return OfflineBundleFixtures.metadata(OfflineBundleFixtures.PLAY_EVENT, OfflineBundleFixtures.MUSIC_PACKAGE,
            false, false);
    }

    private static ComposeOfflineDataGenerator.Entry ticket() {

        final EntityMetadata metadata = ticketMetadata();

        return ComposeOfflineDataGenerator.Entry.of(OfflineBundleFixtures.TICKET, ComposeStoreGenerator.of(metadata,
            ClientCapabilities.none().withBulkSave(), ComposeStoreGenerator.Mode.SYNCED));
    }

    private static ComposeOfflineDataGenerator.Entry playEvent() {

        final EntityMetadata metadata = playEventMetadata();

        return ComposeOfflineDataGenerator.Entry.of(OfflineBundleFixtures.PLAY_EVENT, ComposeStoreGenerator.of(metadata,
            ClientCapabilities.none().withBulkSave(), ComposeStoreGenerator.Mode.QUEUE_ONLY));
    }

    private static Path fixturePath() {

        Path directory = Path.of(System.getProperty(USER_DIR_PROPERTY)).toAbsolutePath();

        while (directory != null) {

            final Path candidate = directory.resolve(FIXTURE);

            if (Files.exists(candidate)) {

                return candidate;
            }
            directory = directory.getParent();
        }
        throw new IllegalStateException(
            "The checked-in fixture was not found above " + System.getProperty(USER_DIR_PROPERTY));
    }
}
