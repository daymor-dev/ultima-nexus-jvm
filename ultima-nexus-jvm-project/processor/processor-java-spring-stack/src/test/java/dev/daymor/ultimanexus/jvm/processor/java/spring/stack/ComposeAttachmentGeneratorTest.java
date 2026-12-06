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

import dev.daymor.ultimanexus.jvm.annotation.FileDisposition;
import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel.FrontendFieldModel;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.StoreFileConfig;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.StoreFileConfigs;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the attachment half of the generated multiplatform frontend.
 *
 * <p>
 * These assert the rendered text. That the rendered text also compiles and
 * behaves is proven separately, by the checked-in copy of real output the
 * multiplatform frontend runtime compiles and runs.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ComposeAttachmentGeneratorTest {

    /** The entity package. */
    private static final String PACKAGE_NAME = "com.example.music";

    /** The entity simple name. */
    private static final String ENTITY_NAME = "Track";

    /** The REST and frontend route. */
    private static final String PATH = "tracks";

    /** The no-inheritance strategy name. */
    private static final String INHERITANCE_NONE = "NONE";

    /** The identifier type. */
    private static final TypeName UUID_TYPE = ClassName.get("java.util", "UUID");

    /** The single editable field. */
    private static final String TITLE_FIELD = "title";

    /** The attachment-listing intent. */
    private static final String LOAD_FILES = "loadFiles";

    /** The upload intent. */
    private static final String ATTACH_FILE = "attachFile";

    /** The picker's Kotlin type, named by both halves of the generated frontend. */
    private static final String FILE_PICKER_TYPE = "FilePicker";

    /** The picker parameter as the detail screens declare it. */
    private static final String PICKER_PARAMETER = "picker: " + FILE_PICKER_TYPE + "? = null";

    /** The open-attachment callback as the detail screens declare it. */
    private static final String ON_OPEN_FILE_PARAMETER = "onOpenFile: (KmpStoredFile) -> Unit = {}";

    /** The accepted-content-type constant. */
    private static final String ACCEPTED_TYPES = "ACCEPTED_CONTENT_TYPES";

    /** The Kotlin function-declaration prefix the intents are asserted by. */
    private static final String PUBLIC_FUN = "public fun ";

    /** The busy-state assignment, asserted for its position relative to the picker call. */
    private static final String BUSY_ASSIGNMENT = "fileState = FileState.Busy";

    /** The owner-id argument list the listing intents are called with. */
    private static final String ID_ARGUMENT = "(id)";

    /** The multiplatform stored-file import both halves carry. */
    private static final String STORED_FILE_IMPORT = "import dev.daymor.ultimanexus.kmp.client.KmpStoredFile";

    /** The picker import both halves carry. */
    private static final String PICKER_IMPORT = "import dev.daymor.ultimanexus.kmp.frontend.FilePicker";

    /** The file-state import both halves carry. */
    private static final String FILE_STATE_IMPORT = "import dev.daymor.ultimanexus.kmp.frontend.FileState";

    @Test
    void shouldEmitTheAttachmentIntentsWhenTheEntityStoresFiles() {

        final String source = new ComposeStateGenerator(metadata(), view(), storing()).generate();

        assertThat(source).contains(PUBLIC_FUN + LOAD_FILES + "(id: String)")
            .contains(PUBLIC_FUN + ATTACH_FILE + "(id: String, picker: FilePicker)")
            .contains("public fun removeFile(id: String, fileId: String)")
            .contains("val files: List<KmpStoredFile> = emptyList()")
            .contains("val fileState: FileState = FileState.Idle");
    }

    @Test
    void shouldPickBeforeReportingBusySoDismissingLeavesNoSpinner() {

        final String source = new ComposeStateGenerator(metadata(), view(), storing()).generate();

        final int picked = source.indexOf("picker.pick(" + ACCEPTED_TYPES + ")");
        final int busy = source.indexOf(BUSY_ASSIGNMENT, picked);
        assertThat(picked).as("the picker call is emitted").isNotNegative();
        assertThat(source.substring(0, picked)).as("nothing sets Busy before the chooser returns")
            .doesNotContain(BUSY_ASSIGNMENT);
        assertThat(busy).as("Busy is reported after a file was actually chosen").isGreaterThan(picked);
    }

    @Test
    void shouldRereadTheListingAfterWritingRatherThanAssumingItLanded() {

        final String source = new ComposeStateGenerator(metadata(), view(), storing()).generate();

        final int upload = source.indexOf("client.uploadFile(id, chosen)");
        final int remove = source.indexOf("client.deleteFile(id, fileId)");
        assertThat(source.indexOf(LOAD_FILES + ID_ARGUMENT, upload)).as("an upload re-reads the listing")
            .isGreaterThan(upload);
        assertThat(source.indexOf(LOAD_FILES + ID_ARGUMENT, remove)).as("a removal re-reads the listing")
            .isGreaterThan(remove);
    }

    @Test
    void shouldCarryTheAcceptedContentTypesAsKotlinLiterals() {

        final String source = new ComposeStateGenerator(metadata(), view(), storing()).generate();

        assertThat(source).contains("public val " + ACCEPTED_TYPES + ": List<String>")
            .contains("listOf(\"audio/mpeg\", \"image/jpeg\")");
    }

    @Test
    void shouldOfferAnEmptyAcceptedTypeListWhenTheEntityAcceptsAnyType() {

        final String source = new ComposeStateGenerator(metadata(), view(),
            StoreFileConfigs.of(StoreFileConfig.single("", "", List.of(), FileDisposition.AUTO))).generate();

        assertThat(source).as("an entity accepting anything offers the picker no filter").contains("listOf()");
    }

    @Test
    void shouldEmitNoAttachmentCodeWhenTheEntityStoresNoFiles() {

        final String state = new ComposeStateGenerator(metadata(), view(), StoreFileConfigs.none()).generate();
        final String screens = new ComposeScreenGenerator(metadata(), view(), StoreFileConfigs.none()).generate();

        assertThat(state).doesNotContain(LOAD_FILES)
            .doesNotContain(ATTACH_FILE)
            .doesNotContain("FileState")
            .doesNotContain("KmpStoredFile")
            .doesNotContain(ACCEPTED_TYPES);
        assertThat(screens).doesNotContain("UiText.ATTACHMENTS")
            .doesNotContain(FILE_PICKER_TYPE)
            .doesNotContain("affordance");
    }

    @Test
    void shouldRenderTheAttachmentSectionOnTheDetailScreen() {

        final String source = new ComposeScreenGenerator(metadata(), view(), storing()).generate();

        assertThat(source).contains("text = uiText(UiText.ATTACHMENTS)")
            .contains(PICKER_PARAMETER)
            .contains(ON_OPEN_FILE_PARAMETER)
            .contains("LaunchedEffect(id) { state." + LOAD_FILES + "(id) }")
            .contains("state." + ATTACH_FILE + "(id, picker)")
            .contains("state.removeFile(id, file.id)");
    }

    // Hiding the attach control on a platform with no picker left the section heading and any
    // "file required" state in place with nothing able to satisfy them, and told a screen reader
    // nothing at all. The branch must say why instead of rendering nothing.
    @Test
    void shouldSayWhyWhenThePlatformSuppliesNoPicker() {

        final String source = new ComposeScreenGenerator(metadata(), view(), storing()).generate();

        final int guard = source.indexOf("if (picker != null)");
        final int explanation = source.indexOf("uiText(UiText.ATTACHMENTS_UNSUPPORTED)");

        assertThat(guard).as("the picker is still guarded").isNotNegative();
        assertThat(explanation).as("the unsupported case is explained").isGreaterThan(guard);
        assertThat(source).contains("} else {");
    }

    @Test
    void shouldChooseTheAffordanceFromTheContentTypeNotTheFilename() {

        final String source = new ComposeScreenGenerator(metadata(), view(), storing()).generate();

        assertThat(source).contains("private fun affordance(contentType: String)")
            .contains("contentType.startsWith(\"audio/\") || contentType.startsWith(\"video/\") -> UiText.PLAY")
            .contains("contentType.startsWith(\"image/\") -> UiText.VIEW")
            .contains("else -> UiText.DOWNLOAD");
        assertThat(source).as("every word an attachment row offers must be translatable")
            .doesNotContain("-> \"Play\"")
            .doesNotContain("-> \"View\"")
            .doesNotContain("-> \"Download\"");
        assertThat(source).as("the affordance must not be decided from the filename's extension")
            .doesNotContain("filename.endsWith");
    }

    @Test
    void shouldImportTheAttachmentRuntimeTypesOnBothHalves() {

        final String state = new ComposeStateGenerator(metadata(), view(), storing()).generate();
        final String screens = new ComposeScreenGenerator(metadata(), view(), storing()).generate();

        assertThat(state).contains(STORED_FILE_IMPORT).contains(PICKER_IMPORT).contains(FILE_STATE_IMPORT);
        assertThat(screens).contains(STORED_FILE_IMPORT).contains(PICKER_IMPORT).contains(FILE_STATE_IMPORT);
    }

    @Test
    void shouldTakeTheClientAlongsideTheRepositoryWhenAnOfflineEntityStoresFiles() {

        final String source = new ComposeStateGenerator(metadata(), offlineView(), storing()).generate();

        assertThat(source).as("attachments travel through the client even offline: a store holds rows, not bytes")
            .contains("private val repository: Track" + ComposeStoreGenerator.REPOSITORY_SUFFIX)
            .contains("private val client: com.example.music.client.kmp.TrackClient")
            .contains("import dev.daymor.ultimanexus.kmp.client.KmpClientException");
    }

    @Test
    void shouldNotTakeTheClientTwiceWhenAnOnlineEntityStoresFiles() {

        final String source = new ComposeStateGenerator(metadata(), view(), storing()).generate();

        assertThat(source.split("private val client:", -1)).as("the online holder declares its client exactly once")
            .hasSize(2);
    }

    // An entity whose first attachment is named has no listFiles: calling the plain names made the
    // generated screen state call client methods that do not exist.
    @Test
    void shouldCallTheNamedAttachmentMethodsWhenTheAttachmentIsNamed() {

        final StoreFileConfig artwork = new StoreFileConfig(true, "artwork", "", "", List.of(), FileDisposition.AUTO);

        final String source = new ComposeStateGenerator(metadata(), view(), StoreFileConfigs.of(artwork)).generate();

        assertThat(source)
            .contains("client.listArtworkFiles(id)", "client.uploadArtworkFile(id, chosen)",
                "client.deleteArtworkFile(id, fileId)")
            .doesNotContain("client.listFiles(", "client.uploadFile(");
    }

    private static StoreFileConfigs storing() {

        return StoreFileConfigs
            .of(StoreFileConfig.single("", "", List.of("audio/mpeg", "image/jpeg"), FileDisposition.AUTO));
    }

    private static EntityMetadata metadata() {

        return entityWith(CrudOperationSet.all());
    }

    private static EntityMetadata entityWith(final CrudOperationSet operations) {

        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY_NAME, ClassName.get(PACKAGE_NAME, ENTITY_NAME),
                ClassName.get(PACKAGE_NAME, ENTITY_NAME + "Entity"))
            .idTypeInfo(UUID_TYPE, UUID_TYPE)
            .propertyCatalog(List.<PropertyDescriptor>of(), List.of())
            .api(operations, PATH)
            .persistence("track", SourceKind.RECORD, PersistenceFlags.NONE,
                new InheritanceInfo(INHERITANCE_NONE, "dtype", ""), PersistenceConfig.EMPTY)
            .build();
    }

    private static FrontendViewModel view() {

        return frontendView(false);
    }

    private static FrontendViewModel offlineView() {

        return frontendView(true);
    }

    private static FrontendViewModel frontendView(final boolean offline) {

        return FrontendViewModel.of(PATH, List.of(titleField(true)), false, Set.of(FrontendViewModel.COMPOSE), offline);
    }

    private static FrontendFieldModel titleField(final boolean editable) {

        return FrontendFieldModel.of(TITLE_FIELD, "Title", ClassName.get(String.class), false, true, editable);
    }
}
