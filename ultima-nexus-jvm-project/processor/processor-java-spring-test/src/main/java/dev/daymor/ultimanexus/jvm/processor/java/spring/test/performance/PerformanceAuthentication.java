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

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.ArrayTypeName;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeSpec;
import com.squareup.javapoet.WildcardTypeName;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.ControllerSurfaceFlags;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.OwnershipTestPlan;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.SecurityRolesResolver;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.SpringTestClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.TenantTestBinding;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.TokenTenantClaims;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.functional.SecuredAccessMethods;

/**
 * Makes a generated benchmark authenticate and name its tenant the way the generated functional suite of the same
 * entity does.
 *
 * <p>
 * The framework's filter chain is application-wide: one {@code @Secured} entity, a row owner or a tenant read from the
 * token makes it answer {@code 401} to every request without a credential, so a benchmark that sent none could not
 * measure anything. A benchmark of such an application registers {@code SecuredFtTestConfig}, whose decoder verifies
 * the
 * tokens of the benchmark base's token factory, and sends a bearer token carrying the roles and the owning subject the
 * functional suite uses. When the application reads the tenant from the token (the {@code CLAIM} resolver) the tenant
 * is
 * signed into the token; otherwise it travels in the tenant header.
 * </p>
 *
 * {@snippet :
 *
 * PerformanceAuthentication.addTo(typeBuilder, metadata, flags, securityRoles, ownership);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class PerformanceAuthentication {

    /** The base class's factory of benchmark tokens. */
    private static final String TOKEN_FACTORY = "benchmarkTokens()";

    /** The name of the header method the benchmark base declares. */
    private static final String HEADERS_METHOD = "getDefaultRequestHeaders";

    /** The name of the configuration method the benchmark base declares. */
    private static final String CONFIGURATIONS_METHOD = "getExtraConfigurations";

    /** The {@code Authorization} header name. */
    private static final String AUTHORIZATION_HEADER = "Authorization";

    /** The bearer-token scheme prefix. */
    private static final String BEARER_PREFIX = "Bearer ";

    private PerformanceAuthentication() {

        // Not instantiable
    }

    /**
     * Adds the configuration and header overrides a benchmark of this entity needs: nothing for an entity that is
     * neither secured nor tenant-scoped.
     *
     * @param typeBuilder   the benchmark class under construction.
     * @param metadata      the entity's metadata.
     * @param flags         the resolved surface flags.
     * @param securityRoles the resolved roles, carrying how the tenant is resolved.
     * @param ownership     how the suite authenticates on this entity.
     */
    public static void addTo(
        final TypeSpec.Builder typeBuilder, final EntityMetadata metadata, final ControllerSurfaceFlags flags,
        final SecurityRolesResolver.SecurityRoles securityRoles, final OwnershipTestPlan ownership) {

        final boolean authenticated = SecuredAccessMethods.needsToken(flags, securityRoles, ownership);
        final boolean tenantHeader = TenantTestBinding.applies(metadata) && !securityRoles.tenantFromToken();

        if (authenticated) {

            typeBuilder.addMethod(extraConfigurations());
        }

        if (authenticated || tenantHeader) {

            typeBuilder.addMethod(requestHeaders(metadata, securityRoles, ownership, authenticated, tenantHeader));
        }
    }

    private static MethodSpec extraConfigurations() {

        return MethodSpec.methodBuilder(CONFIGURATIONS_METHOD)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PROTECTED)
            .returns(ArrayTypeName
                .of(ParameterizedTypeName.get(ClassName.get(Class.class), WildcardTypeName.subtypeOf(Object.class))))
            .addStatement("return new $T[] {$T.class}",
                ParameterizedTypeName.get(ClassName.get(Class.class), WildcardTypeName.subtypeOf(Object.class)),
                SpringTestClassNames.SECURED_FT_TEST_CONFIG)
            .build();
    }

    private static MethodSpec requestHeaders(
        final EntityMetadata metadata, final SecurityRolesResolver.SecurityRoles securityRoles,
        final OwnershipTestPlan ownership, final boolean authenticated, final boolean tenantHeader) {

        final List<CodeBlock> entries = new ArrayList<>();

        if (tenantHeader) {

            entries.add(
                CodeBlock.of("$L, $L", TokenTenantClaims.headerNameExpression(), TenantTestBinding.tenantExpression()));
        }

        if (authenticated) {

            entries.add(CodeBlock.of("$S, $S + $L", AUTHORIZATION_HEADER, BEARER_PREFIX,
                token(metadata, securityRoles, ownership)));
        }
        return MethodSpec.methodBuilder(HEADERS_METHOD)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PROTECTED)
            .returns(ParameterizedTypeName.get(Map.class, String.class, String.class))
            .addParameter(SpringTestClassNames.SPRING_ENVIRONMENT, TenantTestBinding.ENVIRONMENT_FIELD, Modifier.FINAL)
            .addStatement("return $T.of($L)", Map.class, CodeBlock.join(entries, ", "))
            .build();
    }

    private static CodeBlock token(
        final EntityMetadata metadata, final SecurityRolesResolver.SecurityRoles securityRoles,
        final OwnershipTestPlan ownership) {

        final List<CodeBlock> arguments = new ArrayList<>();
        final String factoryMethod;

        if (ownership.applies()) {

            arguments.add(CodeBlock.of("$S", ownership.subject()));
        }

        if (TenantTestBinding.applies(metadata) && securityRoles.tenantFromToken()) {

            arguments.add(CodeBlock.of("$T.of($L, $L)", Map.class, TokenTenantClaims.claimNameExpression(),
                TenantTestBinding.tenantExpression()));
            factoryMethod = tokenWithClaims(ownership);
        } else {

            factoryMethod = tokenWithoutClaims(ownership);
        }

        for (final String role: securityRoles.allRoles()) {

            arguments.add(CodeBlock.of("$S", role));
        }
        return CodeBlock.of("$L.$L($L)", TOKEN_FACTORY, factoryMethod, CodeBlock.join(arguments, ", "));
    }

    private static String tokenWithClaims(final OwnershipTestPlan ownership) {

        if (ownership.applies()) {

            return "mintForSubjectWithClaims";
        }
        return "mintWithClaims";
    }

    private static String tokenWithoutClaims(final OwnershipTestPlan ownership) {

        if (ownership.applies()) {

            return "mintForSubject";
        }
        return "mintForRoles";
    }
}
