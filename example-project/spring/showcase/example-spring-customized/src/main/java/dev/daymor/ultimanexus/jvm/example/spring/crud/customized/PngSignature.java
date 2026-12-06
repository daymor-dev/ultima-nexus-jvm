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

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.Arrays;
import java.util.List;

import org.springframework.stereotype.Component;

import dev.daymor.ultimanexus.jvm.application.contract.file.FileContentInspector;
import dev.daymor.ultimanexus.jvm.application.contract.file.UploadedFile;
import dev.daymor.ultimanexus.jvm.application.exception.UnsupportedFileTypeException;

/**
 * Refuses an upload declared as a PNG whose bytes do not start with the PNG signature.
 *
 * <p>
 * The declared content type is only what the client said. The dossier's {@code seal} attachment names
 * this inspector, so the generated upload path reads the first bytes before anything is stored: a file
 * that is not a PNG is refused with {@code 415}, and no object or row is left behind.
 * </p>
 *
 * {@snippet :
 *
 * @StoreFile(name = "seal", contentTypes = "image/png", maxSize = "64KB", single = true,
 *     inspectors = PngSignature.class)
 * }
 *
 * @author Malcolm Rozé
 * @see    Dossier
 * @since  0.9.0
 */
@Component
public class PngSignature implements FileContentInspector {

    /** The eight bytes every PNG file starts with. */
    private static final byte[] SIGNATURE = {
        (byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'
    };

    /** The one type the seal accepts. */
    private static final List<String> ACCEPTED = List.of("image/png");

    @Override
    public void inspect(final UploadedFile upload) {

        final byte[] head;

        try (InputStream content = upload.openStream()) {

            head = content.readNBytes(SIGNATURE.length);
        } catch (final IOException exception) {

            throw new UncheckedIOException("Failed to read the uploaded seal", exception);
        }

        if (!Arrays.equals(head, SIGNATURE)) {

            throw new UnsupportedFileTypeException(upload.contentType(), ACCEPTED);
        }
    }
}
