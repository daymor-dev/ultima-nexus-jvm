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
 * Tests the compare-and-set write a generated jOOQ adapter offers: one
 * {@code UPDATE} whose affected-row count is the answer.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class JooqOutputAdapterCompareAndSetTest {

    /** The package the fixture's generated {@code Tables} class lives in. */
    private static final String TABLES_PACKAGE = "com.example.jooq";

    /** The emitted id match and caller's condition, joined in the statement that writes. */
    private static final String CONDITION
        = ".where(Tables.ACCOUNT.ID.eq(id).and(JooqConditionFactory.toCondition(Tables.ACCOUNT, expected))";

    /** The writable scope an owned entity's statement carries after the condition. */
    private static final String OWNED_SCOPE
        = ".and(JooqOwnedRows.scoped(Tables.ACCOUNT.OWNER, ownership.writableScope())))";

    /** The assignment of the collected columns in a field write. */
    private static final String SET_CHANGES = ".set(changes)";

    @Test
    void shouldDecideConditionInTheUpdateWhenEntityIsUnowned() {

        final String code = generate(OwnershipAdapterFixtures.metadata(OutputAdapterKind.JOOQ));

        assertThat(code).contains("OutputPortUpdateByIdIf<UUID, AccountEntity>")
            .contains("public Optional<AccountEntity> updateByIdIf(final UUID id")
            .contains("final int written = dsl.update(Tables.ACCOUNT)")
            .contains(CONDITION + ")");
        assertThat(code).as("an update that matched no row reports nothing written")
            .contains("if (written == 0) {")
            .contains("return Optional.empty();")
            .contains("return Optional.of(model.toBuilder().id(id).build());");
    }

    @Test
    void shouldJoinWritableScopeToConditionWhenEntityIsOwned() {

        final String code = generate(OwnershipAdapterFixtures.ownedMetadata(OutputAdapterKind.JOOQ));

        // The scope, the id and the condition are decided by the one statement that writes: no gate runs
        // before it, so there is no window for the row to change hands.
        assertThat(code).contains(CONDITION + OWNED_SCOPE);
    }

    @Test
    void shouldSetOnlyTheNamedColumnsInTheConditionalUpdate() {

        final String code = generate(OwnershipAdapterFixtures.metadata(OutputAdapterKind.JOOQ));

        assertThat(code).as("the field write offered next to the replacement")
            .contains("public Optional<AccountEntity> updateFieldsByIdIf(final UUID id")
            .contains("final Set<String> fields");
        assertThat(code).as("each plain column is selectable by its property name, and only by it")
            .contains("case \"reference\" -> changes.put(Tables.ACCOUNT.REFERENCE, model.getReference());")
            .contains("case \"owner\" -> changes.put(Tables.ACCOUNT.OWNER, model.getOwner());")
            .contains("default -> throw new IllegalArgumentException(");
        assertThat(code).as("the statement sets the collected columns under the same condition as a replacement")
            .contains(SET_CHANGES)
            .contains(CONDITION + ")");
        assertThat(code).as("the row is read back once the update matched; an empty selection is refused first")
            .contains("A write by field name needs at least one field")
            .contains("return dsl.selectFrom(Tables.ACCOUNT).where(Tables.ACCOUNT.ID.eq(id))"
                + ".fetchOptionalInto(AccountEntity.class);");
    }

    @Test
    void shouldJoinWritableScopeToFieldWriteWhenEntityIsOwned() {

        final String code = generate(OwnershipAdapterFixtures.ownedMetadata(OutputAdapterKind.JOOQ));

        assertThat(code).contains(SET_CHANGES).contains(CONDITION + OWNED_SCOPE);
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
