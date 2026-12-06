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

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.kmp.KotlinTypeNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.DomainTypes;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The per-entity settings of the generated offline bundle: one options object per repository, taken by
 * {@code OfflineData.open} and handed to the repository, so a repository's link pull, retry ceiling, batch size or
 * version read can be set without building the bundle by hand.
 */
class ComposeOfflineDataOptionsTest {

    /** The package the bundle is generated into. */
    private static final String BUNDLE_PACKAGE = "com.example.frontend.compose";

    /** The import of the store runtime's link-pull type. */
    private static final String LINK_PULL_IMPORT = "import dev.daymor.ultimanexus.kmp.store.LinkPull";

    /** The import of the store runtime's default batch size. */
    private static final String BATCH_IMPORT = "import dev.daymor.ultimanexus.kmp.store.DEFAULT_SYNC_BATCH_SIZE";

    /** The retry-ceiling setting as the options class declares it. */
    private static final String ATTEMPTS_SETTING = "public val maxAttempts: Int = DEFAULT_SYNC_MAX_ATTEMPTS,";

    /** The version read of a model that carries none. */
    private static final String NO_VERSION = "null";

    /** The link-pull setting name. */
    private static final String LINK_PULL = "linkPull";

    @Test
    void shouldTakeOneOptionsObjectPerRepositoryAfterTheProgressiveSwitch() {

        final String source = generate(ticket(), playEvent());

        assertThat(source).containsSubsequence("progressive: Boolean = false,",
            "ticketOptions: TicketOfflineOptions = TicketOfflineOptions(),",
            "playEventOptions: PlayEventOfflineOptions = PlayEventOfflineOptions(),", "): OfflineData {");
    }

    @Test
    void shouldDocumentEachOptionsParameterOfOpen() {

        assertThat(generate(ticket()))
            .contains("@param ticketOptions the settings of the Ticket repository, see [TicketOfflineOptions].");
    }

    @Test
    void shouldHandEachRepositoryEverySettingItHas() {

        assertThat(generate(ticket())).containsSubsequence("versionOf = ticketOptions.versionOf,",
            "maxAttempts = ticketOptions.maxAttempts,", "linkPull = ticketOptions.linkPull,",
            "batchSize = ticketOptions.batchSize,");
    }

    @Test
    void shouldGiveTheWriteOnlyRepositoryNoVersionAndNoLinkPull() {

        assertThat(generate(playEvent())).contains("maxAttempts = playEventOptions.maxAttempts,")
            .contains("batchSize = playEventOptions.batchSize,")
            .doesNotContain("versionOf")
            .doesNotContain(LINK_PULL);
    }

    @Test
    void shouldDefaultEverySettingToWhatTheRepositoryDoesWithoutIt() {

        assertThat(generate(ticket())).contains("public class TicketOfflineOptions(")
            .contains(ATTEMPTS_SETTING)
            .contains("public val batchSize: Int = DEFAULT_SYNC_BATCH_SIZE,")
            .contains("public val linkPull: LinkPull? = null,")
            .contains("public val versionOf: ("
                + KotlinTypeNames.render(DomainTypes.responseOf(ticketMetadata()))
                + ") -> String? = { it.version?.toString() },");
    }

    @Test
    void shouldOfferOnlyTheSettingsTheRepositoryHas() {

        final ComposeOfflineDataGenerator.Entry plain = new ComposeOfflineDataGenerator.Entry("Note", "p.NoteRepo",
            "p.NoteClient", "p.NoteResponse", NO_VERSION, new ComposeOfflineDataGenerator.Shape(false, false, false));

        assertThat(generate(plain)).contains("public val versionOf: (p.NoteResponse) -> String? = { null },")
            .contains(ATTEMPTS_SETTING)
            .doesNotContain("batchSize")
            .doesNotContain("DEFAULT_SYNC_BATCH_SIZE")
            .doesNotContain(LINK_PULL)
            .doesNotContain("LinkPull");
    }

    @Test
    void shouldImportOnlyTheStoreNamesTheSettingsUse() {

        assertThat(generate(ticket())).contains(BATCH_IMPORT, LINK_PULL_IMPORT,
            "import dev.daymor.ultimanexus.kmp.store.DEFAULT_SYNC_MAX_ATTEMPTS");
        assertThat(generate(playEvent())).contains(BATCH_IMPORT).doesNotContain(LINK_PULL_IMPORT);
    }

    @Test
    void shouldNameTheOptionsParameterOfKeywordEntityWithoutQuotes() {

        final ComposeOfflineDataGenerator.Entry entry
            = new ComposeOfflineDataGenerator.Entry("Object", "p.ObjectRepo", "p.ObjectClient", "p.ObjectResponse",
                NO_VERSION, new ComposeOfflineDataGenerator.Shape(false, false, false));

        assertThat(entry.optionsParameter()).isEqualTo("objectOptions");
        assertThat(generate(entry)).contains("objectOptions: ObjectOfflineOptions = ObjectOfflineOptions(),");
    }

    private static String generate(final ComposeOfflineDataGenerator.Entry... entries) {

        return new ComposeOfflineDataGenerator(BUNDLE_PACKAGE, List.of(entries)).generate();
    }

    private static EntityMetadata ticketMetadata() {

        return OfflineBundleFixtures.metadata(OfflineBundleFixtures.TICKET, OfflineBundleFixtures.SUPPORT_PACKAGE, true,
            true);
    }

    private static ComposeOfflineDataGenerator.Entry ticket() {

        return ComposeOfflineDataGenerator.Entry.of(OfflineBundleFixtures.TICKET, ComposeStoreGenerator
            .of(ticketMetadata(), ClientCapabilities.none().withBulkSave(), ComposeStoreGenerator.Mode.SYNCED));
    }

    private static ComposeOfflineDataGenerator.Entry playEvent() {

        final EntityMetadata metadata = OfflineBundleFixtures.metadata(OfflineBundleFixtures.PLAY_EVENT,
            OfflineBundleFixtures.MUSIC_PACKAGE, false, false);

        return ComposeOfflineDataGenerator.Entry.of(OfflineBundleFixtures.PLAY_EVENT, ComposeStoreGenerator.of(metadata,
            ClientCapabilities.none().withBulkSave(), ComposeStoreGenerator.Mode.QUEUE_ONLY));
    }
}
