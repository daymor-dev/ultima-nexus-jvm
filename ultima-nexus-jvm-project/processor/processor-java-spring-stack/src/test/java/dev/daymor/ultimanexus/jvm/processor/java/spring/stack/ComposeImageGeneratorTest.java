/*
 * Copyright (C) 2026 daymor.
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
import dev.daymor.ultimanexus.jvm.annotation.ImageFormat;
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
import dev.daymor.ultimanexus.jvm.processor.common.storefile.ImageRenditionConfig;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.ImageRenditionSet;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.StoreFileConfig;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.StoreFileConfigs;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for what an entity's picture adds to the generated multiplatform frontend: the rendition
 * loader and the send intent of the state holder, the thumbnail leading each list row, and the detail
 * screen's picture with its crop-then-upload control.
 *
 * <p>
 * These assert the rendered text; the runtime pieces the text calls — the loader, the cropper, the
 * control — are exercised by the multiplatform frontend runtime's own tests.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ComposeImageGeneratorTest {

    /** The entity package. */
    private static final String PACKAGE_NAME = "com.example.shipping";

    /** The entity simple name. */
    private static final String ENTITY_NAME = "Parcel";

    /** The REST and frontend route. */
    private static final String PATH = "parcels";

    /** The uploaded source attachment. */
    private static final String PHOTO = "photo";

    /** The picture's accepted content types. */
    private static final List<String> PHOTO_TYPES = List.of("image/png", "image/jpeg");

    /** The identifier type. */
    private static final TypeName UUID_TYPE = ClassName.get("java.util", "UUID");

    /** The small size. */
    private static final int SMALL = 144;

    /** The large size. */
    private static final int LARGE = 512;

    /** The default encoding quality. */
    private static final int QUALITY = 82;

    /** The square shape. */
    private static final String SQUARE = "1:1";

    /** The rendition loader the holder exposes. */
    private static final String LOADER = "public val images: RenditionImages = RenditionImages(IMAGE_VARIANTS)";

    /** The send intent. */
    private static final String ATTACH_IMAGE = "public fun attachImage(id: String, upload: KmpFileUpload)";

    /** The runtime composable drawing a rendition. */
    private static final String RENDITION_IMAGE = "RenditionImage(";

    /** The runtime control choosing, framing and sending a picture. */
    private static final String ATTACH_CONTROL = "ImageAttachControl(";

    /** The picker parameter the detail screen takes to upload from. */
    private static final String PICKER_PARAMETER = "picker: FilePicker? = null,";

    /** The picker handed over to the screen below. */
    private static final String PICKER_ARGUMENT = "picker = picker,";

    @Test
    void shouldLoadTheRenditionsThroughTheTypedClientWhenTheEntityHasPicture() {

        final String source = new ComposeStateGenerator(metadata(), view(false), attachments(SQUARE)).generate();

        assertThat(source).contains(LOADER)
            .contains("client.downloadPhotoThumbnailVariant(id, com.example.shipping.client.kmp.ParcelClient"
                + ".PhotoThumbnailVariant.fromWireName(variant)) { stream ->")
            .contains("RenditionVariant(144, \"144.webp\"),")
            .contains("RenditionVariant(512, \"512.webp\"),")
            .contains("import dev.daymor.ultimanexus.kmp.client.readAllBytes")
            .contains("import dev.daymor.ultimanexus.kmp.frontend.RenditionImages");
    }

    @Test
    void shouldSendTheNewPictureToTheSourceAndForgetTheHeldOneWhenAttaching() {

        final String source = new ComposeStateGenerator(metadata(), view(false), attachments(SQUARE)).generate();

        final int upload = source.indexOf("client.uploadPhotoFile(id, upload)");
        assertThat(source).contains(ATTACH_IMAGE).contains("val imageState: FileState = FileState.Idle");
        assertThat(upload).as("the picture goes to the source attachment").isNotNegative();
        assertThat(source.indexOf("images.forget(id)", upload)).as("forgotten only after the server answered")
            .isGreaterThan(upload);
    }

    @Test
    void shouldDeclareTheShapeAndTypesThePictureIsFramedAndFilteredBy() {

        final String source = new ComposeStateGenerator(metadata(), view(false), attachments(SQUARE)).generate();

        assertThat(source).contains("public val IMAGE_ASPECT: CropAspect? = CropAspect(1, 1)")
            .contains("listOf(\"image/png\", \"image/jpeg\")")
            .containsOnlyOnce("public companion object {");
    }

    @Test
    void shouldFrameNothingWhenEveryImageKeepsItsOwnShape() {

        final String source = new ComposeStateGenerator(metadata(), view(false), attachments("")).generate();

        assertThat(source).contains("public val IMAGE_ASPECT: CropAspect? = null");
    }

    @Test
    void shouldReachTheClientFromAnOfflineHolderWhenTheEntityHasPicture() {

        final String source = new ComposeStateGenerator(metadata(), view(true), attachments(SQUARE)).generate();

        assertThat(source).contains("private val client: com.example.shipping.client.kmp.ParcelClient,")
            .contains(LOADER)
            .contains("import dev.daymor.ultimanexus.kmp.client.KmpClientException");
    }

    @Test
    void shouldLeaveTheHolderWithoutPictureAsItWasWhenNoneIsDeclared() {

        final String source
            = new ComposeStateGenerator(metadata(), view(false), StoreFileConfigs.of(files())).generate();

        assertThat(source).doesNotContain("RenditionImages").doesNotContain("attachImage").doesNotContain("CropAspect");
    }

    // The source is drawn as the picture, so it gets no file section beside the other attachment's.
    @Test
    void shouldGiveThePictureSourceNoFileSectionOfItsOwn() {

        final String source = new ComposeStateGenerator(metadata(), view(false), attachments(SQUARE)).generate();

        assertThat(source).contains("public fun loadFiles(id: String)").doesNotContain("loadPhotoFiles");
    }

    @Test
    void shouldLeadEachListRowWithItsPictureWhenTheEntityHasOne() {

        final String source = new ComposeScreenGenerator(metadata(), view(false), attachments(SQUARE)).generate();

        assertThat(source).contains("leadingContent = { item.id?.let { rowId -> RenditionImage(images = state.images, "
            + "id = rowId, size = 48.dp, aspect = ParcelScreenState.IMAGE_ASPECT, contentDescription = "
            + "(item.label ?: \"\")) } },");
    }

    @Test
    void shouldShowThePictureWithItsCropThenUploadControlOnTheDetailScreen() {

        final String source = new ComposeScreenGenerator(metadata(), view(false), attachments(SQUARE)).generate();

        assertThat(source).contains("size = 240.dp")
            .contains(ATTACH_CONTROL)
            .contains("contentTypes = ParcelScreenState.IMAGE_CONTENT_TYPES")
            .contains("onUpload = { upload, _ -> state.attachImage(id, upload) }")
            .contains("if (LocalImageCodec.current == null)")
            .contains("import dev.daymor.ultimanexus.kmp.frontend.ImageAttachControl");
    }

    @Test
    void shouldDeclareThePickerAndImportFileStateWhenThePictureIsTheOnlyAttachment() {

        final String source = new ComposeScreenGenerator(metadata(), view(false), pictureOnly()).generate();

        assertThat(source).contains(PICKER_PARAMETER)
            .contains("import dev.daymor.ultimanexus.kmp.frontend.FilePicker")
            .contains("import dev.daymor.ultimanexus.kmp.frontend.FileState")
            .contains(PICKER_ARGUMENT)
            .contains("FileState.Busy");
    }

    @Test
    void shouldHandThePickerOverFromTheOwnerAndNavigationWhenThePictureIsTheOnlyAttachment() {

        final String owner = new ComposeScreenOwnerGenerator(metadata(), pictureOnly()).generate();
        final String navigation = new ComposeNavigationGenerator(metadata(), pictureOnly()).generate();

        assertThat(owner).contains(PICKER_PARAMETER).contains(PICKER_ARGUMENT);
        assertThat(navigation).contains(PICKER_PARAMETER).contains(PICKER_ARGUMENT);
    }

    @Test
    void shouldLeaveScreensWithoutPictureAsTheyWereWhenNoneIsDeclared() {

        final String source
            = new ComposeScreenGenerator(metadata(), view(false), StoreFileConfigs.of(files())).generate();

        assertThat(source).doesNotContain(RENDITION_IMAGE).doesNotContain(ATTACH_CONTROL);
    }

    private static StoreFileConfig files() {

        return StoreFileConfig.single("", "", List.of("application/pdf"), FileDisposition.AUTO);
    }

    private static StoreFileConfigs attachments(final String aspect) {

        final ImageRenditionSet images = images(aspect);

        return new StoreFileConfigs(List.of(files(), images.source(), images.renditions()));
    }

    private static StoreFileConfigs pictureOnly() {

        final ImageRenditionSet images = images(SQUARE);

        return new StoreFileConfigs(List.of(images.source(), images.renditions()));
    }

    private static ImageRenditionSet images(final String aspect) {

        final StoreFileConfig photo = new StoreFileConfig(true, PHOTO, "", "5MB", PHOTO_TYPES, FileDisposition.AUTO,
            new AttachmentRole(true, "", "", List.of()));
        final StoreFileConfig thumbnail = new StoreFileConfig(true, "photoThumbnail", "", "", List.of(),
            FileDisposition.AUTO, AttachmentRole.imageRenditions(PHOTO,
                ImageRenditionConfig.of(aspect, List.of(SMALL, LARGE), ImageFormat.WEBP, QUALITY)));

        return new ImageRenditionSet(photo, thumbnail);
    }

    private static EntityMetadata metadata() {

        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY_NAME, ClassName.get(PACKAGE_NAME, ENTITY_NAME),
                ClassName.get(PACKAGE_NAME, ENTITY_NAME + "Entity"))
            .idTypeInfo(UUID_TYPE, UUID_TYPE)
            .propertyCatalog(List.<PropertyDescriptor>of(), List.of())
            .api(CrudOperationSet.all(), PATH)
            .persistence("parcel", SourceKind.RECORD, PersistenceFlags.NONE, new InheritanceInfo("NONE", "dtype", ""),
                PersistenceConfig.EMPTY)
            .build();
    }

    private static FrontendViewModel view(final boolean offline) {

        final FrontendFieldModel label
            = FrontendFieldModel.of("label", "Label", ClassName.get(String.class), false, true, true);

        return FrontendViewModel.of(PATH, List.of(label), false, Set.of(FrontendViewModel.COMPOSE), offline);
    }
}
