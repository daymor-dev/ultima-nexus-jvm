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

package dev.daymor.ultimanexus.jvm.processor.java.spring.file;

import com.squareup.javapoet.ClassName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the generated bean that publishes where an attachment records its storage keys.
 *
 * <p>
 * The table and column names are asserted verbatim: a name that drifted from the migration would make the
 * reconciliation read a table that does not exist, or worse, report every stored file as an orphan.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class AttachmentFileTablesGeneratorTest {

    /** The attachment's name. */
    private static final String ATTACHMENT = "RecordingAudio";

    /** The generated class. */
    private static final ClassName TYPE = AttachmentFileTablesGenerator.typeOf("com.example.music", ATTACHMENT);

    /** The ledger of shared objects. */
    private static final String LEDGER = "recording_audio_file_blob";

    /** Opens the declaration of a table. */
    private static final String NEW_TABLE = "new FileKeyTable(\"";

    /** The table of the file rows. */
    private static final String FILE_TABLE = "recording_audio_file";

    /** The bucket the files go to. */
    private static final String BUCKET = "recording_audio";

    /** The method the tables of a schema-isolated attachment answer. */
    private static final String SCHEMA_BOUND = "perTenantSchema";

    /** The storage-key column, which the ledger of row-level tenants is paged by. */
    private static final String STORAGE_KEY = "\"storage_key\")";

    /** The processor name. */
    private static final String PROCESSOR = "TestProcessor";

    @Test
    void shouldNameTheClassFromTheAttachmentStem() {

        assertThat(TYPE.simpleName()).isEqualTo(ATTACHMENT + "FileTables");
    }

    @Test
    void shouldPublishTheBucketTheNameAndTheFileTable() {

        final String source = generate("");

        assertThat(source).contains("public class " + ATTACHMENT + "FileTables implements AttachmentFileTables")
            .contains("@Component")
            .contains("return \"" + ATTACHMENT + "\";")
            .contains("return \"recording_audio\";")
            .contains("List.of(new FileKeyTable(\"recording_audio_file\", \"id\", \"owner_id\", \"storage_key\"))");
    }

    @Test
    void shouldAddTheLedgerOfSharedObjectsForDeduplicatingAttachments() {

        final String source = generate(LEDGER);

        assertThat(source)
            .contains("List.of(new FileKeyTable(\"recording_audio_file\", \"id\", \"owner_id\", \"storage_key\"), "
                + NEW_TABLE
                + LEDGER
                + "\", \"content_hash\", null, \"storage_key\"))");
    }

    @Test
    void shouldPageTheLedgerOfRowLevelTenantsByTheStorageKeyBecauseTwoTenantsMayHoldOneChecksum() {

        final String source = generate(LEDGER, AttachmentShape.Tenancy.ROW_LEVEL);

        assertThat(source).contains(NEW_TABLE + LEDGER + "\", \"storage_key\", null, " + STORAGE_KEY)
            .doesNotContain(SCHEMA_BOUND);
    }

    @Test
    void shouldSayTheTablesExistInEachTenantsSchemaUnderTheSchemaStrategy() {

        final String source = generate(LEDGER, AttachmentShape.Tenancy.SCHEMA);

        assertThat(source).contains("public boolean " + SCHEMA_BOUND + "()").contains("return true;");
        assertThat(source).contains(NEW_TABLE + LEDGER + "\", \"content_hash\", null, " + STORAGE_KEY);
    }

    @Test
    void shouldNotSayTheTablesAreSchemaBoundForAnEntityNoTenantOwns() {

        assertThat(generate(LEDGER)).doesNotContain(SCHEMA_BOUND);
    }

    private static String generate(final String blobTable, final AttachmentShape.Tenancy tenancy) {

        return new AttachmentFileTablesGenerator(TYPE, ATTACHMENT, BUCKET, FILE_TABLE, blobTable, PROCESSOR, tenancy)
            .generate()
            .toString();
    }

    private static String generate(final String blobTable) {

        return new AttachmentFileTablesGenerator(TYPE, ATTACHMENT, BUCKET, FILE_TABLE, blobTable, PROCESSOR).generate()
            .toString();
    }
}
