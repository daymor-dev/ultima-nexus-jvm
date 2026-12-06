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
import java.util.ArrayList;
import java.util.List;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipCodegen;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipKind;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipMapping;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipPersistence;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.kmp.KotlinTypeNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.DomainTypes;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the generated offline repository — the local-first half of
 * the multiplatform frontend.
 *
 * <p>
 * These assert the rendered text. That the rendered text also compiles and
 * behaves is proven separately, by the checked-in copy of real output the
 * multiplatform store runtime compiles and runs.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ComposeStoreGeneratorTest {

    /** The entity package. */
    private static final String PACKAGE_NAME = "com.example.shop";

    /** The ticket literal. */
    private static final String TICKET = "Ticket";

    /** The support package literal. */
    private static final String SUPPORT_PACKAGE = "com.example.support";

    /** The play event literal. */
    private static final String PLAY_EVENT = "PlayEvent";

    /** The music package literal. */
    private static final String MUSIC_PACKAGE = "com.example.music";

    /** The client name suffix. */
    private static final String CLIENT = "Client";

    /** The entity simple name. */
    private static final String ENTITY_NAME = "Company";

    /** The REST and frontend route. */
    private static final String PATH = "companies";

    /** The entity's id type. */
    private static final TypeName UUID_TYPE = ClassName.get("java.util", "UUID");

    /** The no-inheritance strategy name. */
    private static final String INHERITANCE_NONE = "NONE";

    /** The name field. */
    private static final String NAME_FIELD = "name";

    /** The Kotlin package-declaration prefix the drift comparison rewrites. */
    private static final String PACKAGE_PREFIX = "package ";

    /** The system property naming the test's working directory. */
    private static final String USER_DIR_PROPERTY = "user.dir";

    @Test
    void shouldQueueTheCreateAndStoreOnlyTheRowTheServerAnswered() {

        final String source = new ComposeStoreGenerator(metadata()).generate();

        assertThat(source).as("the request cannot carry what the server owns, so only the server's row is stored")
            .contains("kind = PendingWriteKind.SAVE")
            .contains("created?.let { store.put(it) }")
            .doesNotContain("store.put(value");
    }

    @Test
    void shouldApplyTheDeleteLocallyAtOnceBecauseItNeedsNothingFromTheServer() {

        final String source = new ComposeStoreGenerator(metadata()).generate();

        assertThat(source).contains("store.removeById(target)").contains("PendingWriteKind.DELETE");
    }

    @Test
    void shouldAdaptTheTransportFailureKeepingItsMessageAndItsCause() {

        final String source = new ComposeStoreGenerator(metadata()).generate();

        assertThat(source).as("the message is for the screen; the cause keeps the stack trace for a log")
            .contains("catch (failure: KmpClientException)")
            .contains("throw SyncInterruption(failure.message, failure)");
    }

    @Test
    void shouldEnqueueAnUpdateSoTheEnginesUpdateBranchIsReachable() {

        final String source = new ComposeStoreGenerator(metadata()).generate();

        assertThat(source).as("a push branch nothing enqueues is a dead capability wearing tests")
            .contains("kind = PendingWriteKind.UPDATE")
            .contains("public suspend fun update(value:");
    }

    @Test
    void shouldNotEmitUpdateOrDeleteWhenTheEntityDoesNotExposeThem() {

        final String source = new ComposeStoreGenerator(
            metadata(ENTITY_NAME, PACKAGE_NAME, CrudOperationSet.of("SAVE", "FIND_BY_ID", "FIND_ALL"), false, false))
            .generate();

        assertThat(source).as("the generated client then has no updateById or deleteById to call")
            .doesNotContain("public suspend fun update(")
            .doesNotContain("public suspend fun delete(")
            .doesNotContain("client.updateById")
            .doesNotContain("client.deleteById")
            .contains("else -> Unit");
    }

    @Test
    void shouldKeyTheStoreByIdentityAndDropIdLessRowsFromThePull() {

        final String source = new ComposeStoreGenerator(metadata()).generate();

        assertThat(source).as("id.toString() turns a null id into the literal key \"null\"")
            .contains("InMemoryEntityStore { it.id.orEmpty() }")
            .doesNotContain("it.id.toString()");
        assertThat(source).as("an id-less row has no key and would collapse onto one entry")
            .contains("row.id?.let { id -> seen.add(id) } == true");
    }

    @Test
    void shouldPullEveryPageBeforeReplacingTheStore() {

        final String source = new ComposeStoreGenerator(metadata()).generate();

        assertThat(source).as("a bare findAll() stores only the server's first page")
            .contains("client.findAll(page = page, size = PAGE_SIZE)")
            .doesNotContain("client.findAll()")
            .contains("if (fresh.isEmpty())")
            .contains("const val MAX_PAGES");
    }

    @Test
    void shouldOfferAnOptInProgressivePullThatLeavesTheDefaultAllAtOnce() {

        final String source = new ComposeStoreGenerator(metadata()).generate();

        assertThat(source).as("progressive pulling is opt-in and off by default")
            .contains("private val progressive: Boolean = false")
            .contains("progressive = if (progressive) ProgressivePull({ it.id.orEmpty() }, ::pullPages) else null")
            .contains("pull = ::pull,");
        assertThat(source).as("the engine reports progress and the repository forwards it")
            .contains("public val progress: StateFlow<SyncProgress> = engine.progress")
            .contains("import dev.daymor.ultimanexus.kmp.store.ProgressivePull")
            .contains("import dev.daymor.ultimanexus.kmp.store.SyncProgress")
            .contains("import kotlinx.coroutines.flow.StateFlow");
    }

    @Test
    void shouldHandEachPageOverAsItArrivesAndShareTheLoopWithTheAllAtOncePull() {

        final String source = new ComposeStoreGenerator(metadata()).generate();

        assertThat(source).as("one paging loop serves both pulls so their end conditions cannot drift")
            .contains("private suspend fun pullPages(emit: suspend (List<")
            .contains("emit(fresh)")
            .contains("pullPages { page -> rows.addAll(page) }")
            .containsOnlyOnce("client.findAll(page = page");
    }

    @Test
    void shouldExposeTheStuckChangeDecisionsRatherThanDecidingThem() {

        final String source = new ComposeStoreGenerator(metadata()).generate();

        assertThat(source).contains("public suspend fun discardStuck()").contains("public suspend fun retryStuck()");
    }

    @Test
    void shouldDefaultToTheInMemoryStoreAndNameNoDatabaseEngine() {

        final String source = new ComposeStoreGenerator(metadata()).generate();

        assertThat(source).as("binding a vendor here would put its target matrix in generated code")
            .doesNotContain("sqldelight")
            .doesNotContain("app.cash");
        assertThat(source).contains("InMemoryEntityStore").contains("InMemoryPendingWriteQueue");
    }

    @Test
    void shouldDropTheRowsAndTheQueuedChangesTogetherWhenForgettingLocalData() {

        final String source = new ComposeStoreGenerator(metadata()).generate();

        assertThat(source).as("dropping either alone leaves the device holding someone else's data")
            .contains("public suspend fun forgetLocalData()")
            .contains("queue.clear()")
            .contains("store.clear()");
    }

    @Test
    void shouldNameTheEntityOnEveryQueuedChangeSoOneQueueCanServeMany() {

        final String source = new ComposeStoreGenerator(metadata()).generate();

        assertThat(source).contains("entity = \"" + ENTITY_NAME + '"');
    }

    @Test
    void shouldMatchTheCheckedInRuntimeFixtureSoDriftFailsTestsInsteadOfHiding() throws IOException {

        final EntityMetadata ticket = metadata(TICKET, SUPPORT_PACKAGE, CrudOperationSet.all(), true, true);

        assertThat(fixtureOf(TICKET, SUPPORT_PACKAGE, ticket,
            ComposeStoreGenerator.of(ticket, ClientCapabilities.none().withBulkSave(),
                ComposeStoreGenerator.Mode.SYNCED)))
            .as("regenerate kmp-store's checked-in TicketOfflineRepository.kt when the template changes")
            .isEqualTo(ComposeStoreGenerator
                .of(ticket, ClientCapabilities.none().withBulkSave(), ComposeStoreGenerator.Mode.SYNCED)
                .generate());
    }

    @Test
    void shouldMatchTheCheckedInQueueOnlyFixtureSoDriftFailsTestsInsteadOfHiding() throws IOException {

        final EntityMetadata playEvent = metadata(PLAY_EVENT, MUSIC_PACKAGE, CrudOperationSet.all(), false, false);
        final ComposeStoreGenerator generator = ComposeStoreGenerator.of(playEvent,
            ClientCapabilities.none().withBulkSave(), ComposeStoreGenerator.Mode.QUEUE_ONLY);

        assertThat(fixtureOf(PLAY_EVENT, MUSIC_PACKAGE, playEvent, generator))
            .as("regenerate kmp-store's checked-in PlayEventOfflineRepository.kt when the template changes")
            .isEqualTo(generator.generate());
    }

    // The fixture is verbatim generator output modulo three documented substitutions: its package, and the
    // client and DTO type names flattened into the fixture's own package. Applying the substitutions in
    // reverse must reproduce the generator's output exactly -- anything else means the fixture drifted from
    // the template and no longer proves it.
    private static String fixtureOf(
        final String entity, final String packageName, final EntityMetadata metadata,
        final ComposeStoreGenerator generator)
        throws IOException {

        final String fixture = Files.readString(fixturePath(entity), StandardCharsets.UTF_8);

        return fixture.substring(fixture.indexOf(PACKAGE_PREFIX))
            .replace("package dev.daymor.ultimanexus.kmp.store.generated", PACKAGE_PREFIX + generator.packageName())
            .replace(entity + CLIENT, packageName + ".client.kmp." + entity + CLIENT)
            .replace(entity + "Response", KotlinTypeNames.render(DomainTypes.responseOf(metadata)))
            .replace(entity + "Request", KotlinTypeNames.render(DomainTypes.requestOf(metadata)));
    }

    private static Path fixturePath(final String entity) {

        Path directory = Path.of(System.getProperty(USER_DIR_PROPERTY)).toAbsolutePath();

        while (directory != null) {

            final Path candidate = directory.resolve("kmp/kmp-store/src/commonTest/kotlin/dev/daymor/ultimanexus"
                + "/kmp/store/generated/"
                + entity
                + "OfflineRepository.kt");

            if (Files.exists(candidate)) {

                return candidate;
            }
            directory = directory.getParent();
        }
        throw new IllegalStateException(
            "The checked-in fixture was not found above " + System.getProperty(USER_DIR_PROPERTY));
    }

    private static EntityMetadata metadata() {

        return metadata(ENTITY_NAME, PACKAGE_NAME, CrudOperationSet.all(), false, false);
    }

    private static EntityMetadata metadata(
        final String entityName, final String packageName, final CrudOperationSet operations, final boolean versioned,
        final boolean linkable) {

        // A versioned fixture entity declares its version, the way a record whose version travels does.
        final List<PropertyDescriptor> properties = new ArrayList<>();
        properties
            .add(new PropertyDescriptor(NAME_FIELD, ClassName.get(String.class), List.of(), false, false, false, null));

        if (versioned) {

            properties.add(
                new PropertyDescriptor("version", ClassName.get(Long.class), List.of(), false, false, false, null));
        }

        if (linkable) {

            properties.add(labels(packageName));
        }

        return EntityMetadata.builder()
            .naming(packageName, entityName, ClassName.get(packageName, entityName),
                ClassName.get(packageName, entityName + "Entity"))
            .idTypeInfo(UUID_TYPE, UUID_TYPE)
            .propertyCatalog(properties, List.of())
            .api(operations, PATH)
            .persistence("company", SourceKind.RECORD, PersistenceFlags.of(versioned, false, false),
                new InheritanceInfo(INHERITANCE_NONE, "dtype", ""), PersistenceConfig.EMPTY)
            .build();
    }

    // A to-many relationship the client links, the way a ticket's labels are.
    private static PropertyDescriptor labels(final String packageName) {

        final RelationshipDescriptor descriptor = new RelationshipDescriptor(
            new RelationshipKind(RelationshipDescriptor.Type.MANY_TO_MANY, ClassName.get(packageName, "LabelEntity"),
                ClassName.get(packageName, "Label")),
            new RelationshipMapping(false, "", "tickets", false),
            new RelationshipPersistence(false, List.of(), "", false),
            new RelationshipCodegen(true, false, false, true, false, false, true));

        return new PropertyDescriptor("labels", TypeName.OBJECT, List.of(), false, false, false, descriptor);
    }
}
