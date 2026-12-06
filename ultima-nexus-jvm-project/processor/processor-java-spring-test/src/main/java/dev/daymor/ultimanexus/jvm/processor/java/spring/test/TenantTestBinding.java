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

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.RelationalTenantColumn;

/**
 * How a generated suite runs as a tenant, on every transport it drives.
 *
 * <p>
 * A {@code @TenantScoped} entity's rows belong to the tenant a request names. On
 * Spring Data JDBC and jOOQ a request naming none is refused
 * ({@code tenant_required}); on JPA it would read and write another tenant than
 * the one the suite looks in. A suite therefore names one tenant everywhere it
 * reaches the application: the header the HTTP transports resolve it from, the
 * {@code --tenant} option of a command, the tenant of a message, and the
 * per-thread tenant context its own seeding writes through. All of them carry the
 * same value, so what a suite seeds it also reads back.
 * </p>
 *
 * <p>
 * How an HTTP request names the tenant follows the build's
 * {@link TenantResolverOption}: the tenant header under {@code HEADER}; under
 * {@code CLAIM} the tenant is signed into the token of every request
 * ({@code ultima-nexus.tenancy.claim-name}) and no header is sent, since the
 * application never lets one stand in for the token. Every HTTP suite also checks
 * before each test that the application resolves the tenant as the build declared.
 * </p>
 *
 * <p>
 * The tenant and the header are read from the application's configuration when
 * the suite runs, never fixed at generation time: the header is
 * {@code ultima-nexus.tenancy.header-name}, and the tenant is
 * {@value #TEST_TENANT} unless the application routes tenants to schemas
 * ({@code ultima-nexus.tenancy.strategy = SCHEMA}), where the tenant names the
 * schema the suite's tables live in, {@code ultima-nexus.tenancy.default-schema}.
 * </p>
 *
 * <p>
 * An entity that is not tenant-scoped itself still runs as a tenant when it
 * references one that is: its suite seeds the referenced row first, and that row
 * belongs to a tenant.
 * </p>
 *
 * {@snippet :
 *
 * if (TenantTestBinding.applies(metadata)) {
 *
 *     TenantTestBinding.addHttpTenantSource(typeBuilder, metadata, securityRoles);
 *     typeBuilder.addMethod(TenantTestBinding.clearAfterEach());
 * }
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
// The suites' tenant source, binding and provisioning are one cohesive set of small emitters of generated members.
@SuppressWarnings("PMD.TooManyMethods")
public final class TenantTestBinding {

    /** The tenant a suite runs as under row-level tenancy. */
    public static final String TEST_TENANT = "test-tenant";

    /**
     * The tenant a suite runs as under the schema strategy: a tenant is a schema name there, so it is a plain,
     * lower-case identifier the provisioner can create, and never the application's default schema.
     */
    public static final String SCHEMA_TEST_TENANT = "test_tenant";

    /** The column a row-level tenant-scoped entity records its tenant in. */
    public static final String TENANT_COLUMN = RelationalTenantColumn.COLUMN_NAME;

    /** The name of the generated accessor returning the suite's tenant. */
    public static final String TEST_TENANT_METHOD = "testTenant";

    /** The name of the generated accessor returning the tenant header. */
    public static final String HEADER_NAME_METHOD = "tenantHeaderName";

    /** The name of the injected per-thread tenant holder. */
    public static final String TENANT_CONTEXT_FIELD = "tenantContext";

    /** The name of the injected environment the tenant settings are read from. */
    public static final String ENVIRONMENT_FIELD = "environment";

    /** The property naming the header the tenant is resolved from. */
    static final String HEADER_NAME_PROPERTY = "ultima-nexus.tenancy.header-name";

    /** The header the runtime reads when the application names none. */
    static final String DEFAULT_HEADER_NAME = "X-Tenant-Id";

    /** The property naming the tenancy strategy. */
    static final String STRATEGY_PROPERTY = "ultima-nexus.tenancy.strategy";

    /** The strategy the runtime applies when the application names none. */
    static final String DEFAULT_STRATEGY = "ROW_LEVEL";

    /** The strategy routing each tenant to its own schema. */
    static final String SCHEMA_STRATEGY = "SCHEMA";

    /** The statement returning a tenant once its schema exists. */
    private static final String RETURN_PROVISIONED = "return $N($S)";

    /** The tenant the isolation suites act as besides the suite's own, as {@code FTTenantTestBase} names it. */
    private static final String OTHER_TENANT = "globex";

    /** The default owning tenant of the isolation suites, as {@code FTTenantIsolationTest} names it. */
    private static final String OWNING_TENANT = "acme";

    /** The method of the isolation suites naming the second tenant. */
    private static final String OTHER_TENANT_METHOD = "otherTenant";

    /** The method of the isolation suites naming the owning tenant. */
    private static final String OWNING_TENANT_METHOD = "owningTenant";

    /** The injected provider of the application's tenant-schema provisioner. */
    private static final String PROVISIONER_FIELD = "tenantSchemaProvisioner";

    /** The suite's helper provisioning a tenant's schema before the tenant is named. */
    private static final String PROVISIONED_METHOD = "provisioned";

    /** Spring's lazy bean handle, absent beans included. */
    private static final ClassName OBJECT_PROVIDER
        = ClassName.get("org.springframework.beans.factory", "ObjectProvider");

    /** The application's provisioner of tenant schemas. */
    private static final ClassName TENANT_SCHEMA_PROVISIONER
        = ClassName.get("dev.daymor.ultimanexus.jvm.application.contract.tenancy", "TenantSchemaProvisioner");

    /** Spring's {@code Environment}, which a suite reads its tenant settings from. */

    private TenantTestBinding() {

        // Not instantiable
    }

    /**
     * Returns whether the entity's suites run as a tenant: it is tenant-scoped,
     * or it references an entity that is.
     *
     * @param  metadata the entity metadata
     * @return          {@code true} when the suites bind a tenant
     */
    public static boolean applies(final EntityMetadata metadata) {

        return metadata.tenantScoped()
            || metadata.properties()
                .stream()
                .anyMatch(property -> property.isRelationship()
                    && property.relationship() != null
                    && property.relationship().targetAccess().tenantScoped());
    }

    /**
     * Returns whether the entity's rows record their tenant in a column a suite
     * can assert on — a row-level tenant-scoped entity. A schema-routed entity's
     * rows carry no tenant of their own.
     *
     * @param  metadata the entity metadata
     * @return          {@code true} when the rows carry the tenant column
     */
    public static boolean recordsTenantColumn(final EntityMetadata metadata) {

        return metadata.tenantScoped() && metadata.tenantScope().emitsDiscriminatorColumn();
    }

    /**
     * Adds the injected environment and the {@code testTenant()} accessor.
     *
     * @param typeBuilder the suite under construction
     */
    public static void addTenantSource(final TypeSpec.Builder typeBuilder) {

        typeBuilder.addField(autowired(SpringTestClassNames.SPRING_ENVIRONMENT, ENVIRONMENT_FIELD));
        typeBuilder.addField(
            autowired(ParameterizedTypeName.get(OBJECT_PROVIDER, TENANT_SCHEMA_PROVISIONER), PROVISIONER_FIELD));
        typeBuilder.addMethod(accessor(TEST_TENANT_METHOD,
            "Returns the tenant the suite runs as; under the schema strategy its schema exists when this returns.\n\n"
                + "@return the tenant\n",
            CodeBlock.of("$N($L)", PROVISIONED_METHOD, tenantExpression())));
        typeBuilder.addMethod(provisioned());
    }

    /**
     * Returns the {@code otherTenant()} override of a suite that acts as a second tenant: under the schema
     * strategy the second tenant's schema exists before the suite names it.
     *
     * @return the override
     */
    public static MethodSpec provisionedOtherTenant() {

        return MethodSpec.methodBuilder(OTHER_TENANT_METHOD)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(String.class)
            .addStatement(RETURN_PROVISIONED, PROVISIONED_METHOD, OTHER_TENANT)
            .build();
    }

    /**
     * Returns the {@code owningTenant()} override of a suite that creates rows as the owning tenant: under the
     * schema strategy the owning tenant's schema exists before the suite names it.
     *
     * @return the override
     */
    public static MethodSpec provisionedOwningTenant() {

        return MethodSpec.methodBuilder(OWNING_TENANT_METHOD)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(String.class)
            .addStatement(RETURN_PROVISIONED, PROVISIONED_METHOD, OWNING_TENANT)
            .build();
    }

    // Under the schema strategy a tenant's schema has to exist, with its tables, before the tenant's first request:
    // the application's provisioner (a bean, with Flyway on the class path) creates it, once per tenant.
    private static MethodSpec provisioned() {

        return MethodSpec.methodBuilder(PROVISIONED_METHOD)
            .addModifiers(Modifier.PRIVATE)
            .returns(String.class)
            .addParameter(String.class, "tenant", Modifier.FINAL)
            .beginControlFlow("if ($S.equalsIgnoreCase($N.getProperty($S, $S)))", SCHEMA_STRATEGY, ENVIRONMENT_FIELD,
                STRATEGY_PROPERTY, DEFAULT_STRATEGY)
            .addStatement("$N.ifAvailable(provisioner -> provisioner.provision(tenant))", PROVISIONER_FIELD)
            .endControlFlow()
            .addStatement("return tenant")
            .build();
    }

    /**
     * Adds the injected environment, the {@code testTenant()} accessor and the
     * accessor naming where an HTTP request carries the tenant — the header
     * ({@code tenantHeaderName()}) or the token claim ({@code tenantClaimName()})
     * — and the {@code @BeforeEach} check that the application resolves the
     * tenant that way.
     *
     * <p>
     * Nothing is added to the suite of an entity that neither runs as a tenant
     * nor mints tokens that must name one.
     * </p>
     *
     * @param typeBuilder   the suite under construction
     * @param metadata      the entity metadata
     * @param securityRoles the resolved roles, carrying how the application
     *                      resolves the tenant
     */
    public static void addHttpTenantSource(
        final TypeSpec.Builder typeBuilder, final EntityMetadata metadata,
        final SecurityRolesResolver.SecurityRoles securityRoles) {

        if (applies(metadata) || securityRoles.tenantFromToken()) {

            addHttpTenantSource(typeBuilder, securityRoles.tenantResolver());
        }
    }

    /**
     * Adds the HTTP tenant source unconditionally.
     *
     * @param typeBuilder the suite under construction
     * @param resolver    how the application resolves the tenant
     */
    static void addHttpTenantSource(final TypeSpec.Builder typeBuilder, final TenantResolverOption resolver) {

        addTenantSource(typeBuilder);

        if (resolver.tenantFromToken()) {

            typeBuilder.addMethod(accessor(TokenTenantClaims.CLAIM_NAME_METHOD,
                "Returns the token claim the application resolves the tenant from.\n\n@return the claim\n",
                TokenTenantClaims.claimNameExpression()));
        } else {

            typeBuilder.addMethod(accessor(HEADER_NAME_METHOD,
                "Returns the header the application resolves the tenant from.\n\n@return the header\n",
                TokenTenantClaims.property(HEADER_NAME_PROPERTY, DEFAULT_HEADER_NAME)));
        }
        typeBuilder.addMethod(TokenTenantClaims.requireResolverBeforeEach(resolver));
    }

    /**
     * Adds the injected per-thread tenant holder the suite's own seeding writes
     * through, and the {@code @AfterEach} hook clearing it.
     *
     * @param typeBuilder the suite under construction
     */
    public static void addContextBinding(final TypeSpec.Builder typeBuilder) {

        typeBuilder.addField(autowired(SpringTestClassNames.TENANT_CONTEXT, TENANT_CONTEXT_FIELD));
        typeBuilder.addMethod(clearAfterEach());
    }

    /**
     * Returns the statement binding the suite's tenant on the test thread.
     *
     * @return {@code tenantContext.set(testTenant())}
     */
    public static CodeBlock bindStatement() {

        return CodeBlock.of("$N.set($N())", TENANT_CONTEXT_FIELD, TEST_TENANT_METHOD);
    }

    /**
     * Returns the {@code @BeforeEach} hook binding the suite's tenant on the test
     * thread.
     *
     * @return the hook
     */
    public static MethodSpec bindBeforeEach() {

        return MethodSpec.methodBuilder("bindTestTenant")
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(SpringTestClassNames.JUNIT_BEFORE_EACH)
            .addStatement(bindStatement())
            .build();
    }

    /**
     * Returns the {@code @BeforeEach} hook of a suite that cleans its store before
     * each test: the tenant is bound first, so the cleaning and everything the test
     * seeds after it run as the suite's tenant.
     *
     * @return the hook
     */
    public static MethodSpec bindThenCleanBeforeEach() {

        return MethodSpec.methodBuilder("setUp")
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(SpringTestClassNames.JUNIT_BEFORE_EACH)
            .addStatement(bindStatement())
            .addStatement("cleanDatabase()")
            .build();
    }

    /**
     * Returns the {@code getClient()} accessor of an HTTP suite running as a
     * tenant. Under {@code HEADER} the bound test client sends the suite's tenant
     * header on every request, so every client derived from it does too. Under
     * {@code CLAIM} it sends no tenant at all: the tenant rides in the token the
     * authenticated clients add, and a header beside it would only be checked
     * against the token.
     *
     * @param  clientField the injected test-client field
     * @param  resolver    how the application resolves the tenant
     * @return             the accessor
     */
    public static MethodSpec tenantGetClient(final String clientField, final TenantResolverOption resolver) {

        final MethodSpec.Builder method = MethodSpec.methodBuilder("getClient")
            .addModifiers(Modifier.PUBLIC)
            .returns(SpringTestClassNames.HTTP_TEST_CLIENT);

        if (resolver.tenantFromToken()) {

            return method.addStatement("return $T.of($N)", SpringTestClassNames.HTTP_TEST_CLIENTS, clientField).build();
        }
        return method
            .addStatement("return $T.of($N).mutateWithDefaultHeader($N(), $N())",
                SpringTestClassNames.HTTP_TEST_CLIENTS, clientField, HEADER_NAME_METHOD, TEST_TENANT_METHOD)
            .build();
    }

    /**
     * Returns the {@code @AfterEach} hook clearing the tenant from the test
     * thread, so a pooled thread does not carry it into the next test.
     *
     * @return the hook
     */
    public static MethodSpec clearAfterEach() {

        return MethodSpec.methodBuilder("clearTestTenant")
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(SpringTestClassNames.JUNIT_AFTER_EACH)
            .addStatement("$N.clear()", TENANT_CONTEXT_FIELD)
            .build();
    }

    /**
     * Returns the expression evaluating, over a variable named
     * {@value #ENVIRONMENT_FIELD}, to the tenant a suite runs as.
     *
     * @return the tenant expression
     */
    public static CodeBlock tenantExpression() {

        return CodeBlock.of("$S.equalsIgnoreCase($N.getProperty($S, $S)) ? $S : $S", SCHEMA_STRATEGY, ENVIRONMENT_FIELD,
            STRATEGY_PROPERTY, DEFAULT_STRATEGY, SCHEMA_TEST_TENANT, TEST_TENANT);
    }

    private static MethodSpec accessor(final String name, final String javadoc, final CodeBlock value) {

        return MethodSpec.methodBuilder(name)
            .addJavadoc(javadoc)
            .addModifiers(Modifier.PUBLIC)
            .returns(String.class)
            .addStatement("return $L", value)
            .build();
    }

    private static FieldSpec autowired(final TypeName type, final String name) {

        return FieldSpec.builder(type, name, Modifier.PRIVATE).addAnnotation(SpringTestClassNames.AUTOWIRED).build();
    }
}
