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

package dev.daymor.ultimanexus.jvm.example.spring.crud.customized;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.List;

import javax.imageio.ImageIO;

import org.springframework.stereotype.Component;

import dev.daymor.ultimanexus.jvm.application.contract.file.DerivedFile;
import dev.daymor.ultimanexus.jvm.application.contract.file.FileDerivation;
import dev.daymor.ultimanexus.jvm.application.contract.file.UploadedFile;
import dev.daymor.ultimanexus.jvm.application.exception.UnsupportedFileTypeException;

/**
 * Renders a dossier's seal into two square PNG thumbnails.
 *
 * <p>
 * Named by the derived {@code sealPreview} attachment, so it runs whenever a seal is stored — before
 * anything is written. The framework stores the thumbnails and records them against the same dossier,
 * replacing the ones rendered from the previous seal; each is read by its name, {@code small.png} or
 * {@code large.png}. A seal the JDK cannot decode is refused with {@code 415}.
 * </p>
 *
 * {@snippet :
 *
 * @StoreFile(name = "sealPreview", derivedFrom = "seal", derivation = SealPreviews.class)
 * }
 *
 * @author Malcolm Rozé
 * @see    Dossier
 * @since  0.9.0
 */
@Component
public class SealPreviews implements FileDerivation {

    /** The small thumbnail's name. */
    public static final String SMALL = "small.png";

    /** The large thumbnail's name. */
    public static final String LARGE = "large.png";

    /** The small thumbnail's side, in pixels. */
    public static final int SMALL_SIDE = 16;

    /** The large thumbnail's side, in pixels. */
    public static final int LARGE_SIDE = 64;

    /** The format the thumbnails are written in. */
    private static final String PNG = "png";

    /** The media type of the thumbnails. */
    private static final String PNG_TYPE = "image/png";

    @Override
    public List<DerivedFile> derive(final UploadedFile source) {

        final BufferedImage seal = decode(source);

        return List.of(thumbnail(seal, SMALL, SMALL_SIDE), thumbnail(seal, LARGE, LARGE_SIDE));
    }

    private static BufferedImage decode(final UploadedFile source) {

        final BufferedImage image;

        try (InputStream content = source.openStream()) {

            image = ImageIO.read(content);
        } catch (final IOException exception) {

            throw new UncheckedIOException("Failed to read the seal", exception);
        }

        if (image == null) {

            throw new UnsupportedFileTypeException(source.contentType(), List.of(PNG_TYPE));
        }
        return image;
    }

    private static DerivedFile thumbnail(final BufferedImage seal, final String name, final int side) {

        final BufferedImage scaled = new BufferedImage(side, side, BufferedImage.TYPE_INT_ARGB);
        final Graphics2D graphics = scaled.createGraphics();

        try {

            graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            graphics.drawImage(seal, 0, 0, side, side, null);
        } finally {

            graphics.dispose();
        }
        final ByteArrayOutputStream encoded = new ByteArrayOutputStream();

        try {

            ImageIO.write(scaled, PNG, encoded);
        } catch (final IOException exception) {

            throw new UncheckedIOException("Failed to encode the " + name + " seal preview", exception);
        }

        return new DerivedFile(name, PNG_TYPE, encoded.toByteArray());
    }
}
