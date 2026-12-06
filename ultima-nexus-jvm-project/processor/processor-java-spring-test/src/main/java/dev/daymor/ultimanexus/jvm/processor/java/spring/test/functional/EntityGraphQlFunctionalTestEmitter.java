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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test.functional;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeSpec;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryConfig;
import dev.daymor.ultimanexus.jvm.processor.java.graphql.GraphQlQuerySurface;
import dev.daymor.ultimanexus.jvm.processor.java.graphql.GraphQlSurface;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.EmitterSupport;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.GenerateTestsConfig;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.SecurityRolesResolver;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.SpringTestClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.SuiteWebStack;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.TenantTestBinding;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.TokenTenantClaims;

/**
 * Emits the generated GraphQL functional suite for an entity exposing a
 * GraphQL surface.
 *
 * <p>
 * The emitted class carries only accessors; every assertion comes from
 * the hand-written {@code FTGraphQlReadTest} mixin, so what the suite
 * checks is itself reviewable rather than buried in generator strings.
 * </p>
 *
 * <p>
 * A list query that takes a filter also mixes in
 * {@code FTGraphQlFilterTest}, whose operator and count assertions are
 * gated the way the REST filter suite's are — the count assertions in
 * {@code FTGraphQlCountTest}, mixed in when the count is published — and a
 * published create
 * mutation mixes in {@code FTGraphQlWriteTest}, which round-trips every
 * input field through the create and update mutations.
 * </p>
 *
 * <p>
 * In an application that secures anything, the framework's filter chain
 * requires a credential on every request and a {@code @Secured} entity's
 * resolver requires its read roles. The suite then drives a real server
 * rather than the mock transport, which never passes a request through the
 * filter chain and so would never authenticate the token, and presents a
 * bearer token carrying every role the entity declares.
 * </p>
 *
 * <p>
 * A suite naming its tenant in a header drives the real server too, on
 * either stack, as the REST functional suites do: the application reads
 * the header in a request filter, and the mock transport Spring Boot binds
 * to a servlet application without a {@code MockMvc} bean runs no servlet
 * filter, so the header would never be read and every read and write of a
 * tenant-scoped entity would be refused as naming no tenant. An
 * application that secures nothing switches the security chain off for
 * the suite, as its REST suites do.
 * </p>
 *
 * {@snippet :
 *
 * JavaFile file = EntityGraphQlFunctionalTestEmitter.emit(metadata, queryConfig, "proc.Name", profile, roles);
 * }
 *
 * @author Malcolm Rozé
 * @see    SpringTestClassNames
 * @since  0.9.0
 */
public final class EntityGraphQlFunctionalTestEmitter {

    /** Suffix forming the generated suite's class name. */
    private static final String SUFFIX = "GraphQlFT";

    /** The tester field the suite drives the endpoint through. */
    private static final String TESTER_FIELD = "graphQlTester";

    /** The token-factory field an authenticated suite mints its credential with. */
    private static final String TOKEN_FACTORY_FIELD = "jwtTestFactory";

    /** The accessor handing the mixin its tester. */
    private static final String TESTER_ACCESSOR = "getGraphQlTester";

    /** The {@code value} annotation-member name. */
    private static final String VALUE_MEMBER = "value";

    /** Keeps the framework's filter chain on, so the suite authenticates as a real client would. */
    private static final String CHAIN_ENABLED_PROPERTY = "ultima-nexus.security.filter-chain.enabled=true";

    private EntityGraphQlFunctionalTestEmitter() {

        // Not instantiable
    }

    /**
     * Emits the suite, or {@code null} when the entity exposes no
     * GraphQL surface with a collection read to assert against.
     *
     * @param  metadata      the entity metadata.
     * @param  queryConfig   the entity's resolved query configuration.
     * @param  processorName the canonical processor name.
     * @param  profile       the test profile the suite activates.
     * @param  securityRoles the resolved roles, carrying whether the
     *                       application secures anything at all.
     * @return               the generated file, or {@code null}.
     */
    public static @Nullable JavaFile emit(
        final EntityMetadata metadata, final QueryConfig queryConfig, final String processorName,
        final GenerateTestsConfig.TestProfileConfig profile, final SecurityRolesResolver.SecurityRoles securityRoles) {

        if (!applies(metadata)) {

            return null;
        }
        final ClassName entityType = metadata.entityTypeName();
        final GraphQlSurface surface = new GraphQlSurface(metadata);
        final boolean authenticated = securityRoles.applicationSecured();
        // Under the claim resolver the tenant rides in the token alone, so no document names it in a header.
        final boolean tenantHeader = TenantTestBinding.applies(metadata) && !securityRoles.tenantFromToken();

        final TypeSpec.Builder typeBuilder = TypeSpec.classBuilder(metadata.entitySimpleName() + SUFFIX)
            .addJavadoc("Functional test for {@link $T} driven over the GraphQL transport.\n", entityType)
            .addModifiers(Modifier.PUBLIC, Modifier.FINAL)
            .addAnnotation(
                springBootTest(SuiteWebStack.servingEntity(metadata.adapterPlan()), authenticated || tenantHeader))
            .addAnnotation(GraphQlTestClassNames.AUTO_CONFIGURE_GRAPHQL_TESTER)
            .addAnnotation(SecuredAccessMethods.importAnnotation(securityRoles, VALUE_MEMBER))
            .addAnnotation(EmitterSupport.generatedAnnotation(processorName))
            .addSuperinterface(GraphQlTestClassNames.FT_GRAPHQL_READ_TEST)
            .addField(autowired(GraphQlTestClassNames.HTTP_GRAPHQL_TESTER, TESTER_FIELD))
            .addMethod(stringGetter("getListFieldName", surface.listFieldName()))
            .addMethod(stringGetter("getGraphQlTypeName", surface.typeName()));
        addWritingSuites(typeBuilder, surface, GraphQlQuerySurface.of(surface, queryConfig));

        TenantTestBinding.addHttpTenantSource(typeBuilder, metadata, securityRoles);

        if (authenticated) {

            typeBuilder
                .addAnnotation(AnnotationSpec.builder(SpringTestClassNames.TEST_PROPERTY_SOURCE)
                    .addMember("properties", "$S", CHAIN_ENABLED_PROPERTY)
                    .build())
                .addField(autowired(SpringTestClassNames.JWT_TEST_FACTORY, TOKEN_FACTORY_FIELD))
                .addMethod(authenticatedTesterGetter(securityRoles, tenantHeader));
        } else {

            // Keyed on the application, as the REST suites do: the chain is application-wide and on by default,
            // so the real server a tenant-scoped suite drives would refuse every document of an application that
            // secures nothing.
            typeBuilder.addAnnotation(SecuredAccessMethods.chainDisabledPropertySource())
                .addMethod(testerGetter(tenantHeader));
        }
        EmitterSupport.applyProfile(typeBuilder, EmitterSupport.TestTier.FUNCTIONAL, profile);
        return JavaFile.builder(entityType.packageName(), typeBuilder.build())
            .indent(EmitterSupport.INDENT)
            .skipJavaLangImports(true)
            .build();
    }

    /**
     * Returns whether the GraphQL read suite applies.
     *
     * @param  metadata the entity metadata.
     * @return          {@code true} when a GraphQL collection read is
     *                  published.
     */
    public static boolean applies(final EntityMetadata metadata) {

        return metadata.adapterPlan().hasGraphQlInput() && metadata.operations().hasFindAll();
    }

    private static AnnotationSpec springBootTest(final SuiteWebStack stack, final boolean realServer) {

        if (realServer) {

            return stack.springBootTestOnRandomPort().build();
        }
        return stack.springBootTest().build();
    }

    private static FieldSpec autowired(final ClassName type, final String name) {

        return FieldSpec.builder(type, name, Modifier.PRIVATE).addAnnotation(SpringTestClassNames.AUTOWIRED).build();
    }

    /**
     * Mixes in the suites that write their own rows — the filter and count
     * suite and the create/update round trip — naming the mutations they
     * share once for both.
     *
     * @param typeBuilder  the generated suite.
     * @param surface      the entity's GraphQL surface.
     * @param querySurface the filter and count the surface publishes.
     */
    private static void addWritingSuites(
        final TypeSpec.Builder typeBuilder, final GraphQlSurface surface, final GraphQlQuerySurface querySurface) {

        final boolean filters = GraphQlFilterAccessMethods.applies(surface, querySurface);
        final boolean writes = GraphQlWriteAccessMethods.applies(surface);

        if (filters) {

            GraphQlFilterAccessMethods.addAll(typeBuilder, surface, querySurface);
        }

        if (writes) {

            typeBuilder.addSuperinterface(GraphQlTestClassNames.FT_GRAPHQL_WRITE_TEST);
            GraphQlWriteAccessMethods.addAll(typeBuilder, surface);
        }

        if (filters || writes) {

            GraphQlSeedSupport.addMutationNames(typeBuilder, surface);
        }
    }

    // A tenant-scoped entity's resolvers read and write the tenant the request names, so every document the
    // suite sends carries the suite's tenant, beside its credentials when the application is secured.
    private static MethodSpec testerGetter(final boolean tenantBound) {

        if (tenantBound) {

            return testerAccessor().addStatement("return $N.mutate()$L.build()", TESTER_FIELD, tenantHeader()).build();
        }
        return testerAccessor().addStatement("return $N", TESTER_FIELD).build();
    }

    private static CodeBlock tenantHeaderIf(final boolean tenantBound) {

        if (tenantBound) {

            return tenantHeader();
        }
        return CodeBlock.of("");
    }

    private static CodeBlock tenantHeader() {

        return CodeBlock.of(".header($N(), $N())", TenantTestBinding.HEADER_NAME_METHOD,
            TenantTestBinding.TEST_TENANT_METHOD);
    }

    private static MethodSpec authenticatedTesterGetter(
        final SecurityRolesResolver.SecurityRoles securityRoles, final boolean tenantBound) {

        final CodeBlock.Builder roleArguments = CodeBlock.builder();
        String separator = "";

        if (securityRoles.tenantFromToken()) {

            roleArguments.add(TokenTenantClaims.ownTenantClaims());
            separator = ", ";
        }

        for (final String role: securityRoles.allRoles()) {

            roleArguments.add("$L$S", separator, role);
            separator = ", ";
        }
        final String factoryMethod;

        if (securityRoles.tenantFromToken()) {

            factoryMethod = "mintWithClaims";
        } else {

            factoryMethod = "mintForRoles";
        }
        return testerAccessor()
            .addStatement("return $N.mutate().header($S, $S + $N.$N($L))$L.build()", TESTER_FIELD, "Authorization",
                "Bearer ", TOKEN_FACTORY_FIELD, factoryMethod, roleArguments.build(), tenantHeaderIf(tenantBound))
            .build();
    }

    private static MethodSpec.Builder testerAccessor() {

        return MethodSpec.methodBuilder(TESTER_ACCESSOR)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(GraphQlTestClassNames.GRAPHQL_TESTER);
    }

    private static MethodSpec stringGetter(final String methodName, final String value) {

        return MethodSpec.methodBuilder(methodName)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(String.class)
            .addStatement("return $S", value)
            .build();
    }
}
