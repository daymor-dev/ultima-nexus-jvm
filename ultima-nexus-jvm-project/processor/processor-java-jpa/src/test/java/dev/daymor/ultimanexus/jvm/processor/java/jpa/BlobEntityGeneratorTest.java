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

package dev.daymor.ultimanexus.jvm.processor.java.jpa;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link BlobEntityGenerator}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class BlobEntityGeneratorTest {

    /** The package the probes generate in. */
    private static final String PACKAGE = "com.example";

    /** The attachment's stem. */
    private static final String STEM = "TrackAudio";

    /** The ledger table. */
    private static final String TABLE = "track_audio_file_blob";

    /** The processor recorded on the generated class. */
    private static final String PROCESSOR = "proc.Name";

    /** The checksum field. */
    private static final String CONTENT_HASH_FIELD = "private String contentHash;";

    /** The number of parts a source splits into around two id fields. */
    private static final int AROUND_TWO_IDS = 3;

    @Test
    void shouldMapLedgerTableKeyedByTheContentChecksum() {

        final String source = new BlobEntityGenerator(PACKAGE, STEM, TABLE, PROCESSOR).generate().toString();

        assertThat(source).contains("public class TrackAudioBlobEntity", "@Entity", "name = \"track_audio_file_blob\"",
            "@Id", "name = \"content_hash\"", CONTENT_HASH_FIELD, "name = \"storage_key\"", "name = \"refs\"",
            "private int refs;", "protected TrackAudioBlobEntity()");
    }

    @Test
    void shouldKeyThePerTenantLedgerByTenantAndChecksum() {

        final String source = new BlobEntityGenerator(PACKAGE, STEM, TABLE, PROCESSOR, true).generate().toString();

        assertThat(source).contains("@IdClass(TrackAudioBlobEntity.Key.class)", "name = \"tenant_id\"",
            "private String tenantId;", CONTENT_HASH_FIELD, "class Key implements Serializable",
            "Objects.hash(tenantId, contentHash)");
        assertThat(source.split("@Id\n")).hasSize(AROUND_TWO_IDS);
    }

    @Test
    void shouldWriteBothFieldsOfTheCompositeKeyInsideItsConstructor() {

        final String source = new BlobEntityGenerator(PACKAGE, STEM, TABLE, PROCESSOR, true).generate().toString();

        assertThat(source).contains("public Key() {", "public Key(String tenantId, String contentHash) {");
        assertThat(source).contains("this.tenantId = tenantId;");
        assertThat(source.substring(source.indexOf("class Key"))).contains("this.contentHash = contentHash;");
    }

    @Test
    void shouldKeepTheSharedLedgerKeyedByChecksumAlone() {

        final String source = new BlobEntityGenerator(PACKAGE, STEM, TABLE, PROCESSOR, false).generate().toString();

        assertThat(source).doesNotContain("tenant_id", "IdClass");
    }
}
