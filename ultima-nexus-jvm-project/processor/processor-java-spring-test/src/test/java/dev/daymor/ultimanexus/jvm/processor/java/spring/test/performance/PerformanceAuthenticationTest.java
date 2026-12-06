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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test.performance;

import java.util.EnumSet;
import java.util.List;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.TypeSpec;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.InputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.security.OwnershipConfig;
import dev.daymor.ultimanexus.jvm.processor.common.tenancy.TenantScope;
import dev.daymor.ultimanexus.jvm.processor.common.tenancy.TenantStrategyKind;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.ControllerSurfaceFlags;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.OwnershipTestPlan;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.SecurityRolesResolver;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.TenantResolverOption;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link PerformanceAuthentication}: a generated benchmark authenticates and names its tenant exactly
 * when the generated functional suite of the same entity does, so a benchmark of a secured or token-tenant application
 * does not answer {@code 401} to every request.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class PerformanceAuthenticationTest {

    /** The id type of the entity under test. */
    private static final ClassName UUID_TYPE = ClassName.get("java.util", "UUID");

    /** The package the entity is declared in. */
    private static final String PACKAGE_NAME = "com.example";

    /** The entity under test. */
    private static final String ENTITY_NAME = "Ticket";

    /** The method every authenticated benchmark overrides to register the token decoder. */
    private static final String CONFIGURATIONS = "getExtraConfigurations";

    /** The method every authenticated or tenant-bound benchmark overrides to send its headers. */
    private static final String HEADERS = "getDefaultRequestHeaders";

    /** The configuration registering the decoder of the benchmark tokens. */
    private static final String DECODER_CONFIGURATION = "SecuredFtTestConfig.class";

    /** The header carrying the token of a secured entity's benchmark. */
    private static final String BEARER_HEADER
        = "\"Authorization\", \"Bearer \" + benchmarkTokens().mintForRoles(\"USER\")";

    /** The tenant header a header-resolved benchmark names by default. */
    private static final String TENANT_HEADER_DEFAULT = "X-Tenant-Id";

    /** The property naming the tenant header. */
    private static final String TENANT_HEADER_PROPERTY = "ultima-nexus.tenancy.header-name";

    /** The role the secured entities declare. */
    private static final List<String> USER = List.of("USER");

    @Test
    void shouldAddNothingWhenEntityIsNeitherSecuredNorTenantScoped() {

        final String source = render(null, false, TenantResolverOption.HEADER, OwnershipTestPlan.none());

        assertThat(source).doesNotContain(CONFIGURATIONS).doesNotContain(HEADERS);
    }

    @Test
    void shouldRegisterTheDecoderAndSendBearerTokenWhenEntityIsSecured() {

        final String source = render(null, true, TenantResolverOption.HEADER, OwnershipTestPlan.none());

        assertThat(source).contains("Class<?>[] " + CONFIGURATIONS + "()")
            .contains(DECODER_CONFIGURATION)
            .contains(BEARER_HEADER)
            .doesNotContain(TENANT_HEADER_DEFAULT);
    }

    @Test
    void shouldSendOnlyTheTenantHeaderWhenEntityIsTenantScopedAndNothingIsSecured() {

        final String source
            = render(TenantStrategyKind.ROW_LEVEL, false, TenantResolverOption.HEADER, OwnershipTestPlan.none());

        assertThat(source).contains(HEADERS)
            .contains(TENANT_HEADER_PROPERTY)
            .doesNotContain("Authorization")
            .doesNotContain(CONFIGURATIONS);
    }

    @Test
    void shouldSendTheTenantHeaderAndTheTokenWhenSecuredEntityIsTenantScoped() {

        final String source
            = render(TenantStrategyKind.ROW_LEVEL, true, TenantResolverOption.HEADER, OwnershipTestPlan.none());

        assertThat(source).contains(TENANT_HEADER_PROPERTY).contains(BEARER_HEADER).contains(DECODER_CONFIGURATION);
    }

    @Test
    void shouldSignTheTenantIntoTheTokenAndSendNoTenantHeaderWhenTheTenantComesFromTheToken() {

        final String source
            = render(TenantStrategyKind.ROW_LEVEL, false, TenantResolverOption.CLAIM, OwnershipTestPlan.none());

        assertThat(source).contains(DECODER_CONFIGURATION)
            .contains(
                "benchmarkTokens().mintWithClaims(Map.of(environment.getProperty(\"ultima-nexus.tenancy.claim-name\"")
            .doesNotContain("header-name")
            .doesNotContain(TENANT_HEADER_DEFAULT);
    }

    @Test
    void shouldMintForTheOwningSubjectWhenEntityNarrowsItsRows() {

        final String source
            = render(null, false, TenantResolverOption.HEADER, new OwnershipTestPlan(true, "owner", "ft-owner", false));

        assertThat(source).contains(DECODER_CONFIGURATION)
            .contains("benchmarkTokens().mintForSubject(\"ft-owner\", \"USER\")");
    }

    private static String render(
        final TenantStrategyKind tenancy, final boolean secured, final TenantResolverOption resolver,
        final OwnershipTestPlan ownership) {

        final TypeSpec.Builder type = TypeSpec.classBuilder("TicketPT").addModifiers(Modifier.PUBLIC);
        final SecurityRolesResolver.SecurityRoles roles
            = new SecurityRolesResolver.SecurityRoles(roles(secured), List.of(), List.of(), secured, resolver);

        PerformanceAuthentication.addTo(type, metadata(tenancy), flags(secured), roles, ownership);
        return JavaFile.builder(PACKAGE_NAME, type.build()).build().toString();
    }

    private static List<String> roles(final boolean secured) {

        if (secured) {

            return USER;
        }
        return List.of();
    }

    private static ControllerSurfaceFlags flags(final boolean secured) {

        return new ControllerSurfaceFlags(ControllerSurfaceFlags.Reads.NONE, ControllerSurfaceFlags.Queries.NONE,
            ControllerSurfaceFlags.Writes.NONE, ControllerSurfaceFlags.Bulk.NONE,
            new ControllerSurfaceFlags.Contract(secured, false, false, false, false),
            ControllerSurfaceFlags.Behaviour.NONE, ControllerSurfaceFlags.Classpath.NONE);
    }

    private static EntityMetadata metadata(final TenantStrategyKind strategy) {

        final TenantScope scope;

        if (strategy == null) {

            scope = TenantScope.NONE;
        } else {

            scope = TenantScope.of(true, strategy);
        }
        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY_NAME, ClassName.get(PACKAGE_NAME, ENTITY_NAME),
                ClassName.get(PACKAGE_NAME, ENTITY_NAME + "Entity"))
            .idTypeInfo(UUID_TYPE, UUID_TYPE)
            .propertyCatalog(List.of(), List.of())
            .api(CrudOperationSet.all(), "/tickets")
            .persistence("ticket", SourceKind.RECORD,
                new PersistenceFlags(false, false, false, scope, OwnershipConfig.none()),
                new InheritanceInfo("NONE", "dtype", ""), PersistenceConfig.EMPTY)
            .adapterPlan(new AdapterPlan(EnumSet.of(InputAdapterKind.REST), EnumSet.of(OutputAdapterKind.JPA)))
            .build();
    }
}
