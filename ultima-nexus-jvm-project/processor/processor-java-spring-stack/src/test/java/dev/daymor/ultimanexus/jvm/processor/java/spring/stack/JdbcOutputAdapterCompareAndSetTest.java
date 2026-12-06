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
 * Tests the compare-and-set write a generated Spring Data JDBC adapter offers.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class JdbcOutputAdapterCompareAndSetTest {

    /** The replacement the emitted write hands the writer, pinned to the addressed id. */
    private static final String PINNED_ENTITY = "final AccountEntity entity = model.toBuilder().id(id).build();";

    @Test
    void shouldHandConditionToWriterWhenEntityIsUnowned() {

        final String code = generate(OwnershipAdapterFixtures.metadata(OutputAdapterKind.JDBC));

        assertThat(code).as("the port the service reaches the write through")
            .contains("OutputPortUpdateByIdIf<UUID, AccountEntity>");
        assertThat(code).as("one writer per adapter, over the template and the named-parameter operations")
            .contains("private final JdbcConditionalWriter<AccountEntity> conditionalWriter;")
            .contains("this.conditionalWriter = new JdbcConditionalWriter<>(template, jdbcOperations, "
                + "AccountEntity.class);");
        assertThat(code).as("the caller's condition travels into the writer's locking read")
            .contains("public Optional<AccountEntity> updateByIdIf(final UUID id")
            .contains(PINNED_ENTITY)
            .contains("return conditionalWriter.updateIf(entity, expected);");
    }

    @Test
    void shouldJoinWritableScopeToConditionWhenEntityIsOwned() {

        final String code = generate(OwnershipAdapterFixtures.ownedMetadata(OutputAdapterKind.JDBC));

        // Gating on the scope first and writing by id afterwards leaves the row free to change hands in
        // between; the scope has to be part of the read that locks the row.
        assertThat(code).contains(PINNED_ENTITY)
            .contains("return conditionalWriter.updateIf(entity, expected, ownership.writableScope(), ownedRows);");
    }

    @Test
    void shouldHandNamedFieldsToWriterWhenEntityIsUnowned() {

        final String code = generate(OwnershipAdapterFixtures.metadata(OutputAdapterKind.JDBC));

        assertThat(code).as("the field write rides the same locking read as the replacement")
            .contains("public Optional<AccountEntity> updateFieldsByIdIf(final UUID id")
            .contains("final Set<String> fields")
            .contains("return conditionalWriter.updateFieldsIf(entity, fields, expected);");
    }

    @Test
    void shouldJoinWritableScopeToFieldWriteWhenEntityIsOwned() {

        final String code = generate(OwnershipAdapterFixtures.ownedMetadata(OutputAdapterKind.JDBC));

        assertThat(code).contains(
            "return conditionalWriter.updateFieldsIf(entity, fields, expected, ownership.writableScope(), ownedRows);");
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
