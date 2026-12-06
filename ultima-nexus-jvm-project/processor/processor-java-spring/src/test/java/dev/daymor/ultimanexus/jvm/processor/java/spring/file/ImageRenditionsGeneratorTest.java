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

package dev.daymor.ultimanexus.jvm.processor.java.spring.file;

import java.util.List;

import com.squareup.javapoet.ClassName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.ImageFormat;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.ImageRenditionConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the generated derivation of an {@code @ImageRenditions} attachment.
 *
 * <p>
 * The constants are asserted verbatim because they are what a screen, a client and a test address a
 * rendition by: a constant naming a file that was never stored would compile and serve {@code 404}.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ImageRenditionsGeneratorTest {

    /** The generated class. */
    private static final ClassName TYPE = ClassName.get("com.example.music", "AlbumCoverRenditionImageRenditions");

    /** The small size. */
    private static final int SMALL = 144;

    /** The large size. */
    private static final int LARGE = 512;

    /** A quality other than the default. */
    private static final int QUALITY = 75;

    @Test
    void shouldPublishTheNameOfEveryRenditionAsConstant() {

        // Arrange / Act
        final String source = generate(ImageFormat.WEBP);

        // Assert
        assertThat(source).contains("public static final String VARIANT_144 = \"144.webp\";")
            .contains("public static final String VARIANT_512 = \"512.webp\";");
    }

    @Test
    void shouldHoldTheDeclaredSetAsItsSpec() {

        // Arrange / Act
        final String source = generate(ImageFormat.JPEG);

        // Assert
        assertThat(source).contains("public static final ImageRenditionSpec SPEC = ImageRenditionSpec.of(")
            .contains("(\"1:1\", ImageFormat.JPEG, 75, 144, 512);");
    }

    @Test
    void shouldDelegateEveryUploadToTheImageRenderer() {

        // Arrange / Act
        final String source = generate(ImageFormat.WEBP);

        // Assert
        assertThat(source).contains("public class AlbumCoverRenditionImageRenditions implements FileDerivation")
            .contains("public AlbumCoverRenditionImageRenditions(final ImageRenditionPort imageRenditionPort,")
            .contains("return imageRenditionPort.render(source, spec);");
    }

    @Test
    void shouldRegisterAsBeanSoTheAttachmentServiceCanInjectIt() {

        // Arrange / Act
        final String source = generate(ImageFormat.WEBP);

        // Assert
        assertThat(source).contains("@Component");
    }

    @Test
    void shouldEncodeAtConfiguredQualityDefaultingToDeclaredOne() {

        // Arrange / Act
        final String source = generate(ImageFormat.WEBP);

        // Assert
        assertThat(source).contains("@Value(\"${ultima-nexus.file.image.renditions.album.cover-rendition.quality:"
            + QUALITY
            + "}\") final int quality", "this.spec = SPEC.withQuality(quality)", "SPEC = ImageRenditionSpec.of(");
    }

    @Test
    void shouldNameTheVariantConstantBySize() {

        // Arrange / Act
        final String constant = ImageRenditionsGenerator.variantConstant(SMALL);

        // Assert
        assertThat(constant).isEqualTo("VARIANT_144");
    }

    private static String generate(final ImageFormat format) {

        return new ImageRenditionsGenerator(TYPE,
            ImageRenditionConfig.of("1:1", List.of(SMALL, LARGE), format, QUALITY), "test.Processor", "Album",
            "coverRendition").generate().toString();
    }
}
