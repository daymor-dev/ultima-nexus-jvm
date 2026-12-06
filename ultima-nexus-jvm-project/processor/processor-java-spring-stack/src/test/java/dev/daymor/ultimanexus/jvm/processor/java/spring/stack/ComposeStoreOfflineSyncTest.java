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

import com.squareup.javapoet.ClassName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the offline sync core of the generated repository: identity mapping, versions and conflicts.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ComposeStoreOfflineSyncTest {

    /** The key argument of every push call, with the closing parenthesis. */
    private static final String WRITE_KEY = "idempotencyKey = write.idempotencyKey)";

    /** The shop package literal. */
    private static final String SHOP_PACKAGE = "com.example.shop";

    /** The company literal. */
    private static final String COMPANY = "Company";

    /** The java util literal. */
    private static final String JAVA_UTIL = "java.util";

    /** The uuid name literal. */
    private static final String UUID_NAME = "UUID";

    /** The version read of an entity whose rows carry none. */
    private static final String NO_VERSION = "= { null }";

    /** The read of a version off a stored row. */
    private static final String VERSION_READ = "{ it.version?.toString() }";

    @Test
    void shouldReturnTheIdentityTheCreateWasQueuedUnderAndRememberTheOneTheServerGives() {

        final String source = generate(false, List.of());

        assertThat(source).as("a later queued write names the row by the identity save returns")
            .contains("public suspend fun save(value: ")
            .contains("id: String = newLocalId()): String {")
            .contains("ids.expect(id)")
            .contains("return id");
        assertThat(source).as("the create's answer is where the server's identity comes from")
            .contains("created?.id?.let { ids.resolve(write.id, it) }")
            .as("the response id is already a String, so converting it again is a compiler warning")
            .doesNotContain("it.toString()");
    }

    @Test
    void shouldRewriteLocalIdentitiesInQueuedBodiesAndAddressWritesByTheServersIdentity() {

        final String source = generate(false, List.of());

        assertThat(source).contains("KmpJson.decodeFromString(ids.rewrite(write.body.orEmpty()))")
            .contains("client.updateById(ids.targetOf(write.id), decodeBody(write)")
            .contains("client.deleteById(ids.targetOf(write.id)")
            .contains("private val ids: LocalIdMap = InMemoryLocalIdMap()");
    }

    @Test
    void shouldPushTheVersionAsIfMatchOnlyForVersionedEntities() {

        final String versioned = generate(true, List.of());
        final String plain = generate(false, List.of());

        assertThat(versioned).as("the version the row had when it was edited is what the server compares")
            .contains("decodeBody(write), ifMatch = write.baseVersion, " + WRITE_KEY)
            .contains("client.deleteById(ids.targetOf(write.id), ifMatch = write.baseVersion, " + WRITE_KEY)
            .contains("baseVersion = baseVersion ?: store.findById(target)?.let(versionOf)")
            .as("a versioned entity's response publishes the version, so the pulled row carries it")
            .contains(VERSION_READ);
        assertThat(plain).as("the client has no ifMatch to pass")
            .doesNotContain("ifMatch")
            .contains("private val versionOf: (")
            .contains(NO_VERSION);
    }

    @Test
    void shouldReadTheVersionFromRecordsThatDeclareOne() {

        final String source = generate(false, List
            .of(new PropertyDescriptor("version", ClassName.get(Long.class), List.of(), false, false, false, null)));

        assertThat(source).contains(VERSION_READ);
    }

    @Test
    void shouldExposeTheConflictsAndTheTwoWaysToResolveThem() {

        final String source = generate(false, List.of());

        assertThat(source).as("server wins, the device is told, and the user decides what happens to their edit")
            .contains("public val conflicts: StateFlow<List<SyncConflict<")
            .contains("public suspend fun reapply(conflict: SyncConflict<")
            .contains("public fun dismissConflict(conflict: SyncConflict<")
            .contains("versionOf = versionOf,");
    }

    @Test
    void shouldLetTheRepositoryConfigureTheRetryCeiling() {

        assertThat(generate(false, List.of())).contains("private val maxAttempts: Int = DEFAULT_SYNC_MAX_ATTEMPTS,")
            .contains("maxAttempts = maxAttempts,");
    }

    @Test
    void shouldForgetTheIdentitiesAndConflictsWithTheRest() {

        assertThat(generate(false, List.of())).contains("ids.clear()").contains("engine.clearConflicts()");
    }

    @Test
    void shouldSendTheQueuedWritesKeyWithEveryWriteTheRepositoryPushes() {

        final String source = generate(false, List.of());

        assertThat(source).as("the key minted at enqueue is the Idempotency-Key of every attempt")
            .contains("client.save(decodeBody(write), " + WRITE_KEY)
            .contains("client.updateById(ids.targetOf(write.id), decodeBody(write), " + WRITE_KEY)
            .contains("client.deleteById(ids.targetOf(write.id), " + WRITE_KEY);
    }

    @Test
    void shouldReportTheWritesTheServerWillNeverAccept() {

        final String source = generate(false, List.of());

        assertThat(source).as("a reused key drops the write, and the user decides what happens to it")
            .contains("public val rejections: StateFlow<List<SyncRejection>> = engine.rejections")
            .contains("public suspend fun retryRejected(rejection: SyncRejection)")
            .contains("public fun dismissRejection(rejection: SyncRejection)")
            .contains("import dev.daymor.ultimanexus.kmp.store.SyncRejection");
    }

    private static String generate(final boolean versioned, final List<PropertyDescriptor> properties) {

        final EntityMetadata metadata = EntityMetadata.builder()
            .naming(SHOP_PACKAGE, COMPANY, ClassName.get(SHOP_PACKAGE, COMPANY),
                ClassName.get(SHOP_PACKAGE, "CompanyEntity"))
            .idTypeInfo(ClassName.get(JAVA_UTIL, UUID_NAME), ClassName.get(JAVA_UTIL, UUID_NAME))
            .propertyCatalog(properties, List.of())
            .api(CrudOperationSet.all(), "companies")
            .persistence("company", SourceKind.RECORD, PersistenceFlags.of(versioned, false, false),
                new InheritanceInfo("NONE", "dtype", ""), PersistenceConfig.EMPTY)
            .build();

        return new ComposeStoreGenerator(metadata).generate();
    }
}
