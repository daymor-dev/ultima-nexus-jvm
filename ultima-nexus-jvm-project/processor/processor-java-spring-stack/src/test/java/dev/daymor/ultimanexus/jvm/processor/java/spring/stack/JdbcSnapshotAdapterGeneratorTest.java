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

import java.util.regex.Pattern;

import com.squareup.javapoet.JavaFile;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the freshness coordinates and the audit stamping {@link JdbcOutputAdapterGenerator} emits.
 *
 * <p>
 * The domain type of a versioned or auditable entity omits the version and the audit instants, so unless the adapter
 * reads them off the stored entity the {@code ETag} and {@code Last-Modified} of a response have nothing to be derived
 * from, and unless it stamps the entity itself the audit columns stay empty. The cases below decide both: the reads
 * and writes report the snapshot of the row they describe, an update is written over the version its row holds, and
 * every write path stamps one mark.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class JdbcSnapshotAdapterGeneratorTest {

    /** How many writes an auditable adapter stamps: save, replace, and the two conditional writes. */
    private static final int WRITES = 4;

    /** The signature of the plain create-or-update. */
    private static final String SAVE = "save(final Account model)";

    /** What a versioned write answers: the model mapped back, with the version of the row it stored. */
    private static final String VERSIONED_ANSWER = "return new VersionedResult<>(entityMapper.toDomain(saved), "
        + "new VersionSnapshot(saved.getVersion(), null))";

    /** The signature of the read that pairs the model with its snapshot. */
    private static final String FIND_VERSIONED = "findByIdVersioned(final UUID id)";

    /** The signature of the create-or-update that reports the snapshot. */
    private static final String SAVE_VERSIONED = "saveVersioned(final Account model)";

    /** The signature of the replacement that reports the snapshot. */
    private static final String UPDATE_VERSIONED = "updateByIdVersioned(final UUID id";

    /** The signature of the compare-and-set write. */
    private static final String UPDATE_IF = "updateByIdIf(final UUID id";

    /** The signature of the compare-and-set write by field name. */
    private static final String UPDATE_FIELDS_IF = "updateFieldsByIdIf(final UUID id";

    /** The signature of the load of the coordinates a conditional write evaluates against. */
    private static final String LOAD_SNAPSHOT = "loadVersionSnapshot(final UUID id)";

    /** The snapshot of a versioned, non-auditable row. */
    private static final String VERSION_SNAPSHOT = "new VersionSnapshot(entity.getVersion(), null)";

    /** The snapshot of an auditable, non-versioned row. */
    private static final String AUDIT_SNAPSHOT = "new VersionSnapshot(null, entity.getLastModifiedAt())";

    /** The snapshot of a row that is both. */
    private static final String BOTH_SNAPSHOT = "new VersionSnapshot(entity.getVersion(), entity.getLastModifiedAt())";

    /** The mark one write is stamped with. */
    private static final String MARK = "final AuditMark mark = audit.mark();";

    /** The builder calls that stamp the four audit properties. */
    private static final String STAMP
        = ".createdAt(mark.at()).createdBy(mark.by()).lastModifiedAt(mark.at()).lastModifiedBy(mark.by())";

    /** The update written over the version the row holds. */
    private static final String CARRIED_UPDATE = "template.update(conditionalWriter.withStoredVersion(entity))";

    /** The class name token of the audit runtime. */
    private static final String AUDIT_STAMP = "AuditStamp";

    @Test
    void shouldPairTheModelWithTheVersionOfTheRowItReadWhenVersioned() {

        final String code = generate(SoftDeleteAdapterFixtures.versionedMapped(OutputAdapterKind.JDBC));

        assertThat(bodyOf(code, FIND_VERSIONED)).contains("template.findById(id, AccountEntity.class)")
            .contains("new VersionedResult<>(entityMapper.toDomain(entity), " + VERSION_SNAPSHOT + ")");
    }

    @Test
    void shouldPairTheEntityItselfWithItsVersionWhenTheEntityIsTheDomainType() {

        final String code = generate(SoftDeleteAdapterFixtures.versioned(OutputAdapterKind.JDBC));

        assertThat(bodyOf(code, FIND_VERSIONED)).contains("new VersionedResult<>(entity, " + VERSION_SNAPSHOT + ")")
            .doesNotContain("entityMapper");
    }

    @Test
    void shouldReportLastModifiedAloneWhenAuditableAndNotVersioned() {

        final String code = generate(SoftDeleteAdapterFixtures.auditableMapped(OutputAdapterKind.JDBC));

        assertThat(bodyOf(code, FIND_VERSIONED)).contains(AUDIT_SNAPSHOT);
        assertThat(bodyOf(code, LOAD_SNAPSHOT)).contains(AUDIT_SNAPSHOT);
    }

    @Test
    void shouldReportBothCoordinatesWhenVersionedAndAuditable() {

        final String code = generate(SoftDeleteAdapterFixtures.versionedAuditableMapped(OutputAdapterKind.JDBC));

        assertThat(bodyOf(code, FIND_VERSIONED)).contains(BOTH_SNAPSHOT);
        assertThat(bodyOf(code, LOAD_SNAPSHOT)).contains(BOTH_SNAPSHOT);
        assertThat(bodyOf(code, SAVE_VERSIONED))
            .contains("new VersionSnapshot(saved.getVersion(), saved.getLastModifiedAt())");
    }

    @Test
    void shouldReadTheVersionOfTheRowWriteStoredWhenVersioned() {

        final String code = generate(SoftDeleteAdapterFixtures.versionedMapped(OutputAdapterKind.JDBC));

        assertThat(bodyOf(code, SAVE_VERSIONED)).contains(VERSIONED_ANSWER);
        assertThat(bodyOf(code, UPDATE_VERSIONED)).contains(VERSIONED_ANSWER);
    }

    @Test
    void shouldLetThePlainWritesDelegateToTheVariantsThatReportTheSnapshotWhenVersioned() {

        final String code = generate(SoftDeleteAdapterFixtures.versionedMapped(OutputAdapterKind.JDBC));

        assertThat(bodyOf(code, SAVE)).contains("return saveVersioned(model).body();");
        assertThat(bodyOf(code, "updateById(final UUID id, final Account model)"))
            .contains("return updateByIdVersioned(id, model).body();");
    }

    @Test
    void shouldWriteAnExistingRowOverTheVersionItHoldsWhenVersioned() {

        final String code = generate(SoftDeleteAdapterFixtures.versionedMapped(OutputAdapterKind.JDBC));

        // A model holds no version; an update that reached the template without one would be written unchecked and
        // give two representations the same ETag.
        assertThat(bodyOf(code, SAVE_VERSIONED)).contains("? " + CARRIED_UPDATE).contains(": template.insert(entity)");
        assertThat(bodyOf(code, UPDATE_VERSIONED)).contains(CARRIED_UPDATE);
        assertThat(code).contains("private final JdbcConditionalWriter<AccountEntity> conditionalWriter;");
    }

    @Test
    void shouldReportNoSnapshotAndWriteEntityAsItIsWhenNeitherVersionedNorAuditable() {

        final String code = generate(SoftDeleteAdapterFixtures.plainMapped(OutputAdapterKind.JDBC));

        assertThat(code).doesNotContain("findByIdVersioned")
            .doesNotContain("saveVersioned")
            .doesNotContain("updateByIdVersioned")
            .doesNotContain("withStoredVersion")
            .doesNotContain("VersionSnapshot")
            .doesNotContain(AUDIT_STAMP);
        assertThat(bodyOf(code, SAVE)).contains("? template.update(entity)");
    }

    @Test
    void shouldTakeOneMarkPerWriteAndStampAllFourPropertiesWhenAuditable() {

        final String code = generate(SoftDeleteAdapterFixtures.auditableMapped(OutputAdapterKind.JDBC));

        for (final String signature: new String[] {
            SAVE_VERSIONED, UPDATE_VERSIONED, UPDATE_IF, UPDATE_FIELDS_IF
        }) {

            final String body = bodyOf(code, signature);

            assertThat(body).as(signature + " takes its mark").contains(MARK);
            assertThat(body).as(signature + " stamps the entity it stores").contains(STAMP);
        }
        assertThat(code.split(Pattern.quote(MARK), -1)).as("one mark per write").hasSize(WRITES + 1);
    }

    @Test
    void shouldAddTheLastModificationPropertiesToWriteByFieldNameWhenAuditable() {

        final String code = generate(SoftDeleteAdapterFixtures.auditableMapped(OutputAdapterKind.JDBC));

        assertThat(bodyOf(code, UPDATE_FIELDS_IF)).contains("updateFieldsIf(entity, AuditStamp.withModified(fields)");
    }

    @Test
    void shouldResolveTheAuthorFromTheApplicationsAuditorWhenAuditable() {

        final String code = generate(SoftDeleteAdapterFixtures.auditableMapped(OutputAdapterKind.JDBC));

        assertThat(code).contains("private final AuditStamp audit;")
            .contains("final ObjectProvider<AuditorAware<String>> auditors")
            .contains("this.audit = new AuditStamp(auditors::getIfAvailable);");
    }

    @Test
    void shouldBuildTheAdapterWithoutResolvingTheAuditorWhenAuditable() {

        final String code = generate(SoftDeleteAdapterFixtures.auditableMapped(OutputAdapterKind.JDBC));
        final String constructor
            = code.substring(code.indexOf("public AccountPersistenceAdapter("), code.indexOf("@Override"));

        // A constructor that can throw leaves a half-built object a subclass could finalize (CT_CONSTRUCTOR_THROW):
        // the auditor is looked up when a write is stamped, not here.
        assertThat(constructor).contains("new AuditStamp(auditors::getIfAvailable)")
            .doesNotContain("getIfAvailable()")
            .doesNotContain("throw ")
            .doesNotContain("requireNonNull");
    }

    @Test
    void shouldNotStampOrInjectAnAuditorWhenNotAuditable() {

        final String code = generate(SoftDeleteAdapterFixtures.versionedMapped(OutputAdapterKind.JDBC));

        assertThat(code).doesNotContain(AUDIT_STAMP).doesNotContain("AuditMark").doesNotContain("AuditorAware");
        assertThat(bodyOf(code, UPDATE_IF)).doesNotContain(STAMP);
    }

    @Test
    void shouldStampTheEntityItselfWhenItIsTheDomainType() {

        final String code = generate(SoftDeleteAdapterFixtures.auditable(OutputAdapterKind.JDBC));

        assertThat(bodyOf(code, "saveVersioned(final AccountEntity model)")).contains(MARK)
            .contains("model.toBuilder().id(newId)" + STAMP + ".build()");
    }

    @Test
    void shouldSendReplacementOfVersionedSoftDeletingEntityThroughWriterThatHidesTheTrash() {

        final String code = generate(SoftDeleteAdapterFixtures.softDeletingVersioned(OutputAdapterKind.JDBC, false));

        assertThat(bodyOf(code, UPDATE_VERSIONED)).contains("conditionalWriter.replace(entity)")
            .doesNotContain(CARRIED_UPDATE);
    }

    private static String generate(final EntityMetadata metadata) {

        return new JdbcOutputAdapterGenerator(metadata, SoftDeleteAdapterFixtures.PROCESSOR_NAME, true, true, true,
            BulkConfig.disabled()).generate().stream().map(JavaFile::toString).toArray(String[]::new)[1];
    }

    // Slices the generated source from a method signature to the blank line that ends its body, so an assertion is
    // about one method rather than the whole file.
    private static String bodyOf(final String code, final String signature) {

        final int start = code.indexOf(signature);

        assertThat(start).as("the generated source declares " + signature).isNotNegative();

        final int end = code.indexOf("\n    }\n", start);

        if (end < 0) {

            return code.substring(start);
        }
        return code.substring(start, end);
    }
}
