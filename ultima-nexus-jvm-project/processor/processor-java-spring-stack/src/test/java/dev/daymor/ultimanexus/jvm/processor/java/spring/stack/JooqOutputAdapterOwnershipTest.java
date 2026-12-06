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

import java.util.List;

import com.squareup.javapoet.JavaFile;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the row-ownership narrowing {@link JooqOutputAdapterGenerator}
 * emits.
 *
 * <p>
 * Each assertion pins a whole emitted statement or method body rather than a
 * token inside it, so an owner condition that is mentioned but does not reach
 * the statement addressing the row cannot pass.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class JooqOutputAdapterOwnershipTest {

    /** The package the code generator emits {@code Tables} into. */
    private static final String TABLES_PACKAGE = "com.example.jooq";

    /** The emitted condition selecting the rows the caller may read. */
    private static final String READABLE = "JooqOwnedRows.scoped(Tables.ACCOUNT.OWNER, ownership.readScope())";

    /** The emitted condition selecting the rows the caller may change. */
    private static final String WRITABLE = "JooqOwnedRows.scoped(Tables.ACCOUNT.OWNER, ownership.writableScope())";

    /** The emitted refusal of a row outside the writable scope. */
    private static final String NOT_FOUND = "            throw new NotFoundException(AccountEntity.class, ";

    /** The emitted refusal of the addressed id. */
    private static final String REFUSE_ID = NOT_FOUND + "id);";

    /** The emitted delete signature. */
    private static final String DELETE_BY_ID = "public void deleteById(final UUID id) {";

    /** The emitted refusal of a write that matched no row. */
    private static final String UNWRITTEN_GATE = "        if (written == 0) {";

    /** The opening of an emitted {@code WHERE}. */
    private static final String WHERE = ".where(";

    /** The emitted execution, closing a write statement. */
    private static final String EXECUTE = ".execute();";

    /** The emitted by-id condition joined to the writable scope. */
    private static final String WRITABLE_ROW = "Tables.ACCOUNT.ID.eq(id).and(" + WRITABLE + ")";

    /** The emitted removal of the row by id. */
    private static final String DSL_DELETE
        = "        dsl.deleteFrom(Tables.ACCOUNT).where(Tables.ACCOUNT.ID.eq(id)).execute();";

    @Test
    void shouldInjectTheOwnershipBeanThroughTheConstructor() {

        final String code = generate(OwnershipAdapterFixtures.ownedMetadata(OutputAdapterKind.JOOQ));

        assertThat(code).contains("private final AccountOwnershipSpec ownership;")
            .contains("final AccountOwnershipSpec ownership) {")
            .contains("this.ownership = ownership;");
    }

    @Test
    void shouldJoinTheOwnerConditionToTheLookupAndTheExistenceCheck() {

        final String code = generate(OwnershipAdapterFixtures.ownedMetadata(OutputAdapterKind.JOOQ));

        assertThat(code)
            .contains("return dsl.selectFrom(Tables.ACCOUNT).where(Tables.ACCOUNT.ID.eq(id).and("
                + READABLE
                + ")).fetchOptionalInto(AccountEntity.class);")
            .contains("return dsl.fetchExists(Tables.ACCOUNT, Tables.ACCOUNT.ID.eq(id).and(" + READABLE + "));");
    }

    // The scope sits in the DELETE itself, so the database decides in one statement; a delete matching no
    // row would otherwise complete like one that removed it, and the endpoint answer success for a row it
    // left in place.
    @Test
    void shouldScopeTheDeleteInItsOwnStatementAndRefuseWhenNoRowMatched() {

        final String code = generate(OwnershipAdapterFixtures.ownedMetadata(OutputAdapterKind.JOOQ));

        assertThat(code).contains(OwnershipAdapterFixtures.body(DELETE_BY_ID,
            "        final int written = dsl.deleteFrom(Tables.ACCOUNT).where(" + WRITABLE_ROW + ").execute();",
            UNWRITTEN_GATE, REFUSE_ID, OwnershipAdapterFixtures.BLOCK_END, OwnershipAdapterFixtures.METHOD_END));
    }

    @Test
    void shouldScopeTheReplacementInItsOwnStatementAndRefuseWhenNoRowMatched() {

        final String code = generate(OwnershipAdapterFixtures.ownedMetadata(OutputAdapterKind.JOOQ));
        final String update = code.substring(code.indexOf("public AccountEntity updateById("));

        assertThat(update)
            .contains("final int written = dsl.update(Tables.ACCOUNT)", WHERE + WRITABLE_ROW + ")", EXECUTE,
                OwnershipAdapterFixtures.body(UNWRITTEN_GATE, REFUSE_ID))
            .doesNotContain("fetchExists(Tables.ACCOUNT, Tables.ACCOUNT.ID.eq(id).and(" + WRITABLE);
    }

    // The create is an upsert, so without the scope on its update a create naming another subject's id would
    // overwrite that subject's row through ON CONFLICT DO UPDATE; with it the row is left alone and the create
    // matches nothing.
    @Test
    void shouldScopeTheUpsertUpdateAndRefuseTheCreateWhenItMatchedNoRow() {

        final String code = generate(OwnershipAdapterFixtures.ownedMetadata(OutputAdapterKind.JOOQ));

        final String save = code.substring(code.indexOf("public AccountEntity save("));

        assertThat(save)
            .contains("final int written = dsl.insertInto(Tables.ACCOUNT)", WHERE + WRITABLE + ")", EXECUTE,
                OwnershipAdapterFixtures.body(UNWRITTEN_GATE, NOT_FOUND + "newId);"))
            .doesNotContain("fetchExists(Tables.ACCOUNT, Tables.ACCOUNT.ID.eq(newId)");
    }

    @Test
    void shouldJoinTheOwnerConditionToEveryFilteredReadCountAndAggregate() {

        final String code = generate(OwnershipAdapterFixtures.ownedMetadata(OutputAdapterKind.JOOQ));

        assertThat(code).contains("return queryExecutor.findAll(filter, " + READABLE + ", query);")
            .contains("return queryExecutor.count(FilterRequest.empty(), " + READABLE + ");")
            .contains("return queryExecutor.count(filter, " + READABLE + ");")
            .contains("return queryExecutor.aggregate(aggregate, filter, " + READABLE + ");")
            .doesNotContain("queryExecutor.count()")
            .doesNotContain("queryExecutor.findAll(filter, query)");
    }

    @Test
    void shouldLeaveEntityDeclaringNoOwnershipUntouched() {

        final String code = generate(OwnershipAdapterFixtures.metadata(OutputAdapterKind.JOOQ));

        assertThat(code).doesNotContain("ownership")
            .doesNotContain("JooqOwnedRows")
            .contains("return dsl.fetchExists(Tables.ACCOUNT, Tables.ACCOUNT.ID.eq(id));")
            .contains(OwnershipAdapterFixtures.body(DELETE_BY_ID, DSL_DELETE, OwnershipAdapterFixtures.METHOD_END));
    }

    private static String generate(final EntityMetadata metadata) {

        final List<JavaFile> files = new JooqOutputAdapterGenerator(metadata, OwnershipAdapterFixtures.PROCESSOR_NAME,
            true, true, true, BulkConfig.disabled(), TABLES_PACKAGE).generate();
        final StringBuilder sources = new StringBuilder();

        for (final JavaFile file: files) {

            sources.append(file);
        }
        return sources.toString();
    }
}
