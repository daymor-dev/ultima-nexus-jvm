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

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import com.squareup.javapoet.JavaFile;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.ExportFormat;
import dev.daymor.ultimanexus.jvm.annotation.FileDisposition;
import dev.daymor.ultimanexus.jvm.annotation.ImageFormat;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.export.ExportConfig;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.AttachmentRole;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.ImageRenditionConfig;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.StoreFileConfig;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.StoreFileConfigs;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests that the generated Vaadin list view and htmx controller lead every row with the record's picture
 * when the entity declares image renditions, on both data bindings, and resolve every endpoint they link
 * to — renditions and downloads alike — under the API prefix.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FrontendThumbnailGeneratorTest {

    /** The Vaadin list view. */
    private static final String LIST_VIEW = "ParcelListView";

    /** The htmx controller. */
    private static final String CONTROLLER = "ParcelHtmxController";

    /** The uploaded source attachment. */
    private static final String PHOTO = "photo";

    /** The rendition set's constant, as the view declares it. */
    private static final String THUMBNAIL_CONSTANT = "UiImageRendition THUMBNAIL = UiImageRendition.thumbnail("
        + "\"photoThumbnail\", List.of(new UiImageRendition.Variant(\"144.webp\", 144), "
        + "new UiImageRendition.Variant(\"512.webp\", 512)), 1, 1)";

    /** The prefix every endpoint address is resolved under. */
    private static final String PREFIXED_PATH = "apiPrefix + \"" + FrontendGeneratorFixtures.REST_PATH;

    /** The name the API prefix is injected under. */
    private static final String PREFIX = "apiPrefix";

    /** The injected API prefix. */
    private static final String PREFIX_PARAMETER
        = "@Value(\"${ultima-nexus.web.api-prefix:/api}\") final String " + PREFIX;

    /** The statement leading every Vaadin row with its picture, up to the resource address. */
    private static final String ENABLE_THUMBNAILS = "enableThumbnails(THUMBNAIL, ";

    /** The small size. */
    private static final int SMALL = 144;

    /** The large size. */
    private static final int LARGE = 512;

    /** The default encoding quality. */
    private static final int QUALITY = 82;

    @Test
    void shouldLeadVaadinRowsWithThePictureWhenTheEntityHasImageRenditions() {

        final String list = generated(FrontendGeneratorFixtures.SERVICE, images(), ExportConfig.disabled(), LIST_VIEW);

        assertThat(list).contains(THUMBNAIL_CONSTANT)
            .contains(PREFIX_PARAMETER)
            .contains(ENABLE_THUMBNAILS + PREFIXED_PATH + "\", VaadinEntityText.entity(\"Parcel\", " + "\"Parcel\"))");
    }

    @Test
    void shouldLeadVaadinRowsWithThePictureOnTheTypedClientBindingToo() {

        final String list = generated(FrontendGeneratorFixtures.CLIENT, images(), ExportConfig.disabled(), LIST_VIEW);

        assertThat(list).contains(THUMBNAIL_CONSTANT).contains(ENABLE_THUMBNAILS + PREFIXED_PATH);
    }

    @Test
    void shouldLeadHtmxRowsWithThePictureWhenTheEntityHasImageRenditions() {

        final String controller
            = generated(FrontendGeneratorFixtures.SERVICE, images(), ExportConfig.disabled(), CONTROLLER);

        assertThat(controller).contains(THUMBNAIL_CONSTANT)
            .contains(PREFIX_PARAMETER)
            .contains("model.addAllAttributes(HtmxThumbnail.withThumbnails(HtmxViewSupport.listModel(")
            .contains("THUMBNAIL, "
                + PREFIXED_PATH
                + "\", HtmxEntityText.entity(textResolver, \"Parcel\", "
                + "\"Parcel\")))");
    }

    @Test
    void shouldLeadHtmxRowsWithThePictureOnTheTypedClientBindingToo() {

        final String controller
            = generated(FrontendGeneratorFixtures.CLIENT, images(), ExportConfig.disabled(), CONTROLLER);

        assertThat(controller).contains(THUMBNAIL_CONSTANT).contains("HtmxThumbnail.withThumbnails(");
    }

    @Test
    void shouldResolveTheVaadinDownloadsUnderTheApiPrefix() {

        final String list = generated(FrontendGeneratorFixtures.SERVICE, StoreFileConfigs.none(), csv(), LIST_VIEW);

        assertThat(list).contains(PREFIX_PARAMETER)
            .contains("enableExports(" + PREFIXED_PATH + "\", List.of(\"csv\"))");
    }

    @Test
    void shouldResolveTheHtmxDownloadsUnderTheApiPrefix() {

        final String controller
            = generated(FrontendGeneratorFixtures.SERVICE, StoreFileConfigs.none(), csv(), CONTROLLER);

        assertThat(controller).contains(PREFIX_PARAMETER).contains(PREFIXED_PATH + "/export.csv\"");
    }

    @Test
    void shouldLeaveAnEntityWithoutPictureOrDownloadAsItWas() {

        final String list
            = generated(FrontendGeneratorFixtures.SERVICE, StoreFileConfigs.none(), ExportConfig.disabled(), LIST_VIEW);
        final String controller = generated(FrontendGeneratorFixtures.SERVICE, StoreFileConfigs.none(),
            ExportConfig.disabled(), CONTROLLER);

        assertThat(list).doesNotContain("THUMBNAIL").doesNotContain(PREFIX);
        assertThat(controller).doesNotContain("HtmxThumbnail").doesNotContain(PREFIX);
    }

    private static String generated(
        final String dataAccess, final StoreFileConfigs attachments, final ExportConfig export,
        final String simpleName) {

        final EntityMetadata metadata = FrontendGeneratorFixtures.metadata(dataAccess);
        final List<JavaFile> sink = new ArrayList<>();
        new FrontendViewGenerator(metadata, FrontendGeneratorFixtures.PROCESSOR,
            metadata.adapterPlan().frontendDirective(), Set.of(), export, FrontendViewGenerator.LiveConfig.disabled(),
            attachments).appendTo(sink);

        return sink.stream()
            .filter(file -> file.typeSpec.name.equals(simpleName))
            .findFirst()
            .orElseThrow(() -> new AssertionError("no generated " + simpleName))
            .toString();
    }

    private static StoreFileConfigs images() {

        final StoreFileConfig photo = new StoreFileConfig(true, PHOTO, "", "5MB", List.of("image/png", "image/jpeg"),
            FileDisposition.AUTO, new AttachmentRole(true, "", "", List.of()));
        final StoreFileConfig thumbnail = new StoreFileConfig(true, "photoThumbnail", "", "", List.of(),
            FileDisposition.AUTO, AttachmentRole.imageRenditions(PHOTO,
                ImageRenditionConfig.of("1:1", List.of(SMALL, LARGE), ImageFormat.WEBP, QUALITY)));

        return new StoreFileConfigs(List.of(photo, thumbnail));
    }

    private static ExportConfig csv() {

        return new ExportConfig(true, EnumSet.of(ExportFormat.CSV), List.of(), "", -1);
    }
}
