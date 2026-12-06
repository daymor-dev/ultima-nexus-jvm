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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import dev.daymor.ultimanexus.jvm.processor.common.testing.CompilationPaths;
import dev.daymor.ultimanexus.jvm.processor.common.testing.CompilationResult;
import dev.daymor.ultimanexus.jvm.processor.common.testing.ProcessorCompilation;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests proving the generated suites of a {@code @TenantScoped}
 * entity run as a tenant on every transport they drive, and mix in the
 * two-tenant isolation suites.
 *
 * <p>
 * Without the binding a suite on Spring Data JDBC or jOOQ is refused with
 * {@code tenant_required} on its first request, and a JPA suite seeds and reads
 * another tenant than the one its requests name. Each test compiles one entity
 * through the processor and reads the generated source.
 * </p>
 *
 * <p>
 * The build declares how the application resolves the tenant
 * ({@code -Aultimanexus.tenancy.resolver}): by default the suites name it in the
 * tenant header; under {@code CLAIM} they keep the security chain on and sign the
 * tenant into the token of every request, the isolation suites included, and send
 * no header. Every HTTP suite fails before its first test when the application
 * resolves the tenant another way.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class GenerateTestsTenantBindingIT {

    /** The package the entities are declared in. */
    private static final String PACKAGE_PATH = "test/model";

    /** The statement binding the tenant on the test thread. */
    private static final String BIND = "tenantContext.set(testTenant());";

    /** The tenant header every HTTP request of the suite carries. */
    private static final String HEADER = ".mutateWithDefaultHeader(tenantHeaderName(), testTenant())";

    /** The configured header the tenant is read from. */
    private static final String HEADER_PROPERTY
        = "environment.getProperty(\"ultima-nexus.tenancy.header-name\", " + "\"X-Tenant-Id\")";

    /** The rule choosing the tenant: a schema-named tenant under schema routing, the test tenant otherwise. */
    private static final String TENANT_RULE = "\"SCHEMA\".equalsIgnoreCase(environment.getProperty("
        + "\"ultima-nexus.tenancy.strategy\", \"ROW_LEVEL\")) ? \"test_tenant\" : \"test-tenant\"";

    /** The suite's tenant is provisioned, and so is the second tenant of the isolation suites. */
    private static final String PROVISIONED = "return provisioned(";

    /** The accessor body naming the suite's tenant. */
    private static final String RETURN_TENANT = "return testTenant();";

    /** The accessor body naming the tenant column. */
    private static final String RETURN_COLUMN = "return \"tenant_id\";";

    /** The extension of a Java source. */
    private static final String JAVA = ".java";

    /** The row-level tenant scope. */
    private static final String TENANT_SCOPED = "@TenantScoped\n";

    /** The one plain component every entity declares. */
    private static final String LABEL = "String label";

    /** The imports of a relationship component. */
    private static final String RELATIONSHIP_IMPORTS = "import dev.daymor.ultimanexus.jvm.annotation.Relationship;\n"
        + "import dev.daymor.ultimanexus.jvm.annotation.RelationshipType;\n";

    /** The processor option declaring how the application resolves the tenant. */
    private static final String RESOLVER_OPTION = "ultimanexus.tenancy.resolver";

    /** The compilation of a build whose application reads the tenant from the token. */
    private static final ProcessorCompilation CLAIM_BUILD
        = GenerateTestsProcessorBundleIT.GENERATE_TESTS.withOption(RESOLVER_OPTION, "CLAIM");

    /** The resolver the application runs with, read when the suite runs. */
    private static final String CONFIGURED_RESOLVER
        = "environment.getProperty(\"ultima-nexus.tenancy.resolver\", \"HEADER\"));";

    /** The command-line suite's tenant accessor. */
    private static final String CLI_TENANT = "public String getTenant()";

    /** The messaging suite's tenant accessor. */
    private static final String MESSAGE_TENANT = "public String getMessageTenant()";

    /** The check that the application resolves the tenant from the header, as the suite was generated for. */
    private static final String HEADER_GUARD = "TenantResolverGuard.require(\"HEADER\", " + CONFIGURED_RESOLVER;

    /** The check that the application reads the tenant from the token, as the suite was generated for. */
    private static final String CLAIM_GUARD = "TenantResolverGuard.require(\"CLAIM\", " + CONFIGURED_RESOLVER;

    /** The configured claim the tenant is signed into. */
    private static final String CLAIM_PROPERTY
        = "environment.getProperty(\"ultima-nexus.tenancy.claim-name\", \"tenant_id\")";

    /** The caller's token, minted for whichever tenant a request acts for. */
    private static final String CALLER_TOKEN
        = "return jwtTestFactory.mintWithClaims(Map.of(tenantClaimName(), tenant), \"USER\");";

    /** The behaviour requests carry the token minted for the suite's own tenant. */
    private static final String OWN_TENANT_REQUESTS = "return getClient().mutateWithDefaultHeader(\"Authorization\", "
        + "\"Bearer \" + callerToken(testTenant()));";

    /** The token every role-asserting request carries names the suite's tenant too. */
    private static final String ROLE_TOKEN
        = "return jwtTestFactory.mintWithClaims(Map.of(tenantClaimName(), testTenant()), role);";

    /** The security chain stays on. */
    private static final String CHAIN_ON = "ultima-nexus.security.filter-chain.enabled=true";

    /** The test configuration verifying the minted tokens. */
    private static final String TOKEN_CONFIG = "SecuredFtTestConfig.class";

    /** The accessor naming the tenant header. */
    private static final String HEADER_ACCESSOR = "tenantHeaderName";

    /** The imports of the command-line, messaging and GraphQL surfaces. */
    private static final String TRANSPORT_IMPORTS = "import dev.daymor.ultimanexus.jvm.annotation.ExposeCli;\n"
        + "import dev.daymor.ultimanexus.jvm.annotation.ExposeGraphQl;\n"
        + "import dev.daymor.ultimanexus.jvm.annotation.ExposeMessaging;\n"
        + "import dev.daymor.ultimanexus.jvm.annotation.ExposeRest;\n";

    /** The command-line, messaging and GraphQL surfaces of a tenant-scoped entity. */
    private static final String TRANSPORTS
        = "@TenantScoped\n@ExposeRest\n@ExposeCli(command = \"booking\")\n@ExposeMessaging\n@ExposeGraphQl\n";

    /** Fixture name {@value}. */
    private static final String BOOKING = "Booking";

    /** Fixture name {@value}. */
    private static final String BOOKING_CLI_FT = "BookingCliFT";

    /** Fixture name {@value}. */
    private static final String BOOKING_GRAPHQL_FT = "BookingGraphQlFT";

    /** Fixture name {@value}. */
    private static final String BOOKING_MESSAGING_FT = "BookingMessagingFT";

    /** Fixture name {@value}. */
    private static final String TICKET = "Ticket";

    /** Fixture name {@value}. */
    private static final String TICKET_FT = "TicketFT";

    /** Fixture name {@value}. */
    private static final String WIDGET = "Widget";

    /** Fixture name {@value}. */
    private static final String WIDGET_FT = "WidgetFT";

    /** Fixture name {@value}. */
    private static final String TOKEN_FACTORY = "jwtTestFactory";

    /** Fixture name {@value}. */
    private static final String TENANT_CONTEXT = "tenantContext";

    /** The list isolation suite. */
    private static final String LIST_ISOLATION = "FTTenantIsolationTest";

    /** The by-id isolation suites. */
    private static final String[] BY_ID_ISOLATION = {
        "FTTenantReadIsolationTest", "FTTenantUpdateIsolationTest", "FTTenantDeleteIsolationTest"
    };

    @Test
    @DisplayName("A JPA tenant-scoped entity's REST suite runs as the configured tenant and proves isolation")
    void shouldBindTenantAndMixIsolationSuitesWhenJpaEntityIsTenantScoped(@TempDir final Path tempDir)
        throws IOException {

        // Arrange
        final CompilationPaths paths = CompilationPaths.under(tempDir);

        // Act
        compile(paths, TICKET, TENANT_SCOPED, "");
        final String suite = generated(paths, TICKET_FT);

        // Assert
        assertThat(suite)
            .contains(BIND, HEADER, HEADER_PROPERTY, TENANT_RULE, "tenantContext.clear();", LIST_ISOLATION,
                HEADER_GUARD)
            .contains(BY_ID_ISOLATION)
            .doesNotContain(CLAIM_PROPERTY, "callerToken");
        assertThat(beforeEachOf(suite)).as("the tenant is bound before the store is cleaned")
            .containsSubsequence(BIND, "cleanDatabase();");
    }

    @Test
    @DisplayName("A Spring Data JDBC tenant-scoped entity's suite runs as a tenant")
    void shouldBindTenantWhenJdbcEntityIsTenantScoped(@TempDir final Path tempDir) throws IOException {

        // Arrange
        final CompilationPaths paths = CompilationPaths.under(tempDir);

        // Act
        compile(paths, "Branch", "@TenantScoped\n@PersistJdbc\n",
            "import dev.daymor.ultimanexus.jvm.annotation.PersistJdbc;\n");

        // Assert
        assertThat(generated(paths, "BranchFT")).contains(BIND, HEADER, LIST_ISOLATION).contains(BY_ID_ISOLATION);
    }

    @Test
    @DisplayName("A jOOQ tenant-scoped entity's suite runs as a tenant")
    void shouldBindTenantWhenJooqEntityIsTenantScoped(@TempDir final Path tempDir) throws IOException {

        // Arrange
        final CompilationPaths paths = CompilationPaths.under(tempDir);

        // Act
        compile(paths, "Ledger", "@TenantScoped\n@PersistJooq\n",
            "import dev.daymor.ultimanexus.jvm.annotation.PersistJooq;\n");

        // Assert
        assertThat(generated(paths, "LedgerFT")).contains(BIND, HEADER, LIST_ISOLATION).contains(BY_ID_ISOLATION);
    }

    @Test
    @DisplayName("A schema-routed entity's suite provisions its tenant's schema and asks a second, provisioned tenant")
    void shouldProvisionTenantsAndMixIsolationSuitesWhenTenantsAreSchemas(@TempDir final Path tempDir)
        throws IOException {

        // Arrange
        final CompilationPaths paths = CompilationPaths.under(tempDir);

        // Act
        compile(paths, "Archive", "@TenantScoped(strategy = \"SCHEMA\")\n", "");

        // Assert
        assertThat(generated(paths, "ArchiveFT")).contains(BIND, HEADER, TENANT_RULE, PROVISIONED + "\"globex\")")
            .contains("ObjectProvider<TenantSchemaProvisioner> tenantSchemaProvisioner")
            .contains("tenantSchemaProvisioner.ifAvailable(provisioner -> provisioner.provision(tenant))");
    }

    @Test
    @DisplayName("The command-line, messaging and GraphQL suites of a tenant-scoped entity name the tenant")
    void shouldNameTenantOnEveryTransportWhenEntityIsTenantScoped(@TempDir final Path tempDir) throws IOException {

        // Arrange
        final CompilationPaths paths = CompilationPaths.under(tempDir);

        // Act
        compile(paths, BOOKING, TRANSPORTS, TRANSPORT_IMPORTS);

        // Assert
        assertThat(generated(paths, BOOKING_CLI_FT)).contains(CLI_TENANT, RETURN_TENANT, RETURN_COLUMN);
        assertThat(generated(paths, BOOKING_MESSAGING_FT)).contains(MESSAGE_TENANT, RETURN_TENANT, RETURN_COLUMN);
        // The GraphQL suite drives the real server: the mock transport would run no servlet filter, so the tenant
        // filter would never read the header. The application secures nothing, so the chain is off for it.
        assertThat(generated(paths, BOOKING_GRAPHQL_FT)).contains(".header(tenantHeaderName(), testTenant())",
            "webEnvironment = WebEnvironment.RANDOM_PORT", "ultima-nexus.security.filter-chain.enabled=false");
    }

    @Test
    @DisplayName("An entity outside any tenant runs as one when it references a tenant-scoped entity")
    void shouldBindTenantWhenEntityReferencesTenantScopedEntity(@TempDir final Path tempDir) throws IOException {

        // Arrange
        final CompilationPaths paths = CompilationPaths.under(tempDir);
        final Path depot = paths.writeSource(PACKAGE_PATH + "/Depot" + JAVA, source("Depot", TENANT_SCOPED, "", LABEL));
        final Path parcel
            = paths.writeSource(PACKAGE_PATH + "/Parcel" + JAVA, source("Parcel", "", RELATIONSHIP_IMPORTS,
                "String label, @Relationship(type = RelationshipType.MANY_TO_ONE) @Nullable Depot depot"));

        // Act
        GenerateTestsProcessorBundleIT.GENERATE_TESTS.compile(paths, depot, parcel);

        // Assert
        assertThat(generated(paths, "ParcelFT")).contains(BIND, HEADER).doesNotContain(LIST_ISOLATION);
    }

    @Test
    @DisplayName("An entity outside any tenant binds none")
    void shouldBindNoTenantWhenEntityIsNotTenantScoped(@TempDir final Path tempDir) throws IOException {

        // Arrange
        final CompilationPaths paths = CompilationPaths.under(tempDir);

        // Act
        compile(paths, WIDGET, "", "");

        // Assert
        assertThat(generated(paths, WIDGET_FT)).doesNotContain(TENANT_CONTEXT, HEADER_ACCESSOR, LIST_ISOLATION);
    }

    @Test
    @DisplayName("Under the claim resolver a tenant-scoped entity's REST suite signs its tenant into every token")
    void shouldSignTenantIntoEveryTokenAndSendNoTenantHeaderWhenTenantIsReadFromToken(@TempDir final Path tempDir)
        throws IOException {

        // Arrange
        final CompilationPaths paths = CompilationPaths.under(tempDir);

        // Act
        compile(CLAIM_BUILD, paths, TICKET, TENANT_SCOPED, "");
        final String suite = generated(paths, TICKET_FT);

        // Assert — the chain stays on although nothing declares a role, the outsider acts through its own token,
        // and no request names the tenant in a header the application would only check against the token.
        assertThat(suite)
            .contains(CHAIN_ON, TOKEN_CONFIG, CLAIM_PROPERTY, CALLER_TOKEN, OWN_TENANT_REQUESTS, ROLE_TOKEN,
                CLAIM_GUARD, BIND, LIST_ISOLATION)
            .contains(BY_ID_ISOLATION)
            .contains("public HttpTestClient requestClientAsTenant(final String tenant)",
                "return getClient().mutateWithDefaultHeader(\"Authorization\", \"Bearer \" + callerToken(tenant));",
                "return HttpTestClients.of(client);")
            .doesNotContain(HEADER, HEADER_ACCESSOR, "filter-chain.enabled=false");
    }

    @Test
    @DisplayName("Under the claim resolver an entity outside any tenant still names one in its token")
    void shouldNameTenantInTokenWhenEntityOutsideAnyTenantRunsUnderClaimResolver(@TempDir final Path tempDir)
        throws IOException {

        // Arrange
        final CompilationPaths paths = CompilationPaths.under(tempDir);

        // Act
        compile(CLAIM_BUILD, paths, WIDGET, "", "");

        // Assert — the application refuses a token naming no tenant, whatever entity the request reaches.
        assertThat(generated(paths, WIDGET_FT)).contains(CHAIN_ON, TOKEN_CONFIG, CALLER_TOKEN, CLAIM_GUARD)
            .doesNotContain(TENANT_CONTEXT, HEADER_ACCESSOR, LIST_ISOLATION, "requestClientAsTenant");
    }

    @Test
    @DisplayName("Under the claim resolver the GraphQL suite signs its tenant, the command and message suites name it")
    void shouldSignTenantIntoGraphQlTokenAndKeepCommandAndMessageTenantWhenTenantIsReadFromToken(
        @TempDir final Path tempDir)
        throws IOException {

        // Arrange
        final CompilationPaths paths = CompilationPaths.under(tempDir);

        // Act
        compile(CLAIM_BUILD, paths, BOOKING, TRANSPORTS, TRANSPORT_IMPORTS);

        // Assert — a command and a message carry their tenant themselves and authenticate as the configured
        // principal, never with a token, so the resolver does not reach them.
        assertThat(generated(paths, BOOKING_GRAPHQL_FT))
            .contains("jwtTestFactory.mintWithClaims(Map.of(tenantClaimName(), testTenant()), \"USER\")", CHAIN_ON,
                CLAIM_GUARD)
            .doesNotContain(HEADER_ACCESSOR);
        assertThat(generated(paths, BOOKING_CLI_FT)).contains(CLI_TENANT, RETURN_TENANT).doesNotContain(TOKEN_FACTORY);
        assertThat(generated(paths, BOOKING_MESSAGING_FT)).contains(MESSAGE_TENANT, RETURN_TENANT)
            .doesNotContain(TOKEN_FACTORY);
    }

    @Test
    @DisplayName("A tenant-resolver option naming no resolver fails the build")
    void shouldFailBuildNamingTheValueWhenResolverOptionNamesNoResolver(@TempDir final Path tempDir)
        throws IOException {

        // Arrange
        final CompilationPaths paths = CompilationPaths.under(tempDir);
        final Path ticket
            = paths.writeSource(PACKAGE_PATH + "/Ticket" + JAVA, source(TICKET, TENANT_SCOPED, "", LABEL));

        // Act
        final CompilationResult result
            = GenerateTestsProcessorBundleIT.GENERATE_TESTS.withOption(RESOLVER_OPTION, "CLAIMS")
                .compile(paths, ticket);

        // Assert
        assertThat(result.errors()).anyMatch(error -> error.contains("-Aultimanexus.tenancy.resolver=CLAIMS"));
    }

    private static
        void compile(final CompilationPaths paths, final String name, final String annotations, final String imports)
            throws IOException {

        compile(GenerateTestsProcessorBundleIT.GENERATE_TESTS, paths, name, annotations, imports);
    }

    private static void compile(
        final ProcessorCompilation build, final CompilationPaths paths, final String name, final String annotations,
        final String imports)
        throws IOException {

        build.compile(paths,
            paths.writeSource(PACKAGE_PATH + "/" + name + JAVA, source(name, annotations, imports, LABEL)));
    }

    private static
        String source(final String name, final String annotations, final String imports, final String components) {

        return "package test.model;\n"
            + "\n"
            + "import java.util.UUID;\n"
            + "import org.jspecify.annotations.Nullable;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.TenantScoped;\n"
            + imports
            + "\n"
            + "@GenerateDto(mode = GenerateDtoMode.NONE)\n"
            + "@GenerateStack\n"
            + "@GenerateTests\n"
            + annotations
            + "public record "
            + name
            + "(@Nullable UUID id, "
            + components
            + ") {}\n";
    }

    private static String generated(final CompilationPaths paths, final String className) throws IOException {

        return Files.readString(paths.generated(PACKAGE_PATH + "/" + className + JAVA));
    }

    private static String beforeEachOf(final String source) {

        return source.substring(source.indexOf("public void setUp()"));
    }
}
