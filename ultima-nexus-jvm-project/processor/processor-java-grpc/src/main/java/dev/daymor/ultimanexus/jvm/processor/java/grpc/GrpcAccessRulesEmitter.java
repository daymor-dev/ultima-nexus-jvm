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

package dev.daymor.ultimanexus.jvm.processor.java.grpc;

import java.util.List;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.annotation.GrpcOperation;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityRoleMatrix;

/**
 * Declares, on the generated service of a {@code @Secured} entity, the
 * roles each published procedure requires.
 *
 * <p>
 * The service implements the neutral {@code ProcedureSecurityContribution}
 * contract and lists one rule per procedure it publishes. The host
 * framework's security interceptor collects those rules and applies them
 * before the request message is read — the gRPC counterpart of the route
 * rules a secured entity contributes to the HTTP filter chain. Each
 * procedure is mapped onto the role list its operation reads from the
 * entity's matrix exactly as the HTTP side maps a verb: reads onto the read
 * roles, creates, updates and batch imports onto the write roles, and
 * deletes onto the delete roles (falling back to the write roles when no
 * delete role is named).
 * </p>
 *
 * <p>
 * An entity that is not {@code @Secured} gets nothing: its procedures fall
 * to the application-wide catch-all, which is where the same entity's HTTP
 * routes fall too.
 * </p>
 *
 * {@snippet :
 * GrpcAccessRulesEmitter.addTo(type, surface);
 * }
 *
 * @author Malcolm Rozé
 * @see    GrpcServiceClassGenerator
 * @since  0.9.0
 */
final class GrpcAccessRulesEmitter {

    /** The contract method the rules are returned from. */
    static final String RULES_METHOD = "procedureAccessRules";

    /** The list type the rules and each role list are built as. */
    private static final ClassName LIST = ClassName.get(List.class);

    private GrpcAccessRulesEmitter() {

        // Not instantiable
    }

    /**
     * Makes the service declare its procedures' access rules when the
     * entity is secured; a no-op otherwise.
     *
     * @param type    the service being generated.
     * @param surface the entity's gRPC surface, deciding which procedures
     *                are published.
     */
    static void addTo(final TypeSpec.Builder type, final GrpcSurface surface) {

        final SecurityConfig security = surface.metadata().dtoContext().securityConfig();

        if (!security.enabled()) {

            return;
        }
        type.addSuperinterface(GrpcClassNames.PROCEDURE_SECURITY)
            .addMethod(MethodSpec.methodBuilder(RULES_METHOD)
                .addAnnotation(Override.class)
                .addModifiers(Modifier.PUBLIC)
                .returns(ParameterizedTypeName.get(LIST, GrpcClassNames.PROCEDURE_ACCESS_RULE))
                .addStatement("return $T.of($L)", LIST, rules(surface, security.roleMatrix()))
                .build());
    }

    private static CodeBlock rules(final GrpcSurface surface, final SecurityRoleMatrix matrix) {

        final CodeBlock.Builder rules = CodeBlock.builder();
        String separator = "";

        for (final GrpcOperation operation: GrpcOperation.values()) {

            if (surface.carries(operation)) {

                rules.add("$L\nnew $T($S, $L)", separator, GrpcClassNames.PROCEDURE_ACCESS_RULE,
                    GrpcNames.fullMethodName(surface, operation), roleList(rolesFor(operation, matrix)));
                separator = ",";
            }
        }
        return rules.build();
    }

    /**
     * Picks the role list an operation is guarded by.
     *
     * @param  operation the operation the procedure performs.
     * @param  matrix    the entity's role matrix.
     * @return           the granting roles; empty for any authenticated
     *                   caller.
     */
    static List<String> rolesFor(final GrpcOperation operation, final SecurityRoleMatrix matrix) {

        return switch (operation) {

            case FIND_BY_ID, FIND_BY_BUSINESS_KEY, FIND_ALL -> matrix.readRoles();
            case SAVE, UPDATE_BY_ID, SAVE_ALL -> matrix.writeRoles();
            case DELETE_BY_ID -> matrix.effectiveDeleteRoles();
        };
    }

    private static CodeBlock roleList(final List<String> roles) {

        final CodeBlock.Builder list = CodeBlock.builder().add("$T.of(", LIST);
        String separator = "";

        for (final String role: roles) {

            list.add("$L$S", separator, role);
            separator = ", ";
        }
        return list.add(")").build();
    }
}
