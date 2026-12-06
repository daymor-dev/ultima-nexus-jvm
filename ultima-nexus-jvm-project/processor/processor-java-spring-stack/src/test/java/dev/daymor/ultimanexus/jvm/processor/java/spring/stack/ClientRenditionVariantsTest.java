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

import dev.daymor.ultimanexus.jvm.annotation.FileDisposition;
import dev.daymor.ultimanexus.jvm.annotation.ImageFormat;
import dev.daymor.ultimanexus.jvm.annotation.ImageRenditions;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.AttachmentRole;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.ImageRenditionConfig;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.StoreFileConfig;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.StoreFileConfigs;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ClientRenditionVariants}: the variant enum both generated clients nest for an
 * {@code @ImageRenditions} attachment, and none for an attachment whose variants are named at runtime.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ClientRenditionVariantsTest {

    /** The uploaded source attachment. */
    private static final String PHOTO = "photo";

    /** The sizes the thumbnail is rendered at. */
    private static final List<Integer> SIZES = List.of(144, 512);

    @Test
    void shouldNameOneConstantPerSizeWithItsWireName() {

        assertThat(thumbnail().constants()).containsExactly(
            new ClientRenditionVariants.Constant("SIZE_144", "144.webp"),
            new ClientRenditionVariants.Constant("SIZE_512", "512.webp"));
        assertThat(thumbnail().parameterType()).isEqualTo(ClassName.get("", "PhotoThumbnailVariant"));
    }

    @Test
    void shouldOfferNoEnumForVariantsNamedAtRuntime() {

        final StoreFileConfig derived = new StoreFileConfig(true, "photoSeal", "", "", List.of(), FileDisposition.AUTO,
            AttachmentRole.derived(PHOTO, "com.example.PhotoSeals"));

        assertThat(ClientRenditionVariants.of(derived)).isEmpty();
    }

    @Test
    void shouldRenderJavaEnumWhoseTextIsTheWireName() {

        assertThat(thumbnail().javaEnum().toString()).contains("public enum PhotoThumbnailVariant")
            .contains("SIZE_144(\"144.webp\")")
            .contains("public java.lang.String toString()")
            .contains("return wireName;");
    }

    @Test
    void shouldRenderKotlinEnumReadableBackFromItsWireName() {

        assertThat(thumbnail().kotlinEnum())
            .contains("    public enum class PhotoThumbnailVariant(public val wireName: String) {\n")
            .contains("        SIZE_144(\"144.webp\"),\n        SIZE_512(\"512.webp\");\n")
            .contains("override fun toString(): String = wireName")
            .contains("public fun fromWireName(wireName: String): PhotoThumbnailVariant =");
    }

    private static ClientRenditionVariants thumbnail() {

        final StoreFileConfig source = new StoreFileConfig(true, PHOTO, "", "5MB", List.of(), FileDisposition.AUTO,
            new AttachmentRole(true, "", "", List.of()));
        final StoreFileConfig thumbnail = new StoreFileConfig(true, "photoThumbnail", "", "", List.of(),
            FileDisposition.AUTO, AttachmentRole.imageRenditions(PHOTO,
                ImageRenditionConfig.of("4:3", SIZES, ImageFormat.WEBP, ImageRenditions.DEFAULT_QUALITY)));

        return ClientRenditionVariants.of(new StoreFileConfigs(List.of(source, thumbnail))).getFirst();
    }
}
