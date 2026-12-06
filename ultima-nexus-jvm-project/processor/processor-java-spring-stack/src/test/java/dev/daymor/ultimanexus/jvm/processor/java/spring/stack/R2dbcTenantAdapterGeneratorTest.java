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

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.tenancy.TenantStrategyKind;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the tenant confinement {@link R2dbcOutputAdapterGenerator} emits for a {@code @TenantScoped} entity.
 *
 * <p>
 * Spring Data R2DBC has no tenant filter, so the adapter must route every statement through the runtime's
 * {@code R2dbcTenancy}: the injected template is read once, to confine it, and every runtime helper the adapter
 * builds afterwards reads the confined field. An entity that reaches no tenant-scoped row stays untouched.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class R2dbcTenantAdapterGeneratorTest {

    /** The constructor parameter the injected template arrives in when the adapter confines it. */
    private static final String INJECTED_TEMPLATE = "entityTemplate";

    /** The assignment confining the injected template under the row-level strategy. */
    private static final String CONFINE = "this.template = R2dbcTenancy.rowLevel(tenantContext).confine(";

    @Test
    void shouldConfineTheInjectedTemplateBeforeAnythingReadsIt() {

        final String code = generate(SoftDeleteAdapterFixtures.tenantScoped(OutputAdapterKind.R2DBC, false, false));

        assertThat(code).contains("final R2dbcEntityTemplate " + INJECTED_TEMPLATE)
            .contains("final TenantContext tenantContext")
            .contains(CONFINE + INJECTED_TEMPLATE + ");")
            .contains("private final R2dbcEntityOperations template;");
        assertThat(occurrences(code, INJECTED_TEMPLATE))
            .as("the unconfined template is read only to confine it, so no statement can run through it")
            .isEqualTo(2);
        assertThat(code.indexOf(CONFINE)).as("the field is assigned before the executor that reads through it")
            .isLessThan(code.indexOf("this.queryExecutor = new R2dbcQueryExecutor<>(template"));
    }

    @Test
    void shouldBuildEveryRuntimeHelperOverTheConfinedTemplateWhenSoftDeleting() {

        final String code = generate(SoftDeleteAdapterFixtures.tenantScoped(OutputAdapterKind.R2DBC, true, false));

        assertThat(code).contains("new R2dbcSoftDelete<>(template, AccountEntity.class)")
            .contains("new R2dbcAggregateExecutor<>(template, AccountEntity.class")
            .contains("new R2dbcConditionalWriter<>(template, AccountEntity.class")
            .doesNotContain("(" + INJECTED_TEMPLATE + ",");
    }

    @Test
    void shouldCheckTheReferencedRowIsTheCallersTenantsBeforeStoringIt() {

        final String code = generate(SoftDeleteAdapterFixtures.referencingTenantScoped(OutputAdapterKind.R2DBC));
        final String save = code.substring(code.indexOf("public Flow.Publisher<AccountEntity> save("));

        assertThat(code).as("the adapter confines its template to look the referenced row up")
            .contains(CONFINE + INJECTED_TEMPLATE + ");");
        assertThat(save).as("nothing is stored before the reference is known to be the tenant's")
            .contains("requireTenantReferences(withId).then(");
        assertThat(code).as("another tenant's row is refused as a missing one")
            .contains("private Mono<Void> requireTenantReferences(final AccountEntity row)")
            .contains("template.exists(Query.query(Criteria.where(\"id\").is(row.branchId())), BranchEntity.class)")
            .contains("new NotFoundException(\"Branch\", row.branchId())");
    }

    @Test
    void shouldRefuseStatementWithNoTenantInsteadOfReadingDefaultSchemaUnderSchemaStrategy() {

        final String code = generate(SoftDeleteAdapterFixtures.tenantScoped(OutputAdapterKind.R2DBC,
            TenantStrategyKind.SCHEMA, CrudOperationSet.all()));

        assertThat(code).contains("this.template = R2dbcTenancy.schema(tenantContext, AccountEntity.class).confine("
            + INJECTED_TEMPLATE
            + ");").doesNotContain("rowLevel(");
    }

    @Test
    void shouldLeaveAnAdapterReachingNoTenantScopedRowUnconfined() {

        final String code = generate(SoftDeleteAdapterFixtures.softDeleting(OutputAdapterKind.R2DBC, false));

        assertThat(code).contains("this.template = template;")
            .doesNotContain("TenantContext")
            .doesNotContain("R2dbcTenancy");
    }

    private static int occurrences(final String code, final String token) {

        int count = 0;
        int from = code.indexOf(token);

        while (from >= 0) {

            count++;
            from = code.indexOf(token, from + token.length());
        }
        return count;
    }

    private static String generate(final EntityMetadata metadata) {

        return new R2dbcOutputAdapterGenerator(metadata, SoftDeleteAdapterFixtures.PROCESSOR_NAME, true, true, true)
            .generate()
            .get(1)
            .toString();
    }
}
