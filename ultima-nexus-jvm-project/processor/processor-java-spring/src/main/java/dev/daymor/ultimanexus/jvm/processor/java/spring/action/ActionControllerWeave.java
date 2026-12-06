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

package dev.daymor.ultimanexus.jvm.processor.java.spring.action;

import java.util.StringJoiner;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeSpec;
import com.squareup.javapoet.WildcardTypeName;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.action.ActionDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.java.spring.DomainTypes;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SecurityControllerSupport;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.openapi.IdempotencyKeyParameterEmitter;
import dev.daymor.ultimanexus.jvm.processor.java.spring.openapi.IdempotentAnnotationEmitter;

/**
 * Weaves the per-action REST endpoints into the generated
 * {@code {Entity}Controller}.
 *
 * <p>
 * For each action this adds one injected {@code InputAdapterAction} field
 * (with a matching constructor parameter) and one concrete request-mapped
 * method. A self-mutation, void, or query maps to {@code POST}/{@code GET}
 * {@code /{id}/<action>} and binds the path id plus an optional request
 * body; a static factory maps to a collection-level
 * {@code POST /<action>} that binds only the body. Each method assembles
 * the action's command and delegates to the adapter's {@code invoke}.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class ActionControllerWeave {

    /** The path-variable name carrying the action target id. */
    private static final String ID_PATH_VARIABLE = "id";

    /** The request-body parameter name. */
    private static final String BODY_PARAM = "body";

    /** The bulk-action filter parameter name, bound from the query string. */
    private static final String FILTER_PARAM = "filter";

    /** Command-construction statement template. */
    private static final String NEW_COMMAND = "new $T($L)";

    /** The injected async-responder field name. */
    private static final String RESPONDER_FIELD = "asyncOperationResponder";

    /** The entity metadata. */
    private final EntityMetadata metadata;

    /** The shared naming helper. */
    private final ActionNaming naming;

    /** The wildcard {@code ResponseEntity<?>} response type. */
    private final ParameterizedTypeName responseEntityWildcard;

    /**
     * Creates a controller weave for the entity's actions.
     *
     * @param metadata the entity metadata.
     * @param naming   the shared naming helper.
     */
    public ActionControllerWeave(final EntityMetadata metadata, final ActionNaming naming) {

        this.metadata = metadata;
        this.naming = naming;
        this.responseEntityWildcard
            = ParameterizedTypeName.get(SpringClassNames.RESPONSE_ENTITY, WildcardTypeName.subtypeOf(Object.class));
    }

    /**
     * Adds the request-mapped endpoint method for every action.
     *
     * @param typeBuilder the controller type builder.
     */
    public void addEndpoints(final TypeSpec.Builder typeBuilder) {

        for (final ActionDescriptor action: metadata.actions().actions()) {

            typeBuilder.addMethod(endpoint(action));
        }
    }

    private MethodSpec endpoint(final ActionDescriptor action) {

        final ClassName commandType = naming.commandType(action);
        final String adapterField = NamingConventions.decapitalize(naming.inputAdapterType(action).simpleName());
        final boolean hasBody = !action.parameters().isEmpty();

        final MethodSpec.Builder method = MethodSpec.methodBuilder(action.methodName())
            .addAnnotation(mappingAnnotation(action))
            .addModifiers(Modifier.PUBLIC)
            .returns(responseEntityWildcard);

        addSecurity(method, action);
        addIdempotency(method, action);

        if (action.isBulk()) {

            method.addParameter(ParameterSpec.builder(DomainTypes.filterRequestOf(metadata), FILTER_PARAM)
                .addAnnotation(ActionClassNames.MODEL_ATTRIBUTE)
                .build());
        } else if (action.operatesOnTarget()) {

            method.addParameter(ParameterSpec.builder(metadata.boxedIdType(), ID_PATH_VARIABLE)
                .addAnnotation(ActionClassNames.PATH_VARIABLE)
                .build());
        }

        if (hasBody) {

            method.addParameter(ParameterSpec.builder(commandType, BODY_PARAM)
                .addAnnotation(SpringClassNames.JAKARTA_VALID)
                .addAnnotation(ActionClassNames.REQUEST_BODY)
                .build());
        }
        addInvocation(method, action, commandType, adapterField);
        return method.build();
    }

    private void addInvocation(
        final MethodSpec.Builder method, final ActionDescriptor action, final ClassName commandType,
        final String adapterField) {

        if (action.async()) {

            final String responderCall;

            if (action.isFireAndForget()) {

                responderCall = "fireAndForget";
            } else {

                responderCall = "poll";
            }
            method.addStatement("return $N.$N(() -> $N.getInvocable().invoke($L))", RESPONDER_FIELD, responderCall,
                adapterField, commandExpression(action, commandType));
        } else {

            method.addStatement("return $N.invoke($L)", adapterField, commandExpression(action, commandType));
        }
    }

    private void addSecurity(final MethodSpec.Builder method, final ActionDescriptor action) {

        if (action.roles().isEmpty() || !metadata.dtoContext().securityConfig().enabled()) {

            return;
        }
        method.addAnnotation(SecurityControllerSupport.preAuthorizeForRoles(action.roles()));
    }

    private void addIdempotency(final MethodSpec.Builder method, final ActionDescriptor action) {

        if (!action.idempotent() || !action.persistsResult()) {

            return;
        }
        method.addAnnotation(IdempotentAnnotationEmitter.build());
        method.addAnnotation(IdempotencyKeyParameterEmitter.build());
    }

    private CodeBlock commandExpression(final ActionDescriptor action, final ClassName commandType) {

        if (action.isBulk()) {

            final StringJoiner arguments = new StringJoiner(", ");
            arguments.add(FILTER_PARAM + ".toFilterRequest()");
            appendBodyArguments(arguments, action);
            return CodeBlock.of(NEW_COMMAND, commandType, arguments.toString());
        }

        if (!action.operatesOnTarget()) {

            return CodeBlock.of("$N", BODY_PARAM);
        }
        final StringJoiner arguments = new StringJoiner(", ");
        arguments.add(ID_PATH_VARIABLE);
        appendBodyArguments(arguments, action);
        return CodeBlock.of(NEW_COMMAND, commandType, arguments.toString());
    }

    private static void appendBodyArguments(final StringJoiner arguments, final ActionDescriptor action) {

        for (final ActionDescriptor.Parameter parameter: action.parameters()) {

            arguments.add(BODY_PARAM + "." + parameter.name() + "()");
        }
    }

    private AnnotationSpec mappingAnnotation(final ActionDescriptor action) {

        final ClassName mapping = mappingType(action.httpMethod());
        final String path;

        if (action.operatesOnTarget()) {

            path = "/{id}/" + action.pathSegment();
        } else {

            path = "/" + action.pathSegment();
        }
        return AnnotationSpec.builder(mapping).addMember("value", "$S", path).build();
    }

    private static ClassName mappingType(final String httpMethod) {

        return switch (httpMethod) {

            case "GET" -> ActionClassNames.GET_MAPPING;
            case "PUT" -> SpringClassNames.PUT_MAPPING;
            case "PATCH" -> SpringClassNames.PATCH_MAPPING;
            case "DELETE" -> SpringClassNames.DELETE_MAPPING;
            default -> SpringClassNames.POST_MAPPING;
        };
    }
}
