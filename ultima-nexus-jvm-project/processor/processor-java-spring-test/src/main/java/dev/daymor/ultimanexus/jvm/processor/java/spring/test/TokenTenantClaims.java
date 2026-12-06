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

import java.util.Map;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeSpec;

/**
 * The code a generated suite names its tenant with when the application reads
 * the tenant from the caller's token, and the check that the application really
 * does.
 *
 * <p>
 * The claim's name is read from the application's configuration when the suite
 * runs ({@code ultima-nexus.tenancy.claim-name}, {@value #DEFAULT_CLAIM_NAME}
 * unless named), as the header's name is for a header-resolving application. The
 * suite's own tenant comes from {@link TenantTestBinding}.
 * </p>
 *
 * {@snippet :
 *
 * CodeBlock claims = TokenTenantClaims.ownTenantClaims();
 * method.addStatement("return jwtTestFactory.mintWithClaims($L, role)", claims);
 * }
 *
 * @author Malcolm Rozé
 * @see    TenantTestBinding
 * @since  0.9.0
 */
public final class TokenTenantClaims {

    /** The name of the generated accessor returning the token claim naming the tenant. */
    public static final String CLAIM_NAME_METHOD = "tenantClaimName";

    /** The property naming the token claim the tenant is read from. */
    static final String CLAIM_NAME_PROPERTY = "ultima-nexus.tenancy.claim-name";

    /** The claim the runtime reads when the application names none. */
    static final String DEFAULT_CLAIM_NAME = "tenant_id";

    /** The property naming how the application resolves the tenant. */
    static final String RESOLVER_PROPERTY = "ultima-nexus.tenancy.resolver";

    /** The resolver the runtime applies when the application names none. */
    static final String DEFAULT_RESOLVER = "HEADER";

    private TokenTenantClaims() {

        // Not instantiable
    }

    /**
     * Adds the tenant source a suite outside any entity needs when the
     * application reads the tenant from the token: every token it mints names
     * the suite's tenant, though the suite seeds no tenant's rows. Nothing is
     * added under the header resolver.
     *
     * {@snippet :
     *
     * TokenTenantClaims.addTokenTenantSource(typeBuilder, securityRoles);
     * }
     *
     * @param typeBuilder   the suite under construction
     * @param securityRoles the resolved roles, carrying how the tenant is resolved
     */
    public static void addTokenTenantSource(
        final TypeSpec.Builder typeBuilder, final SecurityRolesResolver.SecurityRoles securityRoles) {

        if (securityRoles.tenantFromToken()) {

            TenantTestBinding.addHttpTenantSource(typeBuilder, securityRoles.tenantResolver());
        }
    }

    /**
     * Returns the claims a token minted for {@code tenant} carries.
     *
     * @param  tenant the expression naming the tenant
     * @return        {@code Map.of(tenantClaimName(), tenant)}
     */
    public static CodeBlock tokenClaims(final CodeBlock tenant) {

        return CodeBlock.of("$T.of($N(), $L)", Map.class, CLAIM_NAME_METHOD, tenant);
    }

    /**
     * Returns the claims of a token minted for the suite's own tenant.
     *
     * @return {@code Map.of(tenantClaimName(), testTenant())}
     */
    public static CodeBlock ownTenantClaims() {

        return tokenClaims(CodeBlock.of("$N()", TenantTestBinding.TEST_TENANT_METHOD));
    }

    /**
     * Returns the expression naming the header the application resolves its tenant from, read from the started
     * application's environment.
     *
     * {@snippet :
     *
     * CodeBlock header = TokenTenantClaims.headerNameExpression();
     * }
     *
     * @return the header-name expression
     */
    public static CodeBlock headerNameExpression() {

        return property(TenantTestBinding.HEADER_NAME_PROPERTY, TenantTestBinding.DEFAULT_HEADER_NAME);
    }

    /**
     * Returns the expression evaluating, over the suite's environment, to the
     * claim the tenant is read from.
     *
     * @return the claim-name expression
     */
    public static CodeBlock claimNameExpression() {

        return property(CLAIM_NAME_PROPERTY, DEFAULT_CLAIM_NAME);
    }

    /**
     * Returns the expression reading a property from the suite's environment.
     *
     * @param  name         the property
     * @param  defaultValue the value when the application sets none
     * @return              the expression
     */
    static CodeBlock property(final String name, final String defaultValue) {

        return CodeBlock.of("$N.getProperty($S, $S)", TenantTestBinding.ENVIRONMENT_FIELD, name, defaultValue);
    }

    /**
     * Returns the {@code @BeforeEach} hook failing the suite when the application
     * resolves the tenant another way than the suite was generated for.
     *
     * @param  resolver the resolver the suite was generated for
     * @return          the hook
     */
    static MethodSpec requireResolverBeforeEach(final TenantResolverOption resolver) {

        return MethodSpec.methodBuilder("requireTenantResolver")
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(SpringTestClassNames.JUNIT_BEFORE_EACH)
            .addStatement("$T.require($S, $L)", TenancyTestClassNames.TENANT_RESOLVER_GUARD, resolver.name(),
                property(RESOLVER_PROPERTY, DEFAULT_RESOLVER))
            .build();
    }
}
