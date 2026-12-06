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

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the overlay of queued writes and the readable links in the generated offline repository.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ComposeStoreOverlayTest {

    /** The package of the ticket entity. */
    private static final String SUPPORT_PACKAGE = "com.example.support";

    /** The package of the play event entity. */
    private static final String MUSIC_PACKAGE = "com.example.music";

    /** The identifier type of the fixture entities. */
    private static final TypeName UUID_TYPE = ClassName.get("java.util", "UUID");

    /** The statement dropping the stored links. */
    private static final String LINKS_CLEAR = "links.clear()";

    @Test
    void shouldShowQueuedWritesOverTheStoredRows() {

        final String source = new ComposeStoreGenerator(company()).generate();

        assertThat(source).as("a create made offline is a row at once, with nothing written to the store")
            .contains("combine(store.observeAll(), queue.observePending())")
            .contains("overlay.overlay(store.findAll(), queue.pending(), resolvedIds())")
            .contains("PendingOverlay<")
            .contains("public fun observeUnsyncedIds()")
            .contains("public fun observeRefusedIds()")
            .contains("KmpJson.decodeFromJsonElement<");
    }

    @Test
    void shouldKeepServerAnswerToCreateInTheStore() {

        final String source = new ComposeStoreGenerator(company()).generate();

        assertThat(source).contains("created?.let { store.put(it) }");
    }

    @Test
    void shouldReadAndPullTheLinksOfEveryLinkedRelationship() {

        final EntityMetadata ticket = metadata("Ticket", SUPPORT_PACKAGE, CrudOperationSet.all(), true, true);

        final String source = new ComposeStoreGenerator(ticket).generate();

        assertThat(source).as("links are stored, pulled with the rows, and read with the queued links laid over")
            .contains("private val links: LinkStore = InMemoryLinkStore(),")
            .contains("private val linkPull: LinkPull? = null,")
            .contains("afterPull = ::pullLinks,")
            .contains("combine(links.observeAll(\"labels\"), queue.observePending())")
            .contains("public fun observeRowsLinkedToLabels(targetId: String)")
            .contains("client.findLabels(owner, page = page, size = PAGE_SIZE)")
            .contains("links.add(link.relation, link.owner, link.target)")
            .contains(LINKS_CLEAR);
    }

    @Test
    void shouldEmitNoLinkReadsForAnEntityWithoutLinkableRelationships() {

        final String source = new ComposeStoreGenerator(company()).generate();

        assertThat(source).doesNotContain("LinkStore").doesNotContain("pullLinks").doesNotContain(LINKS_CLEAR);
    }

    @Test
    void shouldKeepTheQueueOnlyRepositoryFreeOfTheOverlay() {

        final EntityMetadata playEvent = metadata("PlayEvent", MUSIC_PACKAGE, CrudOperationSet.all(), false, false);

        final String source
            = ComposeStoreGenerator.of(playEvent, ClientCapabilities.none(), ComposeStoreGenerator.Mode.QUEUE_ONLY)
                .generate();

        assertThat(source).doesNotContain("PendingOverlay").doesNotContain("observePending()");
    }

    private static EntityMetadata company() {

        return metadata("Company", "com.example.shop", CrudOperationSet.all(), false, false);
    }

    private static EntityMetadata metadata(
        final String entityName, final String packageName, final CrudOperationSet operations, final boolean versioned,
        final boolean linkable) {

        // A versioned fixture entity declares its version, the way a record whose version travels does.
        final List<PropertyDescriptor> properties = new ArrayList<>();
        properties
            .add(new PropertyDescriptor("name", ClassName.get(String.class), List.of(), false, false, false, null));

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
            .api(operations, "companies")
            .persistence("company", SourceKind.RECORD, PersistenceFlags.of(versioned, false, false),
                new InheritanceInfo("NONE", "dtype", ""), PersistenceConfig.EMPTY)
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
