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

package dev.daymor.ultimanexus.jvm.application.contract.file;

import java.nio.charset.StandardCharsets;
import java.util.List;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for the carriers an inspector and a derivation exchange with the generated upload path.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class UploadedAndDerivedFileTest {

    /** A PNG media type. */
    private static final String PNG = "image/png";

    /** The uploaded file's name. */
    private static final String COVER = "cover.png";

    /** A derived file's name. */
    private static final String SMALL = "small.png";

    /** Sample content. */
    private static final byte[] CONTENT = "pixels".getBytes(StandardCharsets.UTF_8);

    @Test
    void shouldReopenTheContentForEveryReaderWhenHeldInMemory() {

        final UploadedFile upload = UploadedFile.ofBytes(COVER, PNG, CONTENT);

        assertThat(List.of(upload.readAllBytes(), upload.readAllBytes()))
            .as("an inspector reading the bytes must not leave the store an exhausted stream")
            .containsExactly(CONTENT, CONTENT);
    }

    @Test
    void shouldKeepItsOwnCopyWhenTheCallerReusesTheArray() {

        final byte[] reused = CONTENT.clone();
        final UploadedFile upload = UploadedFile.ofBytes(COVER, PNG, reused);
        reused[0] = 0;

        assertThat(upload.readAllBytes()).isEqualTo(CONTENT);
    }

    @Test
    void shouldCarryItsNameTypeAndContentWhenStoredAsAnUpload() {

        final UploadedFile stored = new DerivedFile(SMALL, PNG, CONTENT).asUpload();

        assertThat(List.of(stored.filename(), stored.contentType(), stored.size())).containsExactly(SMALL, PNG,
            (long) CONTENT.length);
    }

    @Test
    void shouldRefuseNamesThatCannotBePathSegments() {

        assertThatThrownBy(() -> new DerivedFile("sizes/small.png", PNG, CONTENT))
            .as("the name is the variant segment it is read by")
            .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldRefuseTwoDerivedFilesSharingOneName() {

        final List<DerivedFile> files
            = List.of(new DerivedFile(SMALL, PNG, CONTENT), new DerivedFile(SMALL, PNG, CONTENT));

        assertThatThrownBy(() -> DerivedFile.requireDistinctNames(files))
            .as("only one of two files sharing a variant name could ever be read")
            .isInstanceOf(IllegalStateException.class)
            .hasMessageContaining(SMALL);
    }

    @Test
    void shouldCompareDerivedFilesByTheirContent() {

        assertThat(new DerivedFile(SMALL, PNG, CONTENT)).isEqualTo(new DerivedFile(SMALL, PNG, CONTENT.clone()));
    }
}
