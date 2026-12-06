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
import java.util.Set;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel.FrontendFieldModel;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.StoreFileConfigs;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the offline state holder of the multiplatform frontend —
 * the presentation logic that reads through the generated repository.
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
class ComposeOfflineGeneratorTest {

    /** The entity package. */
    private static final String PACKAGE_NAME = "com.example.shop";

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

    /** The repository call an edit submits through. */
    private static final String UPDATE_CALL = "repository.update(";

    @Test
    void shouldReadThroughTheStoreWhenTheEntityAskedForAnOfflineFrontend() {

        final String source = new ComposeStateGenerator(metadata(), view(true), StoreFileConfigs.none()).generate();

        assertThat(source).as("the store is the source of truth, so reads come from it")
            .contains("repository.observeAll()");
        assertThat(source).as("the holder must not reach the client behind the store's back").doesNotContain("client.");
    }

    @Test
    void shouldCollectTheStoreRatherThanFetchOnceSoBackgroundSyncReachesTheScreen() {

        final String source = new ComposeStateGenerator(metadata(), view(true), StoreFileConfigs.none()).generate();

        assertThat(source).as("a fetched snapshot would leave an already-composed screen stale")
            .contains("repository.observeAll().collect");
    }

    @Test
    void shouldReportSyncSeparatelyFromLoadWhenOffline() {

        final String source = new ComposeStateGenerator(metadata(), view(true), StoreFileConfigs.none()).generate();

        assertThat(source).as("the screen can have its data while its changes are still owed")
            .contains("val sync: SyncState = SyncState.Synced")
            .contains("val pending: Int = 0");
    }

    @Test
    void shouldClearTheFormOnceTheWriteIsQueuedRatherThanOnceItIsSent() {

        final String source = new ComposeStateGenerator(metadata(), view(true), StoreFileConfigs.none()).generate();

        assertThat(source).as("waiting for the server would refuse the edit while offline")
            .contains("repository.save(")
            .contains("newLocalId()");
    }

    @Test
    void shouldStillValidateTheFormAsItWillBeAfterSubmittingWhenOffline() {

        final String source = new ComposeStateGenerator(metadata(), view(true), StoreFileConfigs.none()).generate();

        assertThat(source).as("an offline holder must not lose the validation the online one has")
            .contains("it.copy(form = it.form.copy(submitted = true))");
    }

    @Test
    void shouldQueueAnUpdateForTheRecordBeingEditedInsteadOfCreatingDuplicates() {

        final String source = new ComposeStateGenerator(metadata(), view(true), StoreFileConfigs.none()).generate();

        assertThat(source).as("submitting while editing must replace, or every edit becomes a duplicate")
            .contains(UPDATE_CALL)
            .contains("val editing = current.editing")
            .contains("val editing: String? = null");
    }

    @Test
    void shouldSeedTheFormFromTheStoredRowWhenEditingBegins() {

        final String source = new ComposeStateGenerator(metadata(), view(true), StoreFileConfigs.none()).generate();

        assertThat(source).as("editing starts from what the record holds, rendered back to form text")
            .contains("public fun edit(id: String)")
            .contains("name = item.name.orEmpty()");
    }

    @Test
    void shouldHandTheDoneCallbackToSubmitSoItRunsOnlyAfterTheWriteLanded() {

        final String source = new ComposeStateGenerator(metadata(), view(true), StoreFileConfigs.none()).generate();

        assertThat(source).contains("public fun submit(onSuccess: () -> Unit = {})").contains("onSuccess()");
    }

    @Test
    void shouldHandNoRowToTheCallbackBecauseQueuedWritesHaveNoneYet() {

        final String source = new ComposeStateGenerator(metadata(), view(true), StoreFileConfigs.none()).generate();

        assertThat(source).as("the server has not made the row while the write only sits in the queue")
            .doesNotContain("val saved")
            .contains("if (!form.isValid || current.saving) {")
            .contains("saving = false)");
    }

    @Test
    void shouldNotEmitTheEditPathWhenTheEntityExposesNoUpdateOperation() {

        final String source
            = new ComposeStateGenerator(readOnlyWriteMetadata(), view(true), StoreFileConfigs.none()).generate();

        assertThat(source).as("an intent whose repository call does not exist would not compile")
            .doesNotContain(UPDATE_CALL)
            .doesNotContain("editing");
    }

    @Test
    void shouldCallTheClientDirectlyWhenTheEntityDidNotAskForAnOfflineFrontend() {

        final String source = new ComposeStateGenerator(metadata(), view(false), StoreFileConfigs.none()).generate();

        assertThat(source).as("an entity that asked for nothing must keep the frontend it had")
            .contains("client.findAll()")
            .doesNotContain("repository");
    }

    @Test
    void shouldNotImportTheStoreRuntimeWhenTheFrontendIsNotOffline() {

        final String source = new ComposeStateGenerator(metadata(), view(false), StoreFileConfigs.none()).generate();

        assertThat(source).as("an unused import does not compile under the strict build").doesNotContain("kmp.store");
    }

    @Test
    void shouldNotImportTheClientExceptionWhenTheFrontendIsOffline() {

        final String source = new ComposeStateGenerator(metadata(), view(true), StoreFileConfigs.none()).generate();

        assertThat(source).as("the repository adapts the failure, so the holder never catches it")
            .doesNotContain("KmpClientException");
    }

    private static FrontendViewModel view(final boolean offline) {

        return FrontendViewModel.of(PATH,
            List.of(FrontendFieldModel.of(NAME_FIELD, "Name", ClassName.get(String.class), false, true, true)), false,
            Set.of(FrontendViewModel.COMPOSE), offline);
    }

    private static EntityMetadata metadata() {

        return metadata(ENTITY_NAME, PACKAGE_NAME, CrudOperationSet.all());
    }

    private static
        EntityMetadata metadata(final String entityName, final String packageName, final CrudOperationSet operations) {

        return EntityMetadata.builder()
            .naming(packageName, entityName, ClassName.get(packageName, entityName),
                ClassName.get(packageName, entityName + "Entity"))
            .idTypeInfo(UUID_TYPE, UUID_TYPE)
            .propertyCatalog(List.of(
                new PropertyDescriptor(NAME_FIELD, ClassName.get(String.class), List.of(), false, false, false, null)),
                List.of())
            .api(operations, PATH)
            .persistence("company", SourceKind.RECORD, PersistenceFlags.NONE,
                new InheritanceInfo(INHERITANCE_NONE, "dtype", ""), PersistenceConfig.EMPTY)
            .build();
    }

    private static EntityMetadata readOnlyWriteMetadata() {

        return metadata(ENTITY_NAME, PACKAGE_NAME, CrudOperationSet.of("SAVE", "FIND_BY_ID", "FIND_ALL"));
    }
}
