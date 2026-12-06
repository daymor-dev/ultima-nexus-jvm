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

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.JavaFile;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.StoreFileConfigs;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests the {@code {Entity}OwnerEraser} each owned entity contributes, per store.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class OwnerEraserGeneratorTest {

    /** Where the jOOQ code generator's tables live in the fixtures. */
    private static final ClassName TABLES = ClassName.get("com.example.jooq", "Tables");

    /** The JDBC erase call of an entity with no self-reference. */
    private static final String PLAIN_JDBC_ERASE = "return rows.eraseOwnedBy(owner)";

    /** The owned entity the fixtures declare, which the self-reference tests point back at. */
    private static final String ACCOUNT = "Account";

    /** The constructor parameter an eraser of a tenant-scoped entity receives the request's tenant through. */
    private static final String TENANT_CONTEXT_PARAM = "final TenantContext tenantContext";

    @Test
    void shouldEraseThroughTheEntityManagerOnJpa() {

        final String source = emitted(OutputAdapterKind.JPA);

        assertThat(source).contains("class AccountOwnerEraser implements OwnedEntityEraser")
            .contains("@Component")
            .contains("return \"Account\"")
            .contains("JpaOwnerErasure.erase(manager, AccountEntity.class,")
            .contains("registry.policyFor(\"Account\").orElseThrow(), owner)");
    }

    @Test
    void shouldEraseThroughTheOwnedRowsOnJdbc() {

        final String source = emitted(OutputAdapterKind.JDBC);

        assertThat(source).contains("new JdbcOwnedRows<>(operations, jdbc, AccountEntity.class, \"owner\", \"\")")
            .contains(PLAIN_JDBC_ERASE);
    }

    @Test
    void shouldDeleteOwnedRowsOfTheOwnerColumnOnJooq() {

        assertThat(emitted(OutputAdapterKind.JOOQ))
            .contains("JooqOwnedRows.erase(dsl, Tables.ACCOUNT, Tables.ACCOUNT.OWNER, owner)");
    }

    @Test
    void shouldEraseOnlyTheRequestsTenantRowsOnJdbcWhenTenantScoped() {

        final String source = emitted(SoftDeleteAdapterFixtures.tenantScoped(OutputAdapterKind.JDBC, false, true));

        assertThat(source).contains(TENANT_CONTEXT_PARAM)
            .contains(".confinedTo(JdbcTenancy.of(tenantContext))")
            .contains(PLAIN_JDBC_ERASE);
    }

    @Test
    void shouldEraseOnlyTheRequestsTenantRowsOnJooqWhenTenantScoped() {

        assertThat(emitted(SoftDeleteAdapterFixtures.tenantScoped(OutputAdapterKind.JOOQ, false, true)))
            .contains(TENANT_CONTEXT_PARAM)
            .contains("JooqOwnedRows.erase(dsl, Tables.ACCOUNT, JooqOwnedRows.scoped(Tables.ACCOUNT.OWNER, "
                + "OwnershipScope.ownedOnly(owner)).and(JooqTenancy.of(tenantContext).condition("
                + "Tables.ACCOUNT.TENANT_ID)))");
    }

    @Test
    void shouldEraseReactivelyOnR2dbc() {

        assertThat(emitted(OutputAdapterKind.R2DBC)).contains("implements ReactiveOwnedEntityEraser")
            .contains("ReactorFlow.toFlow(R2dbcOwnerErasure.erase(template, AccountEntity.class,")
            .contains("owner, List.of()))");
    }

    @Test
    void shouldNotPrecedeItselfWhenTheEntityReferencesItsOwnType() {

        final String source
            = emitted(OwnershipAdapterFixtures.ownedMetadataReferencing(OutputAdapterKind.JPA, ACCOUNT));

        assertThat(source).contains("return Set.of();").doesNotContain("Set.of(\"Account\")");
    }

    @Test
    void shouldStillPrecedeAnotherOwnedEntityItReferences() {

        final String source
            = emitted(OwnershipAdapterFixtures.ownedMetadataReferencing(OutputAdapterKind.R2DBC, ACCOUNT, "Tag"));

        assertThat(source).contains("return Set.of(\"Tag\");");
    }

    @Test
    void shouldDetachTheSelfReferenceBeforeErasingOnJpa() {

        assertThat(emitted(OwnershipAdapterFixtures.ownedMetadataReferencing(OutputAdapterKind.JPA, ACCOUNT)))
            .contains("orElseThrow(), owner, \"account\")");
    }

    @Test
    void shouldDetachTheSelfReferenceBeforeErasingOnJdbc() {

        assertThat(emitted(OwnershipAdapterFixtures.ownedMetadataReferencing(OutputAdapterKind.JDBC, ACCOUNT)))
            .contains("return rows.eraseOwnedBy(owner, \"account\")");
    }

    @Test
    void shouldKeepOtherEntityReferencesAttached() {

        assertThat(emitted(OwnershipAdapterFixtures.ownedMetadataReferencing(OutputAdapterKind.JDBC, "Tag")))
            .contains(PLAIN_JDBC_ERASE);
    }

    @Test
    void shouldEmitNothingForAnEntityThatIsNotOwned() {

        final List<JavaFile> sink = new ArrayList<>();
        final EntityMetadata plain = OwnershipAdapterFixtures.metadata(OutputAdapterKind.JPA);

        OwnerEraserGenerator.appendTo(sink, plain, OwnershipAdapterFixtures.PROCESSOR_NAME, TABLES,
            StoreFileConfigs.none());

        assertThat(sink).isEmpty();
    }

    @Test
    void shouldSkipTheJooqEraserWhileTheJooqAdapterIsNotEmitted() {

        final List<JavaFile> sink = new ArrayList<>();

        OwnerEraserGenerator.appendTo(sink, OwnershipAdapterFixtures.ownedMetadata(OutputAdapterKind.JOOQ),
            OwnershipAdapterFixtures.PROCESSOR_NAME, null, StoreFileConfigs.none());

        assertThat(sink).isEmpty();
    }

    private static String emitted(final OutputAdapterKind store) {

        return emitted(OwnershipAdapterFixtures.ownedMetadata(store));
    }

    private static String emitted(final EntityMetadata metadata) {

        return emitted(metadata, StoreFileConfigs.none());
    }

    private static String emitted(final EntityMetadata metadata, final StoreFileConfigs attachments) {

        final List<JavaFile> sink = new ArrayList<>();

        OwnerEraserGenerator.appendTo(sink, metadata, OwnershipAdapterFixtures.PROCESSOR_NAME, TABLES, attachments);

        return sink.getFirst().toString();
    }
}
