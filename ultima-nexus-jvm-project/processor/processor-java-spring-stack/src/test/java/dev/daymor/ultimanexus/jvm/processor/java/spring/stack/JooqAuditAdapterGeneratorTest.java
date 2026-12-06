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

import com.squareup.javapoet.JavaFile;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the audit columns and the freshness reads {@link JooqOutputAdapterGenerator} emits for an auditable
 * entity.
 *
 * <p>
 * jOOQ writes the columns a statement names and no others, so an auditable entity's audit columns stay empty unless
 * the adapter names them. The cases below decide what it names: a new row sets all four from one mark, a rewrite sets
 * the two last-modification columns and never the creation pair, and the reads and writes report the last-modification
 * instant that {@code Last-Modified} is derived from.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class JooqAuditAdapterGeneratorTest {

    /** The signature of the create-or-update that reports the instant it stamped. */
    private static final String SAVE_VERSIONED = "saveVersioned(final Account model)";

    /** The signature of the replacement that reports the instant it stamped. */
    private static final String UPDATE_VERSIONED = "updateByIdVersioned(final UUID id";

    /** The signature of the compare-and-set write. */
    private static final String UPDATE_IF = "updateByIdIf(final UUID id";

    /** The signature of the compare-and-set write by field name. */
    private static final String UPDATE_FIELDS_IF = "updateFieldsByIdIf(final UUID id";

    /** The signature of the read that pairs the model with its snapshot. */
    private static final String FIND_VERSIONED = "findByIdVersioned(final UUID id)";

    /** The signature of the load of the coordinates a conditional write evaluates against. */
    private static final String LOAD_SNAPSHOT = "loadVersionSnapshot(final UUID id)";

    /** The author the mark carries, as the last argument of an assignment. */
    private static final String BY = ", mark.by()";

    /** The head of a statement putting a column into the map of a write by field name. */
    private static final String PUT = "changes.put(";

    /** The signature of the plain create-or-update. */
    private static final String SAVE = "save(final Account model)";

    /** The fetch of the stored entity every freshness read starts from. */
    private static final String FETCH = "fetchOptionalInto(AccountEntity.class)";

    /** The mark one write is stamped with. */
    private static final String MARK = "final AuditMark mark = audit.mark();";

    /** The prefix of a column of the entity's table. */
    private static final String ACCOUNT = "Tables.ACCOUNT.";

    /** The instant, as the offset date-time a {@code timestamptz} column holds. */
    private static final String AT = ", mark.at().atOffset(ZoneOffset.UTC)";

    /** The creation instant column. */
    private static final String CREATED_AT = ACCOUNT + "CREATED_AT";

    /** The point the create-or-update turns from the insert into the conflict branch. */
    private static final String CONFLICT = ".doUpdate()";

    /** The creation author column. */
    private static final String CREATED_BY = ACCOUNT + "CREATED_BY";

    /** The last-modification instant column. */
    private static final String LAST_MODIFIED_AT = ACCOUNT + "LAST_MODIFIED_AT";

    /** The last-modification author column. */
    private static final String LAST_MODIFIED_BY = ACCOUNT + "LAST_MODIFIED_BY";

    /** The snapshot of an auditable row read from the store. */
    private static final String READ_SNAPSHOT = "new VersionSnapshot(null, entity.getLastModifiedAt())";

    @Test
    void shouldSetAllFourAuditColumnsFromOneMarkWhenRowIsCreated() {

        final String save
            = bodyOf(generate(SoftDeleteAdapterFixtures.auditableMapped(OutputAdapterKind.JOOQ)), SAVE_VERSIONED);
        final String insert = save.substring(0, save.indexOf(CONFLICT));

        assertThat(save).contains(MARK);
        assertThat(insert).contains(set(CREATED_AT, AT))
            .contains(set(CREATED_BY, BY))
            .contains(set(LAST_MODIFIED_AT, AT))
            .contains(set(LAST_MODIFIED_BY, BY));
    }

    @Test
    void shouldMoveOnlyTheLastModificationColumnsWhenAnExistingRowIsUpserted() {

        final String save
            = bodyOf(generate(SoftDeleteAdapterFixtures.auditableMapped(OutputAdapterKind.JOOQ)), SAVE_VERSIONED);
        final String conflict = save.substring(save.indexOf(CONFLICT));

        // A row is created once: naming the creation pair in the conflict branch would rewrite who created it.
        assertThat(conflict).contains(set(LAST_MODIFIED_AT, AT))
            .contains(set(LAST_MODIFIED_BY, BY))
            .doesNotContain(CREATED_AT)
            .doesNotContain(CREATED_BY);
    }

    @Test
    void shouldMoveOnlyTheLastModificationColumnsWhenRowsAreRewritten() {

        final String code = generate(SoftDeleteAdapterFixtures.auditableMapped(OutputAdapterKind.JOOQ));

        for (final String signature: new String[] {
            UPDATE_VERSIONED, UPDATE_IF
        }) {

            final String body = bodyOf(code, signature);

            assertThat(body).as(signature)
                .contains(MARK)
                .contains(set(LAST_MODIFIED_AT, AT))
                .contains(set(LAST_MODIFIED_BY, BY))
                .doesNotContain(CREATED_AT)
                .doesNotContain(CREATED_BY);
        }
    }

    @Test
    void shouldAddTheLastModificationColumnsToWriteByFieldName() {

        final String body
            = bodyOf(generate(SoftDeleteAdapterFixtures.auditableMapped(OutputAdapterKind.JOOQ)), UPDATE_FIELDS_IF);

        assertThat(body).contains(MARK)
            .contains(PUT + LAST_MODIFIED_AT + AT + ")")
            .contains(PUT + LAST_MODIFIED_BY + BY + ")")
            .doesNotContain(CREATED_AT)
            .doesNotContain(CREATED_BY);
    }

    @Test
    void shouldReportTheInstantWriteStampedWithoutAnotherQuery() {

        final String code = generate(SoftDeleteAdapterFixtures.auditableMapped(OutputAdapterKind.JOOQ));

        assertThat(bodyOf(code, SAVE_VERSIONED)).contains(
            "return new VersionedResult<>(model.toBuilder().id(newId).build(), new VersionSnapshot(null, mark.at()))");
        assertThat(bodyOf(code, UPDATE_VERSIONED))
            .contains("return new VersionedResult<>(model.toBuilder().id(id).build(), "
                + "new VersionSnapshot(null, mark.at()))");
    }

    @Test
    void shouldLetThePlainWritesDelegateToTheVariantsThatReportTheInstant() {

        final String code = generate(SoftDeleteAdapterFixtures.auditableMapped(OutputAdapterKind.JOOQ));

        assertThat(bodyOf(code, SAVE)).contains("return saveVersioned(model).body();");
        assertThat(bodyOf(code, "updateById(final UUID id, final Account model)"))
            .contains("return updateByIdVersioned(id, model).body();");
    }

    @Test
    void shouldReadTheStoredLastModifiedInstantWhenAuditable() {

        final String code = generate(SoftDeleteAdapterFixtures.auditableMapped(OutputAdapterKind.JOOQ));

        assertThat(bodyOf(code, FIND_VERSIONED)).contains(FETCH)
            .contains("new VersionedResult<>(entityMapper.toDomain(entity), " + READ_SNAPSHOT + ")");
        assertThat(bodyOf(code, LOAD_SNAPSHOT)).contains(FETCH).contains(READ_SNAPSHOT);
        assertThat(port(SoftDeleteAdapterFixtures.auditableMapped(OutputAdapterKind.JOOQ)))
            .contains("OutputPortLoadVersionSnapshot<UUID>");
    }

    @Test
    void shouldPairTheEntityItselfWithItsInstantWhenTheEntityIsTheDomainType() {

        final String code = generate(SoftDeleteAdapterFixtures.auditable(OutputAdapterKind.JOOQ));

        assertThat(bodyOf(code, FIND_VERSIONED)).contains("new VersionedResult<>(entity, " + READ_SNAPSHOT + ")")
            .doesNotContain("entityMapper");
    }

    @Test
    void shouldResolveTheAuthorFromTheApplicationsAuditorWhenAuditable() {

        final String code = generate(SoftDeleteAdapterFixtures.auditableMapped(OutputAdapterKind.JOOQ));

        assertThat(code).contains("private final AuditStamp audit;")
            .contains("final ObjectProvider<AuditorAware<String>> auditors")
            .contains("this.audit = new AuditStamp(auditors::getIfAvailable);");
    }

    @Test
    void shouldBuildTheAdapterWithoutResolvingTheAuditorWhenAuditable() {

        final String code = generate(SoftDeleteAdapterFixtures.auditableMapped(OutputAdapterKind.JOOQ));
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
    void shouldEmitNoAuditSurfaceWhenNotAuditable() {

        final String code = generate(SoftDeleteAdapterFixtures.plainMapped(OutputAdapterKind.JOOQ));

        assertThat(code).doesNotContain("AuditStamp")
            .doesNotContain("AuditMark")
            .doesNotContain("AuditorAware")
            .doesNotContain("CREATED")
            .doesNotContain("LAST_MODIFIED")
            .doesNotContain("findByIdVersioned")
            .doesNotContain("saveVersioned")
            .doesNotContain("loadVersionSnapshot");
        assertThat(bodyOf(code, SAVE)).contains("return model.toBuilder().id(newId).build();");
    }

    private static String generate(final EntityMetadata metadata) {

        return generateFiles(metadata)[1];
    }

    private static String port(final EntityMetadata metadata) {

        return generateFiles(metadata)[0];
    }

    private static String[] generateFiles(final EntityMetadata metadata) {

        return new JooqOutputAdapterGenerator(metadata, SoftDeleteAdapterFixtures.PROCESSOR_NAME, true, true, true,
            BulkConfig.disabled(), "com.example.jooq").generate()
            .stream()
            .map(JavaFile::toString)
            .toArray(String[]::new);
    }

    // The assignment of one column the adapter emits, in the form the generated source spells it.
    private static String set(final String column, final String value) {

        return ".set(" + column + value + ")";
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
