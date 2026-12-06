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

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.FileDisposition;
import dev.daymor.ultimanexus.jvm.annotation.ImageFormat;
import dev.daymor.ultimanexus.jvm.annotation.ImageRenditions;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.AttachmentRole;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.ImageRenditionConfig;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.StoreFileConfig;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.StoreFileConfigs;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link FrontendRenditionProxyGenerator}: the frontend-only application's route serving a
 * record's picture from the remote backend, on the address its screens load.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FrontendRenditionProxyGeneratorTest {

    /** The uploaded source attachment. */
    private static final String PHOTO = "photo";

    /** The sizes the thumbnail is rendered at. */
    private static final List<Integer> SIZES = List.of(144, 512);

    @Test
    void shouldServeTheAddressTheScreensLoadThroughTheTypedClient() {

        final String proxy = generator(withPicture()).generate().toString();

        assertThat(proxy).contains("@RestController")
            .contains("@RequestMapping(\"/parcels\")")
            .contains("@GetMapping(\"/{id}/photoThumbnail/variants/{variant}\")")
            .contains("ParcelClient.PhotoThumbnailVariant.fromWireName(variant)")
            .contains(".downloadPhotoThumbnailVariant(id, chosen)")
            .contains("HttpHeaders.CACHE_CONTROL, \"no-cache, private\"")
            .contains("return ResponseEntity.notFound().build()")
            .contains("return ResponseEntity.status(HttpStatus.BAD_GATEWAY).build()")
            .doesNotContain("ResponseStatusException");
    }

    // The API answers 204 for a record without a picture; the typed client hands that over as an empty file, and the
    // page is answered 204 too instead of a 200 with no bytes.
    @Test
    void shouldAnswerNoContentWhenTheApiHeldNoPicture() {

        assertThat(generator(withPicture()).generate().toString()).contains("if (file.size() == 0)")
            .contains("return ResponseEntity.noContent().build()");
    }

    @Test
    void shouldApplyOnlyWhenAnAttachmentDeclaresRenditions() {

        final StoreFileConfig plain = new StoreFileConfig(true, PHOTO, "", "5MB", List.of(), FileDisposition.AUTO,
            new AttachmentRole(true, "", "", List.of()));

        assertThat(generator(withPicture()).applies()).isTrue();
        assertThat(generator(StoreFileConfigs.of(plain)).applies()).isFalse();
    }

    private static FrontendRenditionProxyGenerator generator(final StoreFileConfigs storeFiles) {

        return new FrontendRenditionProxyGenerator(FrontendGeneratorFixtures.metadata("CLIENT"),
            FrontendGeneratorFixtures.PROCESSOR, storeFiles, "com.example.frontend");
    }

    private static StoreFileConfigs withPicture() {

        final StoreFileConfig photo = new StoreFileConfig(true, PHOTO, "", "5MB", List.of(), FileDisposition.AUTO,
            new AttachmentRole(true, "", "", List.of()));
        final StoreFileConfig thumbnail = new StoreFileConfig(true, "photoThumbnail", "", "", List.of(),
            FileDisposition.AUTO, AttachmentRole.imageRenditions(PHOTO,
                ImageRenditionConfig.of("1:1", SIZES, ImageFormat.WEBP, ImageRenditions.DEFAULT_QUALITY)));

        return new StoreFileConfigs(List.of(photo, thumbnail));
    }
}
