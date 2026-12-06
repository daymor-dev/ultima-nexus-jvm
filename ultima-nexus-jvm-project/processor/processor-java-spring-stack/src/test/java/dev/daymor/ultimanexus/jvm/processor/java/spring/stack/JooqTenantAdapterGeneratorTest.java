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

import java.util.Arrays;
import java.util.List;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the tenant confinement {@link JooqOutputAdapterGenerator} emits for a {@code @TenantScoped} entity.
 *
 * <p>
 * The open-source jOOQ edition has no tenant filter, so the generated adapter must state the tenant in every
 * statement it renders on the entity's table. The cases scan the generated source statement by statement: every
 * read, update and delete of the table carries the tenant condition, every insert writes the request's tenant, and
 * the query executor is confined. A statement added to the generator without the condition fails here.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class JooqTenantAdapterGeneratorTest {

    /** The condition every statement on the table carries. */
    private static final String TENANT_CONDITION = "this.tenancy.condition(Tables.ACCOUNT.TENANT_ID)";

    /** A statement reaching the entity's table. */
    private static final Pattern REACHES_TABLE
        = Pattern.compile("(selectFrom|update|deleteFrom|fetchExists|from)\\(Tables\\.ACCOUNT[,)]");

    @ParameterizedTest
    @ValueSource(booleans = {
        false, true
    })
    void shouldStateTheTenantInEveryStatementReachingTheTable(final boolean softDelete) {

        final List<String> statements
            = statements(generate(SoftDeleteAdapterFixtures.tenantScoped(OutputAdapterKind.JOOQ, softDelete, false)));
        final List<String> reaching = statements.stream()
            .filter(statement -> REACHES_TABLE.matcher(statement).find())
            .filter(statement -> !statement.contains("insertInto("))
            .toList();

        assertThat(reaching).as("the reads, updates and deletes of the table")
            .isNotEmpty()
            .allSatisfy(statement -> assertThat(statement).contains(TENANT_CONDITION));
    }

    @Test
    void shouldWriteTheRequestsTenantAndConfineTheUpsertWhenInserting() {

        final List<String> inserts
            = statements(generate(SoftDeleteAdapterFixtures.tenantScoped(OutputAdapterKind.JOOQ, false, false)))
                .stream()
                .filter(statement -> statement.contains("insertInto(Tables.ACCOUNT)"))
                .toList();

        // The upsert's update branch is confined too: an id another tenant holds is matched by nothing, so the
        // write reports the row absent instead of overwriting another tenant's row.
        assertThat(inserts).singleElement()
            .satisfies(insert -> assertThat(insert).contains(".set(Tables.ACCOUNT.TENANT_ID, this.tenancy.tenant())")
                .contains(".where(" + TENANT_CONDITION + ")"));
    }

    @Test
    void shouldConfineTheQueryExecutorAndInjectTheTenantContext() {

        final String code = generate(SoftDeleteAdapterFixtures.tenantScoped(OutputAdapterKind.JOOQ, false, false));

        assertThat(code).contains("final TenantContext tenantContext")
            .contains("this.tenancy = JooqTenancy.of(tenantContext);")
            .contains(".confinedTo(this.tenancy, Tables.ACCOUNT.TENANT_ID)");
    }

    @Test
    void shouldCheckTheReferencedRowIsTheCallersTenantsBeforeStoringIt() {

        final String code = generate(SoftDeleteAdapterFixtures.referencingTenantScoped(OutputAdapterKind.JOOQ));

        assertThat(code).as("another tenant's row is refused as a missing one")
            .contains("this.tenancy.condition(Tables.BRANCH.TENANT_ID)")
            .contains("throw new NotFoundException(\"Branch\"");
    }

    @Test
    void shouldLeaveAnAdapterReachingNoTenantScopedRowUnconfined() {

        final String code = generate(SoftDeleteAdapterFixtures.softDeleting(OutputAdapterKind.JOOQ, false));

        assertThat(code).doesNotContain("TenantContext").doesNotContain("tenancy").doesNotContain("TENANT_ID");
    }

    // One generated statement per element, whitespace folded, so a condition split over lines still reads as one.
    private static List<String> statements(final String code) {

        return Arrays.stream(code.split(";")).map(statement -> statement.replaceAll("\\s+", " ")).toList();
    }

    private static String generate(final EntityMetadata metadata) {

        return new JooqOutputAdapterGenerator(metadata, SoftDeleteAdapterFixtures.PROCESSOR_NAME, true, true, true,
            BulkConfig.disabled(), "com.example.jooq").generate().get(1).toString();
    }
}
