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

package dev.daymor.ultimanexus.jvm.processor.common.storefile;

import java.util.List;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.FileDisposition;
import dev.daymor.ultimanexus.jvm.annotation.ImageFormat;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies which attachment a caller uploading made-up content is handed: the first one storing what it
 * is sent, never one whose uploads an inspector or a derivation reads and would refuse.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class StoreFileConfigsSelectionTest {

    /** The attachment a picture is uploaded to. */
    private static final String PHOTO_NAME = "photo";

    /** The attachment storing what it is sent. */
    private static final String FLOOR_PLAN = "floorPlan";

    /** The rendition sizes. */
    private static final List<Integer> SIZES = List.of(96, 192);

    /** The default encoding quality. */
    private static final int QUALITY = 82;

    @Test
    void shouldSkipTheSourceOfDerivedFilesWhenAnotherAttachmentStoresWhatItIsSent() {

        final StoreFileConfigs attachments = new StoreFileConfigs(List.of(photo(), thumbnail(), floorPlan()));

        assertThat(attachments.firstUnexamined().name()).isEqualTo(FLOOR_PLAN);
    }

    @Test
    void shouldHandNothingWhenEveryUploadableAttachmentIsExamined() {

        final StoreFileConfigs attachments = new StoreFileConfigs(List.of(photo(), thumbnail()));

        assertThat(attachments.firstUnexamined().enabled()).isFalse();
    }

    private static StoreFileConfig photo() {

        return new StoreFileConfig(true, PHOTO_NAME, "", "5MB", List.of("image/png"), FileDisposition.AUTO,
            new AttachmentRole(true, "", "", List.of()));
    }

    private static StoreFileConfig thumbnail() {

        return new StoreFileConfig(true, "photoThumbnail", "", "", List.of(), FileDisposition.AUTO, AttachmentRole
            .imageRenditions(PHOTO_NAME, ImageRenditionConfig.of("4:3", SIZES, ImageFormat.WEBP, QUALITY)));
    }

    private static StoreFileConfig floorPlan() {

        return new StoreFileConfig(true, FLOOR_PLAN, "", "10MB", List.of("application/pdf"), FileDisposition.AUTO);
    }
}
