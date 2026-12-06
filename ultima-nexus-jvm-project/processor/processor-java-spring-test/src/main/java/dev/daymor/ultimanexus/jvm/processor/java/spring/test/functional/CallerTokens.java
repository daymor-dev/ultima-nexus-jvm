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

import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.MethodSpec;

import dev.daymor.ultimanexus.jvm.processor.java.spring.test.OwnershipTestPlan;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.SecurityRolesResolver;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.SpringTestClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.TokenTenantClaims;

/**
 * Mints the token a generated suite's behaviour requests carry: every role the
 * entity's matrix names, the owning subject when the entity narrows its rows to
 * an owner, and — when the application reads the tenant from the token — the
 * tenant the request acts for.
 *
 * <p>
 * Under the claim resolver the token is the only place a request names its
 * tenant, so the token is minted per tenant through the generated
 * {@code callerToken(String)}: the suite's own tenant for {@code requestClient()},
 * another one for the isolation suites' outsider.
 * </p>
 *
 * {@snippet :
 *
 * typeBuilder.addMethod(CallerTokens.callerTokenMethod(securityRoles, ownership));
 * }
 *
 * @author Malcolm Rozé
 * @see    SecuredAccessMethods
 * @since  0.9.0
 */
final class CallerTokens {

    /** The injected token factory every authenticated suite mints with. */
    static final String TOKEN_FACTORY_FIELD = "jwtTestFactory";

    /** The generated method minting the caller's token for a tenant. */
    private static final String CALLER_TOKEN_METHOD = "callerToken";

    /** JavaPoet template returning an expression. */
    private static final String RETURN_L = "return $L";

    /** Tenant-parameter name on the token helpers. */
    private static final String TENANT_PARAM = "tenant";

    private CallerTokens() {

        // Not instantiable
    }

    /**
     * Returns the expression minting the caller's token, naming no tenant.
     *
     * @param  securityRoles the resolved roles
     * @param  ownership     how the suite authenticates on this entity
     * @return               the minting expression
     */
    static CodeBlock mint(final SecurityRolesResolver.SecurityRoles securityRoles, final OwnershipTestPlan ownership) {

        final List<CodeBlock> arguments = new ArrayList<>();

        if (ownership.applies()) {

            arguments.add(CodeBlock.of("$S", ownership.subject()));
            return call("mintForSubject", arguments, securityRoles);
        }
        return call("mintForRoles", arguments, securityRoles);
    }

    /**
     * Returns the generated {@code callerToken(String tenant)}: the caller's
     * token with {@code tenant} signed into the claim the application reads.
     *
     * @param  securityRoles the resolved roles
     * @param  ownership     how the suite authenticates on this entity
     * @return               the method
     */
    static MethodSpec callerTokenMethod(
        final SecurityRolesResolver.SecurityRoles securityRoles, final OwnershipTestPlan ownership) {

        final List<CodeBlock> arguments = new ArrayList<>();
        final String factoryMethod;

        // Named subject rather than the shared default when the entity is owned: the resolver reads the token's
        // subject as the row's owner, so rows written under one subject and read under another are narrowed away.
        if (ownership.applies()) {

            arguments.add(CodeBlock.of("$S", ownership.subject()));
            factoryMethod = "mintForSubjectWithClaims";
        } else {

            factoryMethod = "mintWithClaims";
        }
        arguments.add(TokenTenantClaims.tokenClaims(CodeBlock.of("$N", TENANT_PARAM)));
        return MethodSpec.methodBuilder(CALLER_TOKEN_METHOD)
            .addJavadoc("Mints the token of the suite's caller acting for {@code tenant}.\n\n"
                + "@param  tenant the tenant signed into the token\n@return        the signed token\n")
            .addModifiers(Modifier.PUBLIC)
            .returns(String.class)
            .addParameter(String.class, TENANT_PARAM, Modifier.FINAL)
            .addStatement(RETURN_L, call(factoryMethod, arguments, securityRoles))
            .build();
    }

    /**
     * Returns the expression of the suite's client carrying the caller's token
     * for {@code tenant}.
     *
     * @param  tenant the expression naming the tenant
     * @return        the client expression
     */
    static CodeBlock bearerClient(final CodeBlock tenant) {

        return CodeBlock.of("getClient().mutateWithDefaultHeader($S, $S + $N($L))", "Authorization", "Bearer ",
            CALLER_TOKEN_METHOD, tenant);
    }

    /**
     * Returns the {@code requestClientAsTenant(String)} override of a suite whose
     * tenant is read from the token: the isolation suites act as another tenant
     * through a token signed for it, never through a header.
     *
     * @return the override
     */
    static MethodSpec requestClientAsTenantMethod() {

        return MethodSpec.methodBuilder("requestClientAsTenant")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(SpringTestClassNames.HTTP_TEST_CLIENT)
            .addParameter(String.class, TENANT_PARAM, Modifier.FINAL)
            .addStatement(RETURN_L, bearerClient(CodeBlock.of("$N", TENANT_PARAM)))
            .build();
    }

    private static CodeBlock call(
        final String factoryMethod, final List<CodeBlock> leadingArguments,
        final SecurityRolesResolver.SecurityRoles securityRoles) {

        final List<CodeBlock> arguments = new ArrayList<>(leadingArguments);

        for (final String role: securityRoles.allRoles()) {

            arguments.add(CodeBlock.of("$S", role));
        }
        return CodeBlock.of("$N.$N($L)", TOKEN_FACTORY_FIELD, factoryMethod, CodeBlock.join(arguments, ", "));
    }
}
