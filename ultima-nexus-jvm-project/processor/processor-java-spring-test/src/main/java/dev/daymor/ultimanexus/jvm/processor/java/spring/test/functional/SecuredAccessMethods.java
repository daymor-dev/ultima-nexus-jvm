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

import java.util.ArrayList;
import java.util.List;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.ControllerSurfaceFlags;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.OwnershipTestPlan;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.SecurityRolesResolver;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.SpringTestClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.SuiteWebStack;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.TenantTestBinding;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.TokenTenantClaims;

/**
 * Emits the {@code FTSecuredAccessTest} / {@code FTSecurityTestBase}
 * template-method bodies on a generated {@code {Entity}FT} for a
 * {@code @Secured} entity.
 *
 * <p>
 * The required and write-verb roles come from the entity's
 * {@code @Secured} matrix; the insufficient role is a synthetic name
 * guaranteed not to appear in the matrix. Tokens are minted by the
 * autowired {@code JwtTestFactory} (supplied by
 * {@code SecuredFtTestConfig}), and an authenticated client is the
 * shared {@code RestTestClient} mutated with a bearer
 * {@code Authorization} header.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class SecuredAccessMethods {

    /** Switches the chain off for an application in which nothing is secured. */
    static final String CHAIN_DISABLED_PROPERTY = "ultima-nexus.security.filter-chain.enabled=false";

    /** Synthetic role guaranteed absent from any real role matrix. */
    private static final String INSUFFICIENT_ROLE = "FT_UNGRANTED_ROLE";

    /** JavaPoet template emitting a {@code .class} literal for an imported config type. */
    private static final String CLASS_LITERAL = "$T.class";

    /** JavaPoet template for a delegating {@code return} of a string literal. */
    private static final String RETURN_S = "return $S";

    /** Role-parameter name on the authentication helpers. */
    private static final String ROLE_PARAM = "role";

    /** The HTTP {@code Authorization} header name. */
    private static final String AUTHORIZATION_HEADER = "Authorization";

    /** The bearer-token scheme prefix. */
    private static final String BEARER_PREFIX = "Bearer ";

    private SecuredAccessMethods() {

        // Not instantiable
    }

    /**
     * Builds the {@code @TestPropertySource} switching the security chain off, for a suite in an application that
     * secures nothing.
     *
     * <p>
     * The chain is application-wide and on by default, ending in {@code anyRequest().authenticated()}. An
     * application where nothing is secured has no rule for it to enforce, so leaving it on would serve every
     * endpoint behind a credential the suite cannot hold.
     * </p>
     *
     * {@snippet :
     *
     * typeBuilder.addAnnotation(SecuredAccessMethods.chainDisabledPropertySource());
     * }
     *
     * @return the property-source annotation
     */
    public static AnnotationSpec chainDisabledPropertySource() {

        return AnnotationSpec.builder(SpringTestClassNames.TEST_PROPERTY_SOURCE)
            .addMember(SuiteWebStack.PROPERTIES_MEMBER, "$S", CHAIN_DISABLED_PROPERTY)
            .build();
    }

    /**
     * Builds the {@code @Import} for a suite that has no per-entity flags of
     * its own — the application-scoped suite, whose endpoints the chain
     * covers just the same.
     *
     * @param  securityRoles the resolved roles, carrying whether the
     *                       application is secured
     * @param  valueMember   the {@code value} annotation-member name
     * @return               the {@code @Import} annotation
     */
    public static AnnotationSpec importAnnotation(
        final SecurityRolesResolver.SecurityRoles securityRoles, final String valueMember) {

        final List<ClassName> configs = new ArrayList<>();
        configs.add(SpringTestClassNames.POSTGRES_CONTAINER_TEST_CONFIG);

        if (securityRoles.applicationSecured()) {

            configs.add(SpringTestClassNames.SECURED_FT_TEST_CONFIG);
        }
        return importOf(configs, valueMember);
    }

    /**
     * Builds the {@code @Import} annotation for the FT. The Postgres
     * container config is always imported; the secured-FT authentication
     * fixture is added when a token is needed; any further configs a suite
     * requires are appended verbatim.
     *
     * @param  flags         the resolved surface flags
     * @param  securityRoles the resolved roles, carrying whether the
     *                       application is secured at all
     * @param  valueMember   the {@code value} annotation-member name
     * @param  extraConfigs  additional test configs to import beyond the
     *                       Postgres container config
     * @param  ownership     how the suite authenticates on this entity
     * @return               the {@code @Import} annotation
     */
    static AnnotationSpec importAnnotation(
        final ControllerSurfaceFlags flags, final SecurityRolesResolver.SecurityRoles securityRoles,
        final String valueMember, final List<ClassName> extraConfigs, final OwnershipTestPlan ownership) {

        final List<ClassName> configs = new ArrayList<>();
        configs.add(SpringTestClassNames.POSTGRES_CONTAINER_TEST_CONFIG);

        if (needsToken(flags, securityRoles, ownership)) {

            configs.add(SpringTestClassNames.SECURED_FT_TEST_CONFIG);
        }
        configs.addAll(extraConfigs);
        return importOf(configs, valueMember);
    }

    private static AnnotationSpec importOf(final List<ClassName> configs, final String valueMember) {

        final CodeBlock.Builder value = CodeBlock.builder().add("{");
        boolean first = true;

        for (final ClassName config: configs) {

            if (!first) {

                value.add(", ");
            }
            value.add(CLASS_LITERAL, config);
            first = false;
        }
        return AnnotationSpec.builder(SpringTestClassNames.SPRING_IMPORT)
            .addMember(valueMember, value.add("}").build())
            .build();
    }

    /**
     * Returns whether the role-gated read suite applies: the entity declares read roles, so a principal holding
     * only another role is refused. A resource restricting only writes leaves reads open to any authenticated
     * principal and has nothing for the suite to assert.
     *
     * @param  flags         the resolved surface flags
     * @param  securityRoles the resolved {@code @Secured} roles
     * @return               {@code true} when reads are role-gated
     */
    static boolean readRoleApplies(
        final ControllerSurfaceFlags flags, final SecurityRolesResolver.SecurityRoles securityRoles) {

        return flags.contract().isSecured() && !securityRoles.readRoles().isEmpty();
    }

    /**
     * Adds the secured-access template methods to the builder.
     *
     * <p>
     * Whether the chain demands the anti-forgery token is decided when the
     * application starts — by its configured policy and by whether an
     * interactive sign-in gives it a session — none of which the entity's
     * annotations carry. The cross-site property is therefore asserted in the
     * form that holds on both kinds of chain, by {@code FTBearerWriteTest}.
     * </p>
     *
     * @param typeBuilder   the FT class builder
     * @param metadata      the entity metadata
     * @param securityRoles the resolved {@code @Secured} roles
     */
    static void addAll(
        final TypeSpec.Builder typeBuilder, final EntityMetadata metadata,
        final SecurityRolesResolver.SecurityRoles securityRoles) {

        typeBuilder.addMethod(stringReturnMethod("getRequiredRole", securityRoles.requiredRole()));
        typeBuilder.addMethod(stringReturnMethod("getInsufficientRole", INSUFFICIENT_ROLE));
        typeBuilder.addMethod(getValidJwtTokenMethod(securityRoles));
        typeBuilder.addMethod(createAuthenticatedClientMethod());
        typeBuilder.addMethod(createClientWithoutAuthMethod());
        addRequestClient(typeBuilder, securityRoles, OwnershipTestPlan.resolve(metadata));
    }

    // Under the claim resolver the token is the only place the tenant travels, so the caller's token is minted
    // per tenant: the suite's own for requestClient(), another for the isolation suites' outsider.
    private static void addRequestClient(
        final TypeSpec.Builder typeBuilder, final SecurityRolesResolver.SecurityRoles securityRoles,
        final OwnershipTestPlan ownership) {

        final MethodSpec.Builder requestClient = MethodSpec.methodBuilder("requestClient")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(SpringTestClassNames.HTTP_TEST_CLIENT);

        if (securityRoles.tenantFromToken()) {

            typeBuilder.addMethod(CallerTokens.callerTokenMethod(securityRoles, ownership));
            typeBuilder.addMethod(
                requestClient
                    .addStatement("return $L",
                        CallerTokens.bearerClient(CodeBlock.of("$N()", TenantTestBinding.TEST_TENANT_METHOD)))
                    .build());
            return;
        }
        typeBuilder.addMethod(
            requestClient.addStatement("final $T token = $L", String.class, CallerTokens.mint(securityRoles, ownership))
                .addStatement("return getClient().mutateWithDefaultHeader($S, $S + token)", AUTHORIZATION_HEADER,
                    BEARER_PREFIX)
                .build());
    }

    /**
     * Returns whether the generated suite must send a bearer token.
     *
     * <p>
     * The framework's filter chain is application-wide and ends with
     * {@code anyRequest().authenticated()}, so ONE {@code @Secured} entity
     * locks every endpoint — including those of entities that declare no
     * roles of their own. Their suites assert no role behaviour, but they
     * still have to authenticate to reach the surface they do assert.
     * </p>
     *
     * @param  flags         the resolved surface flags
     * @param  securityRoles the resolved roles
     * @return               {@code true} when requests need a token
     */
    static boolean needsToken(
        final ControllerSurfaceFlags flags, final SecurityRolesResolver.SecurityRoles securityRoles) {

        return needsToken(flags, securityRoles, OwnershipTestPlan.none());
    }

    /**
     * Returns whether the generated suite must send a bearer token, counting row
     * ownership as a reason on its own.
     *
     * <p>
     * An entity narrowing its rows needs a subject whether or not it declares a
     * role: the framework's chain installs itself by default and ends in
     * {@code authenticated()}, and the owner a query narrows on is read from the
     * token. Without one the suite reaches the endpoint as nobody, resolves the
     * closed scope, and reads back none of the rows it wrote.
     * </p>
     *
     * @param  flags         the resolved surface flags
     * @param  securityRoles the resolved roles
     * @param  ownership     how the suite authenticates on this entity
     * @return               {@code true} when requests need a token
     */
    public static boolean needsToken(
        final ControllerSurfaceFlags flags, final SecurityRolesResolver.SecurityRoles securityRoles,
        final OwnershipTestPlan ownership) {

        return flags.contract().isSecured() || securityRoles.applicationSecured() || ownership.applies();
    }

    /**
     * Adds only the authentication the surface needs — a token on every
     * request — for an entity that declares no roles inside a secured
     * application. The role-assertion methods are deliberately absent: the
     * entity has no roles to assert.
     *
     * @param typeBuilder   the FT class builder
     * @param securityRoles the resolved roles
     */
    public static void addAuthenticationOnly(
        final TypeSpec.Builder typeBuilder, final SecurityRolesResolver.SecurityRoles securityRoles) {

        addAuthenticationOnly(typeBuilder, securityRoles, OwnershipTestPlan.none());
    }

    /**
     * Adds only the authentication the surface needs, minting for an owning
     * subject when the entity narrows its rows.
     *
     * <p>
     * An entity may declare {@code @OwnedBy} without declaring {@code @Secured} —
     * ownership and role are independent decisions — and it is then this overload
     * that has to bind the subject, because the role-assertion half does not apply.
     * </p>
     *
     * @param typeBuilder   the FT class builder
     * @param securityRoles the resolved roles
     * @param ownership     how the suite authenticates on this entity
     */
    public static void addAuthenticationOnly(
        final TypeSpec.Builder typeBuilder, final SecurityRolesResolver.SecurityRoles securityRoles,
        final OwnershipTestPlan ownership) {

        typeBuilder.addMethod(getValidJwtTokenMethod(securityRoles));
        typeBuilder.addMethod(createAuthenticatedClientMethod());
        typeBuilder.addMethod(createClientWithoutAuthMethod());
        addRequestClient(typeBuilder, securityRoles, ownership);
    }

    private static MethodSpec stringReturnMethod(final String name, final String literal) {

        return MethodSpec.methodBuilder(name)
            .addModifiers(Modifier.PUBLIC)
            .returns(String.class)
            .addStatement(RETURN_S, literal)
            .build();
    }

    private static MethodSpec getValidJwtTokenMethod(final SecurityRolesResolver.SecurityRoles securityRoles) {

        final MethodSpec.Builder method = MethodSpec.methodBuilder("getValidJwtToken")
            .addModifiers(Modifier.PUBLIC)
            .returns(String.class)
            .addParameter(String.class, ROLE_PARAM, Modifier.FINAL);

        if (securityRoles.tenantFromToken()) {

            return method
                .addStatement("return $N.mintWithClaims($L, $N)", CallerTokens.TOKEN_FACTORY_FIELD,
                    TokenTenantClaims.ownTenantClaims(), ROLE_PARAM)
                .build();
        }
        return method.addStatement("return $N.mintForRole($N)", CallerTokens.TOKEN_FACTORY_FIELD, ROLE_PARAM).build();
    }

    private static MethodSpec createAuthenticatedClientMethod() {

        return MethodSpec.methodBuilder("createAuthenticatedClient")
            .addModifiers(Modifier.PUBLIC)
            .returns(SpringTestClassNames.HTTP_TEST_CLIENT)
            .addParameter(String.class, ROLE_PARAM, Modifier.FINAL)
            .addStatement("return getClient().mutateWithDefaultHeader($S, $S + getValidJwtToken(role))",
                AUTHORIZATION_HEADER, BEARER_PREFIX)
            .build();
    }

    private static MethodSpec createClientWithoutAuthMethod() {

        return MethodSpec.methodBuilder("createClientWithoutAuth")
            .addModifiers(Modifier.PUBLIC)
            .returns(SpringTestClassNames.HTTP_TEST_CLIENT)
            .addStatement("return getClient()")
            .build();
    }
}
