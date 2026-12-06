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
import java.util.EnumSet;
import java.util.List;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.BulkOperation;
import dev.daymor.ultimanexus.jvm.annotation.BulkStrategy;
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
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkConfig;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkSafetyPolicies;
import dev.daymor.ultimanexus.jvm.processor.common.projection.ProjectionConfig;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the three offline additions on the generated side: batching creates through the client's bulk
 * create, queuing relationship links, and the write-only repository.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ComposeStoreBatchLinkQueueOnlyTest {

    /** The shop package literal. */
    private static final String SHOP_PACKAGE = "com.example.shop";

    /** The ticket literal. */
    private static final String TICKET = "Ticket";

    /** The java util literal. */
    private static final String JAVA_UTIL = "java.util";

    /** The uuid name literal. */
    private static final String UUID_NAME = "UUID";

    /** The bulk create function name. */
    private static final String SAVE_ALL = "saveAll";

    /** The batch size name. */
    private static final String BATCH_SIZE = "batchSize";

    /** The branch covering kinds nothing queues. */
    private static final String ELSE_UNIT = "else -> Unit";

    /** The service and resource name. */
    private static final String TICKETS = "tickets";

    /** The orders resource path. */
    private static final String PATH = "/tickets";

    @Test
    void shouldSendCreatesThroughTheBulkCreateOnlyWhenTheClientHasOne() {

        final String batched = generator(false, true, false);
        final String plain = generator(false, false, false);

        assertThat(batched).as("the engine is handed a batch step and told how large a batch may be")
            .contains("pushBatch = ::pushBatch,")
            .contains("batchSize = batchSize,")
            .contains("private val batchSize: Int = DEFAULT_SYNC_BATCH_SIZE,")
            .contains("val key = batchIdempotencyKey(sendable)")
            .contains("client.saveAll(bodies, sendable.map { it.id }, idempotencyKey = key)")
            .contains("result.toBatchOutcomes(sendable)")
            .contains("catch (deferred: SyncDeferred)");
        assertThat(plain).as("a client without saveAll must not be called with it")
            .doesNotContain(SAVE_ALL)
            .doesNotContain("pushBatch")
            .doesNotContain(BATCH_SIZE);
    }

    @Test
    void shouldEmitLinkAndUnlinkForEveryRelationshipTheClientLinks() {

        final String source = generator(true, false, false);

        assertThat(source).contains("public suspend fun linkLabels(id: String, targetId: String)")
            .contains("public suspend fun unlinkLabels(id: String, targetId: String)")
            .contains("PendingWriteKind.LINK, \"labels\", ids.resolveId(id), ids.resolveId(targetId)")
            .contains("PendingWriteKind.UNLINK, \"labels\"")
            .as("the push translates both ends and calls the client's own link method")
            .contains("PendingWriteKind.LINK, PendingWriteKind.UNLINK -> pushLink(write)")
            .contains("client.linkLabels(link.owner, link.target, idempotencyKey = key)")
            .contains("client.unlinkLabels(link.owner, link.target, idempotencyKey = key)");
    }

    @Test
    void shouldReportTheQueueOnlyWritesTheServerWillNeverAccept() {

        assertThat(generator(false, false, true)).contains("import kotlinx.coroutines.flow.StateFlow")
            .contains("public val rejections: StateFlow<List<SyncRejection>> = engine.rejections")
            .contains("engine.clearConflicts()");
    }

    @Test
    void shouldEmitNoLinkCodeWhenNoRelationshipIsLinked() {

        final String source = generator(false, false, false);

        assertThat(source).doesNotContain("linkWrite").doesNotContain("pushLink").doesNotContain("LinkBody");
        assertThat(source).as("the kinds nothing queues are covered so the when stays exhaustive").contains(ELSE_UNIT);
    }

    @Test
    void shouldKeepEveryKindCoveredWithoutAnElseBranchWhenEverythingIsQueued() {

        final String source = generator(true, false, false);

        assertThat(source).doesNotContain(ELSE_UNIT);
    }

    @Test
    void shouldGenerateOnlyTheQueueAndThePushWhenQueueOnly() {

        final String source = generator(true, true, true);

        assertThat(source).contains("public suspend fun save(value:")
            .contains("public fun observePendingCount(): Flow<Int>")
            .contains("public suspend fun sync(): SyncState")
            .contains("store = DiscardingEntityStore()")
            .contains("pull = { emptyList() }")
            .contains("pushBatch = ::pushBatch")
            .as("nothing is read back, kept, edited, removed or linked")
            .doesNotContain("observeAll")
            .doesNotContain("findAll")
            .doesNotContain("findById")
            .doesNotContain("EntityStore<")
            .doesNotContain("public suspend fun update(")
            .doesNotContain("public suspend fun delete(")
            .doesNotContain("linkLabels")
            .doesNotContain("pullPages")
            .doesNotContain("ProgressivePull")
            .doesNotContain("SyncConflict");
        assertThat(source).as("a restart keeps the queue only through the queue the caller supplies")
            .contains("private val queue: PendingWriteQueue = InMemoryPendingWriteQueue()");
    }

    @Test
    void shouldSendQueueOnlyCreatesOneByOneWhenTheClientHasNoBulkCreate() {

        final String source = generator(false, false, true);

        assertThat(source).contains("client.save(decodeBody(write), idempotencyKey = write.idempotencyKey)")
            .doesNotContain(SAVE_ALL)
            .doesNotContain(BATCH_SIZE);
    }

    @Test
    void shouldOfferTheBulkCreateOnTheKmpClientOnlyWhenAsked() {

        final EntityMetadata metadata = metadata(false, false);
        final KmpClientGenerator client = new KmpClientGenerator(metadata, TICKETS, "", QueryConfig.disabled(),
            ProjectionConfig.disabled(), ClientCapabilities.none());

        assertThat(client.generate()).doesNotContain(SAVE_ALL).doesNotContain("KmpBulk");
        assertThat(new KmpClientGenerator(metadata, TICKETS, "", QueryConfig.disabled(), ProjectionConfig.disabled(),
            ClientCapabilities.none().withBulkSave()).generate())
            .contains("import dev.daymor.ultimanexus.kmp.client.KmpBulkRequest")
            .contains("import dev.daymor.ultimanexus.kmp.client.KmpBulkResult")
            .contains("public suspend fun saveAll(")
            .contains("items: List<")
            .contains("clientIds: List<String>? = null,")
            .contains("idempotencyKey: String? = null,")
            .contains("headers = idempotencyKeyHeaders(idempotencyKey),")
            .contains("method = KmpHttpMethod.POST,")
            .contains("pathTemplate = \"/tickets/bulk\",")
            .contains("body = encodedBody(KmpBulkRequest(items, clientIds)),");
    }

    @Test
    void shouldOfferTheBulkCreateOnlyWhenSaveAllIsExposed() {

        final EntityMetadata metadata = metadata(false, false);
        final BulkConfig filteredOnly = new BulkConfig(EnumSet.of(BulkOperation.PATCH_FILTERED), BulkStrategy.PARTIAL,
            -1, -1, BulkSafetyPolicies.inheritAll(), true, false);

        assertThat(KmpBulkSave.offered(metadata, BulkConfig.defaults())).as("the bare annotation includes SAVE_ALL")
            .isTrue();
        assertThat(KmpBulkSave.offered(metadata, filteredOnly)).isFalse();
        assertThat(KmpBulkSave.offered(metadata, BulkConfig.disabled())).isFalse();
    }

    private static String generator(final boolean linkable, final boolean bulk, final boolean queueOnly) {

        return ComposeStoreGenerator.of(metadata(linkable, false), capabilities(bulk), mode(queueOnly)).generate();
    }

    private static ClientCapabilities capabilities(final boolean bulk) {

        if (bulk) {

            return ClientCapabilities.none().withBulkSave();
        }
        return ClientCapabilities.none();
    }

    private static ComposeStoreGenerator.Mode mode(final boolean queueOnly) {

        if (queueOnly) {

            return ComposeStoreGenerator.Mode.QUEUE_ONLY;
        }
        return ComposeStoreGenerator.Mode.SYNCED;
    }

    private static EntityMetadata metadata(final boolean linkable, final boolean versioned) {

        final List<PropertyDescriptor> properties = new ArrayList<>();

        if (linkable) {

            properties.add(labels());
        }

        return EntityMetadata.builder()
            .naming(SHOP_PACKAGE, TICKET, ClassName.get(SHOP_PACKAGE, TICKET),
                ClassName.get(SHOP_PACKAGE, TICKET + "Entity"))
            .idTypeInfo(ClassName.get(JAVA_UTIL, UUID_NAME), ClassName.get(JAVA_UTIL, UUID_NAME))
            .propertyCatalog(properties, List.of())
            .api(CrudOperationSet.all(), PATH)
            .persistence("ticket", SourceKind.RECORD, PersistenceFlags.of(versioned, false, false),
                new InheritanceInfo("NONE", "dtype", ""), PersistenceConfig.EMPTY)
            .build();
    }

    private static PropertyDescriptor labels() {

        final RelationshipDescriptor descriptor = new RelationshipDescriptor(
            new RelationshipKind(RelationshipDescriptor.Type.MANY_TO_MANY, ClassName.get(SHOP_PACKAGE, "LabelEntity"),
                ClassName.get(SHOP_PACKAGE, "Label")),
            new RelationshipMapping(false, "", TICKETS, false),
            new RelationshipPersistence(false, List.of(), "", false),
            new RelationshipCodegen(true, false, false, true, false, false, true));

        return new PropertyDescriptor("labels", TypeName.OBJECT, List.of(), false, false, false, descriptor);
    }
}
