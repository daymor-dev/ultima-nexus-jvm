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
import dev.daymor.ultimanexus.jvm.processor.common.storefile.AttachmentRole;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.StoreFileConfig;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.StoreFileConfigs;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the Compose screens of an entity carrying several attachments: one section per attachment
 * clients upload to, each named after it.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ComposeAttachmentSectionsTest {

    /** The entity package. */
    private static final String PACKAGE_NAME = "com.example.music";

    /** The entity simple name. */
    private static final String ENTITY_NAME = "Track";

    /** The entity's REST path. */
    private static final String PATH = "tracks";

    /** A named attachment beside the unnamed one. */
    private static final String RECORDING = "recording";

    /** The unnamed attachment's type. */
    private static final String PDF = "application/pdf";

    /** The recording's type. */
    private static final String AUDIO = "audio/mpeg";

    // Every uploadable attachment gets its own section: a record carrying a document and a recording shows
    // both, each named after it, while the unnamed one keeps the plain names.
    @Test
    void shouldGiveEveryUploadableAttachmentItsOwnSection() {

        final StoreFileConfigs several
            = new StoreFileConfigs(List.of(StoreFileConfig.single("", "", List.of(PDF), FileDisposition.AUTO),
                new StoreFileConfig(true, RECORDING, "", "", List.of(AUDIO), FileDisposition.AUTO)));

        final String state = new ComposeStateGenerator(metadata(), view(), several).generate();
        final String screens = new ComposeScreenGenerator(metadata(), view(), several).generate();

        assertThat(state)
            .contains("public fun loadFiles(id: String)", "public fun loadRecordingFiles(id: String)",
                "public fun attachRecordingFile(id: String, picker: FilePicker)",
                "val recordingFiles: List<KmpStoredFile> = emptyList()",
                "public val RECORDING_ACCEPTED_CONTENT_TYPES: List<String> =", "client.listRecordingFiles(id)",
                "picker.pick(RECORDING_ACCEPTED_CONTENT_TYPES)")
            .containsOnlyOnce("public companion object {");
        assertThat(screens).contains("LaunchedEffect(id) { state.loadFiles(id) }",
            "LaunchedEffect(id) { state.loadRecordingFiles(id) }", "for (file in current.recordingFiles)",
            "uiText(\"ultima-nexus.field.track.recording\", \"Recording\")", "uiText(UiText.ATTACHMENTS)");
    }

    @Test
    void shouldGiveDerivedAttachmentNoSection() {

        final StoreFileConfigs derived = new StoreFileConfigs(
            List.of(new StoreFileConfig(true, RECORDING, "", "", List.of(), FileDisposition.AUTO),
                new StoreFileConfig(true, "recordingPreview", "", "", List.of(), FileDisposition.AUTO,
                    AttachmentRole.derived(RECORDING, "com.example.Previews"))));

        assertThat(new ComposeStateGenerator(metadata(), view(), derived).generate()).contains("loadRecordingFiles")
            .doesNotContain("loadRecordingPreviewFiles");
    }

    private static EntityMetadata metadata() {

        final ClassName id = ClassName.get("java.util", "UUID");

        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY_NAME, ClassName.get(PACKAGE_NAME, ENTITY_NAME),
                ClassName.get(PACKAGE_NAME, ENTITY_NAME + "Entity"))
            .idTypeInfo(id, id)
            .propertyCatalog(List.<PropertyDescriptor>of(), List.of())
            .api(CrudOperationSet.all(), PATH)
            .persistence("track", SourceKind.RECORD, PersistenceFlags.NONE, new InheritanceInfo("NONE", "dtype", ""),
                PersistenceConfig.EMPTY)
            .build();
    }

    private static FrontendViewModel view() {

        return FrontendViewModel.of(PATH,
            List.of(FrontendFieldModel.of("title", "Title", ClassName.get(String.class), false, true, true)), false,
            Set.of(FrontendViewModel.COMPOSE), false);
    }
}
