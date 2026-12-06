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

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the tenant confinement {@link JdbcOutputAdapterGenerator} emits for a {@code @TenantScoped} entity.
 *
 * <p>
 * Spring Data JDBC has no tenant filter, so the adapter must route every statement through the runtime's
 * {@code JdbcTenancy}. The cases scan the generated adapter for a path that could skip it: the injected template is
 * read once, to confine it, and every runtime helper that renders its own SQL is built confined.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class JdbcTenantAdapterGeneratorTest {

    /** The confinement every runtime helper is built with. */
    private static final String CONFINED_TO = ".confinedTo(this.tenancy)";

    /** The constructor parameter the injected template arrives in when the adapter confines it. */
    private static final String INJECTED_TEMPLATE = "aggregateTemplate";

    /** The assignment confining the injected template. */
    private static final String CONFINE = "this.template = this.tenancy.confine(";

    /** The helpers a soft-deleting entity's adapter builds: aggregate executor, conditional writer, soft delete. */
    private static final int SOFT_DELETING_HELPERS = 3;

    /** The constructions of the runtime helpers that render their own SQL. */
    private static final Pattern HELPER_CONSTRUCTION
        = Pattern.compile("this\\.(aggregateExecutor|conditionalWriter|softDelete|ownedRows) = [^;]*;", Pattern.DOTALL);

    @Test
    void shouldConfineTheInjectedTemplateBeforeAnythingReadsIt() {

        final String code = generate(SoftDeleteAdapterFixtures.tenantScoped(OutputAdapterKind.JDBC, false, false));

        assertThat(code).contains("final JdbcAggregateTemplate " + INJECTED_TEMPLATE)
            .contains("final TenantContext tenantContext")
            .contains("this.tenancy = JdbcTenancy.of(tenantContext);")
            .contains(CONFINE + INJECTED_TEMPLATE + ");");
        assertThat(occurrences(code, INJECTED_TEMPLATE))
            .as("the unconfined template is read only to confine it, so no statement can run through it")
            .isEqualTo(2);
        assertThat(code.indexOf(CONFINE)).as("the field is assigned before the executor that reads through it")
            .isLessThan(code.indexOf("this.queryExecutor = new JdbcQueryExecutor<>(template"));
    }

    @Test
    void shouldBuildEveryRuntimeHelperConfinedWhenTenantScopedAndSoftDeleting() {

        final String code = generate(SoftDeleteAdapterFixtures.tenantScoped(OutputAdapterKind.JDBC, true, false));

        assertThat(helperConstructions(code)).as("the aggregate executor, the writer and the soft delete")
            .hasSize(SOFT_DELETING_HELPERS)
            .allSatisfy(statement -> assertThat(statement).endsWith(CONFINED_TO + ';'));
    }

    @Test
    void shouldBuildOwnedRowsConfinedWhenTenantScopedAndOwned() {

        final String code = generate(SoftDeleteAdapterFixtures.tenantScoped(OutputAdapterKind.JDBC, false, true));

        assertThat(helperConstructions(code))
            .anySatisfy(statement -> assertThat(statement).startsWith("this.ownedRows"))
            .allSatisfy(statement -> assertThat(statement).endsWith(CONFINED_TO + ';'));
    }

    @Test
    void shouldCheckTheReferencedRowIsTheCallersTenantsBeforeStoringIt() {

        final String code = generate(SoftDeleteAdapterFixtures.referencingTenantScoped(OutputAdapterKind.JDBC));
        final String save = code.substring(code.indexOf("public AccountEntity save(final AccountEntity model)"));

        assertThat(code).as("the adapter confines its template to look the referenced row up")
            .contains(CONFINE + INJECTED_TEMPLATE + ");");
        assertThat(save).as("another tenant's row is refused as a missing one")
            .contains("!template.existsById(entity.getBranch().getId(), BranchEntity.class)")
            .contains("throw new NotFoundException(\"Branch\", entity.getBranch().getId())");
    }

    @Test
    void shouldLeaveAnAdapterReachingNoTenantScopedRowUnconfined() {

        final String code = generate(SoftDeleteAdapterFixtures.softDeleting(OutputAdapterKind.JDBC, false));

        assertThat(code).contains("this.template = template;")
            .doesNotContain("TenantContext")
            .doesNotContain("JdbcTenancy")
            .doesNotContain("confinedTo(");
    }

    private static List<String> helperConstructions(final String code) {

        final List<String> statements = new ArrayList<>();
        final Matcher matcher = HELPER_CONSTRUCTION.matcher(code);

        while (matcher.find()) {

            statements.add(matcher.group().replaceAll("\\s+", " ").replace(" .", "."));
        }
        return statements;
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

        return new JdbcOutputAdapterGenerator(metadata, SoftDeleteAdapterFixtures.PROCESSOR_NAME, true, true, true,
            BulkConfig.disabled()).generate().get(1).toString();
    }
}
