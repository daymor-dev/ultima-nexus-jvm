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

import java.util.List;
import java.util.StringJoiner;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.action.ActionDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.action.ActionShape;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;
import dev.daymor.ultimanexus.jvm.processor.common.internal.Internal;
import dev.daymor.ultimanexus.jvm.processor.java.spring.DomainTypes;
import dev.daymor.ultimanexus.jvm.processor.java.spring.ReactorClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SecurityControllerSupport;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.openapi.ApiResponsesEmitter;
import dev.daymor.ultimanexus.jvm.processor.java.spring.openapi.IdempotencyKeyParameterEmitter;
import dev.daymor.ultimanexus.jvm.processor.java.spring.openapi.IdempotentAnnotationEmitter;
import dev.daymor.ultimanexus.jvm.processor.java.spring.openapi.SpringOpenApiClassNames;

/**
 * Generates the {@code {Entity}ActionController} — the reactive WebFlux
 * controller serving an entity's plain business actions.
 *
 * <p>
 * The reactive peer of {@link ActionControllerWeave}: one endpoint per action
 * on the same route and with the same HTTP contract as the blocking stack, so
 * a client written against one works against the other. An instance action is
 * {@code /{id}/<segment>}, a static or bulk action is {@code /<segment>}. The
 * endpoint hands the command to the action's reactive use case and answers
 * {@code 200} with the result, {@code 201} with a {@code Location} for a
 * static factory, or {@code 204} for a void action. An {@code idempotent}
 * action that saves its result is marked for {@code Idempotency-Key} replay,
 * like the generated single writes. A bulk action binds its typed filter from
 * the query string. Roles declared on the action become a
 * {@code @PreAuthorize}, and every endpoint documents its responses in OpenAPI.
 * </p>
 *
 * {@snippet :
 *
 * JavaFile file = new ReactiveActionControllerGenerator(metadata, actions, naming, "proc.Name").generate();
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactivePlainActionUseCaseGenerator
 * @since  0.9.0
 */
@Internal
public final class ReactiveActionControllerGenerator {

    /** The suffix of the generated controller type. */
    public static final String CONTROLLER_SUFFIX = "ActionController";

    /** The path variable carrying an instance action's target id. */
    private static final String ID_PATH_VARIABLE = "id";

    /** The request parameter a static factory builds its location from. */
    private static final String REQUEST_PARAM = "request";

    /** The request a static factory builds its location from. */
    private static final ClassName SERVER_HTTP_REQUEST
        = ClassName.get("org.springframework.http.server.reactive", "ServerHttpRequest");

    /** Builds the location of the created row from the request. */
    private static final ClassName ACTION_LOCATION
        = ClassName.get("dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.rest", "ActionLocation");

    /** The request body parameter name. */
    private static final String BODY_PARAM = "body";

    /** The typed filter parameter name. */
    private static final String FILTER_PARAM = "filter";

    /** Constructor-body assignment template. */
    private static final String ASSIGN = "this.$N = $N";

    /** Template of a command construction. */
    private static final String NEW_COMMAND = "new $T($L)";

    /** The annotation member carrying a path or value. */
    private static final String VALUE = "value";

    /** Spring's {@code CacheControl}, which a void action's answer uses to forbid caching. */
    private static final ClassName CACHE_CONTROL = ClassName.get("org.springframework.http", "CacheControl");

    /** The entity metadata. */
    private final EntityMetadata metadata;

    /** The actions this controller serves, in source order. */
    private final List<ActionDescriptor> actions;

    /** The shared action naming helper. */
    private final ActionNaming naming;

    /** The canonical processor name for {@code @Generated}. */
    private final String processorName;

    /**
     * Creates the generator of one entity's action controller.
     *
     * @param metadata      the entity metadata.
     * @param actions       the plain actions to serve, which no transition backs.
     * @param naming        the shared action naming helper.
     * @param processorName the canonical processor name.
     */
    public ReactiveActionControllerGenerator(
        final EntityMetadata metadata, final List<ActionDescriptor> actions, final ActionNaming naming,
        final String processorName) {

        this.metadata = metadata;
        this.actions = List.copyOf(actions);
        this.naming = naming;
        this.processorName = processorName;
    }

    /**
     * Returns the generated controller's simple name for an entity.
     *
     * @param  metadata the entity metadata.
     * @return          the {@code {Entity}ActionController} simple name.
     */
    public static String controllerSimpleName(final EntityMetadata metadata) {

        return metadata.entitySimpleName() + CONTROLLER_SUFFIX;
    }

    /**
     * Generates the controller as a {@link JavaFile}.
     *
     * @return the generated Java file.
     */
    public JavaFile generate() {

        final TypeSpec.Builder builder = TypeSpec.classBuilder(controllerSimpleName(metadata))
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(SpringClassNames.REST_CONTROLLER)
            .addAnnotation(AnnotationSpec.builder(SpringClassNames.REQUEST_MAPPING)
                .addMember(VALUE, "$S", metadata.restPath())
                .build())
            .addAnnotation(
                AnnotationSpec.builder(ProcessorClassNames.GENERATED).addMember(VALUE, "$S", processorName).build());
        final MethodSpec.Builder constructor = MethodSpec.constructorBuilder().addModifiers(Modifier.PUBLIC);

        for (final ActionDescriptor action: actions) {

            final ClassName useCase = naming.useCaseType(action);
            final String field = useCaseField(action);
            builder.addField(FieldSpec.builder(useCase, field, Modifier.PRIVATE, Modifier.FINAL).build());
            constructor.addParameter(ParameterSpec.builder(useCase, field).addModifiers(Modifier.FINAL).build())
                .addStatement(ASSIGN, field, field);
        }
        builder.addMethod(constructor.build());

        for (final ActionDescriptor action: actions) {

            builder.addMethod(endpoint(action));
        }
        return JavaFile.builder(metadata.packageName(), builder.build())
            .indent("    ")
            .skipJavaLangImports(true)
            .build();
    }

    private String useCaseField(final ActionDescriptor action) {

        return NamingConventions.decapitalize(naming.useCaseType(action).simpleName());
    }

    private MethodSpec endpoint(final ActionDescriptor action) {

        final ClassName commandType = naming.commandType(action);
        final MethodSpec.Builder method = MethodSpec.methodBuilder(action.methodName())
            .addAnnotation(mappingAnnotation(action))
            .addModifiers(Modifier.PUBLIC)
            .returns(ParameterizedTypeName.get(ReactorClassNames.MONO,
                ParameterizedTypeName.get(SpringClassNames.RESPONSE_ENTITY, bodyType(action))));

        if (!action.roles().isEmpty() && metadata.dtoContext().securityConfig().enabled()) {

            method.addAnnotation(SecurityControllerSupport.preAuthorizeForRoles(action.roles()));
        }
        addIdempotency(method, action);
        method.addAnnotation(operation(action))
            .addAnnotation(ApiResponsesEmitter.build(new ReactiveActionResponses(metadata).of(action)));

        if (action.isBulk()) {

            method.addParameter(ParameterSpec.builder(DomainTypes.filterRequestOf(metadata), FILTER_PARAM)
                .addAnnotation(ActionClassNames.MODEL_ATTRIBUTE)
                .build());
        } else if (action.operatesOnTarget()) {

            method.addParameter(ParameterSpec.builder(metadata.boxedIdType(), ID_PATH_VARIABLE)
                .addAnnotation(ActionClassNames.PATH_VARIABLE)
                .build());
        }

        if (action.shape() == ActionShape.STATIC_FACTORY) {

            method.addParameter(ParameterSpec.builder(SERVER_HTTP_REQUEST, REQUEST_PARAM).build());
        }

        if (!action.parameters().isEmpty()) {

            method.addParameter(ParameterSpec.builder(commandType, BODY_PARAM)
                .addAnnotation(SpringClassNames.JAKARTA_VALID)
                .addAnnotation(ActionClassNames.REQUEST_BODY)
                .build());
        }
        method.addStatement("return $L", respond(action, commandExpression(action, commandType)));
        return method.build();
    }

    // The same rule as the blocking controller: only an action that saves its result replays a repeated key.
    private static void addIdempotency(final MethodSpec.Builder method, final ActionDescriptor action) {

        if (!action.idempotent() || !action.persistsResult()) {

            return;
        }
        method.addAnnotation(IdempotentAnnotationEmitter.reactive());
        method.addAnnotation(IdempotencyKeyParameterEmitter.build());
    }

    private AnnotationSpec operation(final ActionDescriptor action) {

        final AnnotationSpec.Builder operation = AnnotationSpec.builder(SpringOpenApiClassNames.OPERATION);

        if (!action.endpoint().summary().isEmpty()) {

            operation.addMember("summary", "$S", action.endpoint().summary());
        }
        return operation.addMember("operationId", "$S", metadata.entitySimpleName() + "_" + action.methodName())
            .build();
    }

    private TypeName bodyType(final ActionDescriptor action) {

        return switch (action.shape()) {

            case SELF_MUTATION, STATIC_FACTORY -> DomainTypes.domainOf(metadata);
            case VOID -> ClassName.get(Void.class);
            case QUERY, STATIC_QUERY -> action.returnType().box();
            case BULK_MUTATION
                -> ParameterizedTypeName.get(ActionClassNames.BULK_RESULT, DomainTypes.domainOf(metadata));
        };
    }

    private CodeBlock respond(final ActionDescriptor action, final CodeBlock command) {

        final CodeBlock invoke
            = CodeBlock.of("$T.toFlux($N.invoke($L))", ReactorClassNames.REACTOR_FLOW, useCaseField(action), command);

        return switch (action.shape()) {

            case VOID
                -> CodeBlock.of("$L.then($T.fromSupplier(() -> $T.noContent().cacheControl($T.noStore()).<$T>build()))",
                    invoke, ReactorClassNames.MONO, SpringClassNames.RESPONSE_ENTITY, CACHE_CONTROL, Void.class);
            case STATIC_FACTORY -> CodeBlock.of(
                "$L.next().map(entity -> $T.created($T.of($N.getURI(), $S, entity.getId())).body(entity))", invoke,
                SpringClassNames.RESPONSE_ENTITY, ACTION_LOCATION, REQUEST_PARAM, action.pathSegment());
            case QUERY, STATIC_QUERY -> CodeBlock.of("$L.next().map($T::ok).defaultIfEmpty($T.ok().<$T>build())",
                invoke, SpringClassNames.RESPONSE_ENTITY, SpringClassNames.RESPONSE_ENTITY, bodyType(action));
            default -> CodeBlock.of("$L.next().map($T::ok)", invoke, SpringClassNames.RESPONSE_ENTITY);
        };
    }

    private CodeBlock commandExpression(final ActionDescriptor action, final ClassName commandType) {

        final StringJoiner arguments = new StringJoiner(", ");

        if (action.isBulk()) {

            arguments.add(FILTER_PARAM + ".toFilterRequest()");
        } else if (action.operatesOnTarget()) {

            arguments.add(ID_PATH_VARIABLE);
        } else if (!action.parameters().isEmpty()) {

            return CodeBlock.of("$N", BODY_PARAM);
        }

        for (final ActionDescriptor.Parameter parameter: action.parameters()) {

            arguments.add(BODY_PARAM + "." + parameter.name() + "()");
        }
        return CodeBlock.of(NEW_COMMAND, commandType, arguments.toString());
    }

    private AnnotationSpec mappingAnnotation(final ActionDescriptor action) {

        final ClassName mapping = switch (action.httpMethod()) {

            case "GET" -> ActionClassNames.GET_MAPPING;
            case "PUT" -> SpringClassNames.PUT_MAPPING;
            case "PATCH" -> SpringClassNames.PATCH_MAPPING;
            case "DELETE" -> SpringClassNames.DELETE_MAPPING;
            default -> SpringClassNames.POST_MAPPING;
        };
        final String path;

        if (action.operatesOnTarget()) {

            path = "/{id}/" + action.pathSegment();
        } else {

            path = "/" + action.pathSegment();
        }
        return AnnotationSpec.builder(mapping).addMember(VALUE, "$S", path).build();
    }
}
