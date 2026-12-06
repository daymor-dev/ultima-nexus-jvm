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

import java.util.EnumSet;
import java.util.List;
import java.util.Map;

import com.squareup.javapoet.ClassName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.BulkDeliverySemantic;
import dev.daymor.ultimanexus.jvm.annotation.CrudOperation;
import dev.daymor.ultimanexus.jvm.annotation.CsrfMode;
import dev.daymor.ultimanexus.jvm.annotation.GraphQlOperation;
import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.DtoContext;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.GraphQlDirective;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.InputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.event.EventDeliveryPhase;
import dev.daymor.ultimanexus.jvm.processor.common.event.EventOperation;
import dev.daymor.ultimanexus.jvm.processor.common.event.EventsConfig;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityCorsConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityPreAuthConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityRoleMatrix;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests that the generated GraphQL resolver of a {@code @Secured} entity
 * guards each query, mutation and subscription with the roles of its
 * operation, and that an unsecured entity's resolver carries no guard.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class GraphQlAuthorizationTest {

    /** Source package of the fixture entity. */
    private static final String PACKAGE_NAME = "com.example";

    /** Source simple name of the fixture entity. */
    private static final String ENTITY_NAME = "Order";

    /** Canonical processor name written to {@code @Generated}. */
    private static final String PROCESSOR_NAME = "test.Processor";

    /** The UUID id type the fixture entity is keyed by. */
    private static final ClassName UUID_TYPE = ClassName.get("java.util", "UUID");

    /** The short name of the emitted guard annotation. */
    private static final String PRE_AUTHORIZE = "PreAuthorize";

    /** The guard admitting the read role, as emitted. */
    private static final String READ_GUARD = "@PreAuthorize(\"hasAnyRole('AUDITOR')\")\n    public ";

    /** The guard admitting the write role, as emitted. */
    private static final String WRITE_GUARD = "@PreAuthorize(\"hasAnyRole('CLERK')\")\n    public ";

    /** The guard admitting the delete role, as emitted. */
    private static final String DELETE_GUARD = "@PreAuthorize(\"hasAnyRole('MANAGER')\")\n    public ";

    /** The guard admitting any authenticated caller, as emitted. */
    private static final String AUTHENTICATED_GUARD = "@PreAuthorize(\"isAuthenticated()\")\n    public ";

    /** The start of the generated single-row query's signature. */
    private static final String BY_ID_QUERY = "OrderEntity order(";

    /** The start of the generated delete mutation's signature. */
    private static final String DELETE_MUTATION = "boolean deleteOrder(";

    /** The matrix naming a distinct role for each operation category. */
    private static final SecurityRoleMatrix MATRIX
        = new SecurityRoleMatrix(List.of("AUDITOR"), List.of("CLERK"), List.of("MANAGER"));

    @Test
    void shouldEmitNoGuardWhenTheEntityIsNotSecured() {

        final String code = generate(SecurityConfig.disabled());

        assertThat(code).doesNotContain(PRE_AUTHORIZE);
    }

    @Test
    void shouldGuardBothQueriesWithTheReadRoles() {

        final String code = generate(roles(MATRIX));

        assertThat(code).contains(READ_GUARD + BY_ID_QUERY).contains(READ_GUARD + "Connection<OrderEntity> orders(");
    }

    @Test
    void shouldGuardTheCountWithTheReadRolesWhenTheEntityCounts() {

        final String code = generate(roles(MATRIX));

        // A count reveals how many rows a filter matches, so it must not be open to a caller the list refuses.
        assertThat(code).contains(READ_GUARD + "long orderCount(");
    }

    @Test
    void shouldGuardCreateAndUpdateWithTheWriteRoles() {

        final String code = generate(roles(MATRIX));

        assertThat(code).contains(WRITE_GUARD + "OrderEntity createOrder(")
            .contains(WRITE_GUARD + "OrderEntity updateOrder(");
    }

    @Test
    void shouldGuardDeleteWithTheDeleteRoles() {

        final String code = generate(roles(MATRIX));

        assertThat(code).contains(DELETE_GUARD + DELETE_MUTATION);
    }

    @Test
    void shouldGuardTheSubscriptionWithTheReadRoles() {

        final String code = generate(roles(MATRIX));

        // A subscription streams every committed change, so it is a read and must not be open to a caller the
        // queries refuse.
        assertThat(code).contains(READ_GUARD + "Flux<ChangeEvent> orderChanged(");
    }

    @Test
    void shouldRequireOnlyAuthenticationWhenTheEntityNamesNoRole() {

        final String code = generate(SecurityConfig.bare());

        assertThat(code).contains(AUTHENTICATED_GUARD + BY_ID_QUERY)
            .contains(AUTHENTICATED_GUARD + DELETE_MUTATION)
            .doesNotContain("hasAnyRole");
    }

    private static String generate(final SecurityConfig security) {

        return new GraphQlControllerClassGenerator(metadata(security), QueryConfig.disabled(), PROCESSOR_NAME)
            .generate()
            .toString();
    }

    private static SecurityConfig roles(final SecurityRoleMatrix matrix) {

        return new SecurityConfig(true, matrix, SecurityPreAuthConfig.none(), false, CsrfMode.DISABLED,
            SecurityCorsConfig.inherit(), Map.of());
    }

    private static EntityMetadata metadata(final SecurityConfig security) {

        final EventsConfig events = new EventsConfig(true, EnumSet.allOf(EventOperation.class),
            EventDeliveryPhase.AFTER_COMMIT, false, false);
        final DtoContext defaults = DtoContext.DEFAULT;
        final DtoContext context = new DtoContext(defaults.dtoConfig(), defaults.naming(), security,
            defaults.observedConfig(), defaults.loggedConfig(), defaults.cachedConfig(), events);

        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY_NAME, ClassName.get(PACKAGE_NAME, ENTITY_NAME),
                ClassName.get(PACKAGE_NAME, ENTITY_NAME + "Entity"))
            .idTypeInfo(UUID_TYPE, UUID_TYPE)
            .propertyCatalog(List.of(), List.of())
            .api(CrudOperationSet.all(), "/orders")
            .persistence("orders", SourceKind.RECORD, PersistenceFlags.NONE, new InheritanceInfo("NONE", "dtype", ""),
                PersistenceConfig.EMPTY)
            .dtoContext(context)
            .adapterPlan(new AdapterPlan(EnumSet.of(InputAdapterKind.GRAPHQL), EnumSet.of(OutputAdapterKind.JPA),
                EnumSet.noneOf(CrudOperation.class), BulkDeliverySemantic.ATOMIC, null, null, null, null, null, null,
                null, new GraphQlDirective("", EnumSet.noneOf(GraphQlOperation.class), true)))
            .build();
    }
}
