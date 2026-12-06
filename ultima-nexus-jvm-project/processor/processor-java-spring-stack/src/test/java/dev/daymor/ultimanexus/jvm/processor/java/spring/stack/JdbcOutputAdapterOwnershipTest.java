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
 * Unit tests for the row-ownership narrowing {@link JdbcOutputAdapterGenerator}
 * emits.
 *
 * <p>
 * Each assertion pins a whole emitted statement or method body rather than a
 * token inside it: an owner check that is merely mentioned somewhere in a method
 * passes a token search while the statement that matters still addresses the
 * row by id alone.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class JdbcOutputAdapterOwnershipTest {

    /** The emitted read scope every narrowed read passes. */
    private static final String READ_SCOPE = "ownership.readScope()";

    /** The emitted restriction every filtered read joins to the caller's filter. */
    private static final String RESTRICTION = "ownedRows.restriction(" + READ_SCOPE + ")";

    /** The emitted refusal of a row outside the writable scope. */
    private static final String NOT_FOUND = "            throw new NotFoundException(AccountEntity.class, ";

    /** The emitted refusal of the addressed id. */
    private static final String REFUSE_ID = NOT_FOUND + "id);";

    /** The emitted delete signature. */
    private static final String DELETE_BY_ID = "public void deleteById(final UUID id) {";

    /** The emitted gate on the row being in the writable scope. */
    private static final String WRITABLE_GATE = "        if (!ownedRows.lock(id, ownership.writableScope())) {";

    /** The emitted removal of the row by id. */
    private static final String TEMPLATE_DELETE = "        template.deleteById(id, AccountEntity.class);";

    @Test
    void shouldWireTheOwnershipBeanAndTheOwnedRowAccessThroughTheConstructor() {

        final String code = generate(OwnershipAdapterFixtures.ownedMetadata(OutputAdapterKind.JDBC));

        assertThat(code).contains("private final AccountOwnershipSpec ownership;")
            .contains("private final JdbcOwnedRows<AccountEntity> ownedRows;")
            .contains("final AccountOwnershipSpec ownership) {")
            .contains("this.ownedRows = new JdbcOwnedRows<>(template, jdbcOperations, AccountEntity.class, \""
                + OwnershipAdapterFixtures.OWNER_PROPERTY
                + "\", \"\", \"\");");
    }

    @Test
    void shouldNarrowTheLookupAndTheExistenceCheckToTheReadScope() {

        final String code = generate(OwnershipAdapterFixtures.ownedMetadata(OutputAdapterKind.JDBC));

        assertThat(code).contains("return ownedRows.findById(id, " + READ_SCOPE + ");")
            .contains("return ownedRows.existsById(id, " + READ_SCOPE + ");")
            .doesNotContain("template.findById(")
            .doesNotContain("return template.existsById(");
    }

    // A narrowed delete removes nothing out of scope but completes like one that did, so without the gate
    // the endpoint would answer success for a row it left in place.
    @Test
    void shouldGateTheDeleteOnTheWritableScopeBeforeRemovingTheRow() {

        final String code = generate(OwnershipAdapterFixtures.ownedMetadata(OutputAdapterKind.JDBC));

        assertThat(code).contains(OwnershipAdapterFixtures.body(DELETE_BY_ID, WRITABLE_GATE, REFUSE_ID,
            OwnershipAdapterFixtures.BLOCK_END, TEMPLATE_DELETE, OwnershipAdapterFixtures.METHOD_END));
    }

    @Test
    void shouldGateTheReplacementOnTheWritableScopeBeforeWriting() {

        final String code = generate(OwnershipAdapterFixtures.ownedMetadata(OutputAdapterKind.JDBC));

        assertThat(code).contains(
            OwnershipAdapterFixtures.body("public AccountEntity updateById(final UUID id, final AccountEntity model) {",
                WRITABLE_GATE, REFUSE_ID, OwnershipAdapterFixtures.BLOCK_END,
                "        final AccountEntity entity = model.toBuilder().id(id).build();",
                "        final AccountEntity saved = template.update(entity);"));
    }

    // The create is an upsert: without the middle branch a create naming another subject's id would
    // overwrite that subject's row.
    @Test
    void shouldRefuseTheCreateNamingTheIdOfRowOutsideTheWritableScope() {

        final String code = generate(OwnershipAdapterFixtures.ownedMetadata(OutputAdapterKind.JDBC));

        assertThat(code).contains(OwnershipAdapterFixtures.body("        final AccountEntity saved;",
            "        if (ownedRows.lock(newId, ownership.writableScope())) {",
            "            saved = template.update(entity);",
            "        } else if (template.existsById(newId, AccountEntity.class)) {", NOT_FOUND + "newId);",
            "        } else {", "            saved = template.insert(entity);", OwnershipAdapterFixtures.BLOCK_END));
    }

    @Test
    void shouldJoinTheOwnerRestrictionToEveryFilteredReadCountAndAggregate() {

        final String code = generate(OwnershipAdapterFixtures.ownedMetadata(OutputAdapterKind.JDBC));

        assertThat(code).contains("return queryExecutor.findAll(filter, " + RESTRICTION + ", query);")
            .contains("return queryExecutor.count(FilterRequest.empty(), " + RESTRICTION + ");")
            .contains("return queryExecutor.count(filter, " + RESTRICTION + ");")
            .contains("return aggregateExecutor.aggregate(aggregate, filter, " + READ_SCOPE + ", ownedRows);")
            .doesNotContain("queryExecutor.count()")
            .doesNotContain("queryExecutor.findAll(filter, query)");
    }

    @Test
    void shouldLeaveEntityDeclaringNoOwnershipUntouched() {

        final String code = generate(OwnershipAdapterFixtures.metadata(OutputAdapterKind.JDBC));

        assertThat(code).doesNotContain("ownership")
            .doesNotContain("JdbcOwnedRows")
            .contains("return Optional.ofNullable(template.findById(id, AccountEntity.class));")
            .contains("return queryExecutor.findAll(filter, query);")
            .contains(
                OwnershipAdapterFixtures.body(DELETE_BY_ID, TEMPLATE_DELETE, OwnershipAdapterFixtures.METHOD_END));
    }

    private static String generate(final EntityMetadata metadata) {

        final List<JavaFile> files = new JdbcOutputAdapterGenerator(metadata, OwnershipAdapterFixtures.PROCESSOR_NAME,
            true, true, true, BulkConfig.disabled()).generate();
        final StringBuilder sources = new StringBuilder();

        for (final JavaFile file: files) {

            sources.append(file);
        }
        return sources.toString();
    }
}
