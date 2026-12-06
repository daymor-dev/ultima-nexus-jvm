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

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.java.spring.file.AttachmentShape.DerivedAttachment;
import dev.daymor.ultimanexus.jvm.processor.java.spring.file.AttachmentShape.Origin;
import dev.daymor.ultimanexus.jvm.processor.java.spring.file.AttachmentShape.Tables;
import dev.daymor.ultimanexus.jvm.processor.java.spring.file.AttachmentShape.Tenancy;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the generated attachment service and background derivation of a {@code @TenantScoped} entity: its
 * objects are keyed under the tenant, and its deduplication ledger is the tenant's own.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FileAttachmentsTenantTest {

    /** The record of an operation's writes of an entity no tenant owns. */
    private static final String UNPREFIXED_WRITES = "new FileWrites()";

    /** The injected type of the tenant holder. */
    private static final String TENANT_TYPE = "TenantContext";

    /** The cover attachment's stem. */
    private static final String COVER_STEM = "TrackCover";

    /** The cover attachment's path segment. */
    private static final String COVER_SEGMENT = "cover";

    /** The cover attachment's bucket. */
    private static final String COVER_BUCKET = "track_cover";

    /** The holder of the tenant the service is injected with. */
    private static final String TENANT_FIELD = "private final TenantContext tenantContext;";

    /** The record of an operation's writes, keyed under the tenant. */
    private static final String TENANT_WRITES = "new FileWrites(tenantContext.requireTenantId())";

    /** The ledger the row-level strategy keeps. */
    private static final String ROW_LEVEL_LEDGER
        = "JdbcContentBlobs.rowLevel(jdbc, BLOB_TABLE, tenantContext::requireTenantId)";

    /** The ledger the schema strategy keeps. */
    private static final String SCHEMA_LEDGER
        = "JdbcContentBlobs.schemaPerTenant(jdbc, BLOB_TABLE, tenantContext::requireTenantId)";

    @Test
    void shouldKeyEveryObjectUnderTheTenantUnderBothStrategies() {

        for (final Tenancy tenancy: List.of(Tenancy.ROW_LEVEL, Tenancy.SCHEMA)) {

            final String service = service(audio(tenancy));

            assertThat(service).contains(TENANT_FIELD, TENANT_WRITES).doesNotContain(UNPREFIXED_WRITES);
        }
    }

    @Test
    void shouldKeepAnEntityNoTenantOwnsKeyedByItself() {

        final String service = service(audio(Tenancy.NONE));

        assertThat(service).contains(UNPREFIXED_WRITES)
            .doesNotContain(TENANT_TYPE)
            .doesNotContain("requireTenantId")
            .contains("new JdbcContentBlobs(jdbc, BLOB_TABLE)");
    }

    @Test
    void shouldStateTheTenantInTheLedgerOfRowLevelEntity() {

        assertThat(service(audio(Tenancy.ROW_LEVEL))).contains(ROW_LEVEL_LEDGER).doesNotContain(SCHEMA_LEDGER);
    }

    @Test
    void shouldRouteTheLedgerOfSchemaEntityToTheTenantsSchema() {

        assertThat(service(audio(Tenancy.SCHEMA))).contains(SCHEMA_LEDGER).doesNotContain(ROW_LEVEL_LEDGER);
    }

    @Test
    void shouldAssignTheTenantHolderBeforeTheLedgerUsesIt() {

        final String service = service(audio(Tenancy.ROW_LEVEL));

        assertThat(service.indexOf("this.tenantContext = tenantContext;")).isPositive()
            .isLessThan(service.indexOf(ROW_LEVEL_LEDGER));
    }

    @Test
    void shouldKeyTheObjectsOfBackgroundDerivationUnderTheTenant() {

        final DerivedAttachment backdrop = FileGeneratorFixtures.backdropDerivation();
        final String handler
            = new DerivationJobGenerator(FileGeneratorFixtures.config(COVER_STEM, COVER_SEGMENT, COVER_BUCKET),
                backdrop, Tenancy.ROW_LEVEL).generate().toString();

        assertThat(handler).contains(TENANT_FIELD, TENANT_WRITES).doesNotContain(UNPREFIXED_WRITES);
    }

    @Test
    void shouldKeepTheObjectsOfAnUnownedBackgroundDerivationUnprefixed() {

        final String handler
            = new DerivationJobGenerator(FileGeneratorFixtures.config(COVER_STEM, COVER_SEGMENT, COVER_BUCKET),
                FileGeneratorFixtures.backdropDerivation()).generate().toString();

        assertThat(handler).contains(UNPREFIXED_WRITES).doesNotContain(TENANT_TYPE);
    }

    private static AttachmentShape audio(final Tenancy tenancy) {

        return new AttachmentShape(false, Origin.UPLOADED, List.of(), List.of(),
            FileGeneratorFixtures.audio().attachmentsType(), new Tables("", "track_audio_file_blob", tenancy),
            List.of());
    }

    private static String service(final AttachmentShape shape) {

        return new FileAttachmentsGenerator(FileGeneratorFixtures.config("TrackAudio", "audio", "track_audio"), shape)
            .generate()
            .toString();
    }
}
