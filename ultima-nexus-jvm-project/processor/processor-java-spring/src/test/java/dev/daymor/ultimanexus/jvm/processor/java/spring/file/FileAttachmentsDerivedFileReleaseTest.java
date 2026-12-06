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

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the release of the files an upload derives, in the blocking attachment service
 * {@link FileAttachmentsGenerator} generates: a derivation may leave its files on disk, so they go however the
 * upload ends.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FileAttachmentsDerivedFileReleaseTest {

    /** The header of the generated method attaching an upload. */
    private static final String ATTACH = "public TrackArtworkFileEntity attach(";

    /** The call recording one derived file. */
    private static final String RECORD_DERIVED = "recordArtworkRendition(writes, id, sourceId, derived)";

    /** How a generated method ends: its closing brace at member indentation. */
    private static final String METHOD_END = "\n    }\n";

    /** Opens the clause that always runs. */
    private static final String FINALLY = "} finally {";

    @Test
    void shouldReleaseEveryDerivedFileOfUploadHoweverItEnds() {

        final String source = methodBody(service(), ATTACH);

        assertThat(source).contains("final DerivedFileBatch batch = new DerivedFileBatch()")
            .contains("batch.take(artworkRenditionDerivation.derive(upload))")
            .contains(FINALLY)
            .contains("batch.releaseQuietly()");
        assertThat(source.indexOf(FINALLY)).isGreaterThan(source.indexOf(RECORD_DERIVED));
    }

    private static String service() {

        return new FileAttachmentsGenerator(FileGeneratorFixtures.config("TrackArtwork", "artwork", "track_artwork"),
            FileGeneratorFixtures.artwork()).generate().toString();
    }

    private static String methodBody(final String source, final String header) {

        final int start = source.indexOf(header);

        if (start < 0) {

            throw new IllegalArgumentException("The generated class declares no " + header);
        }
        return source.substring(start, source.indexOf(METHOD_END, start));
    }
}
