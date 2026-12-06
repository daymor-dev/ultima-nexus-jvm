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

package dev.daymor.ultimanexus.jvm.processor.java.spring.statemachine;

import java.util.ArrayList;
import java.util.List;
import java.util.StringJoiner;

import javax.annotation.processing.Generated;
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
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.common.element.GetterNames;
import dev.daymor.ultimanexus.jvm.processor.common.statemachine.TransitionDescriptor;
import dev.daymor.ultimanexus.jvm.processor.java.spring.DomainTypes;
import dev.daymor.ultimanexus.jvm.processor.java.spring.ReactiveLinkClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.ReactorClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.action.ActionClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.action.ActionNaming;

/**
 * Generates the reactive {@code {Entity}TransitionsController}
 * {@code @RestController} exposing the lifecycle surface for a reactive
 * ({@code @PersistR2dbc} + {@code @ExposeReactiveRest}) state-machine entity:
 * {@code GET /{path}/{id}/transitions} (the events legal from the current
 * state) and a {@code POST /{path}/{id}/{event}} drive endpoint per transition.
 *
 * <p>
 * The reactive peer of {@link TransitionsControllerGenerator}. Where the
 * blocking transitions controller drives only the type-level transitions (the
 * method-backed ones are woven into the blocking MVC controller), the reactive
 * controller drives <em>both</em> — the reactive REST stack has no action
 * controller weave, so every transition's {@code POST /{id}/{event}} endpoint
 * lives here. Each endpoint bridges the reactive use case's
 * {@code Flow.Publisher} result to a {@code Mono<ResponseEntity<M>>}; the
 * transitions query bridges to a {@code Mono<ResponseEntity<Set<String>>>}, a
 * {@code 404} when the entity is absent. A method-backed transition that
 * carries parameters binds them from the request body and rebinds the target
 * id from the path.
 * </p>
 *
 * {@snippet :
 *
 * JavaFile file = new ReactiveTransitionsControllerGenerator(metadata, "proc.Name").generate();
 * }
 *
 * @author Malcolm Rozé
 * @see    TransitionsControllerGenerator
 * @see    ReactiveTypeTransitionUseCaseGenerator
 * @since  0.9.0
 */
public final class ReactiveTransitionsControllerGenerator {

    /** Suffix of the generated reactive transitions controller. */
    private static final String SUFFIX = "TransitionsController";

    /** The injected reactive find-by-id input-port field name. */
    private static final String FIND_BY_ID_FIELD = "findByIdPort";

    /** The injected scope-resolver field name. */
    private static final String SCOPE_RESOLVER_FIELD = "ownershipScopeResolver";

    /** The resolved ownership policy field name. */
    private static final String POLICY_FIELD = "ownershipPolicy";

    /** The ownership registry constructor parameter name. */
    private static final String REGISTRY_PARAM = "ownershipRegistry";

    /** The id path-variable name. */
    private static final String ID_PARAM = "id";

    /** The request-body parameter name for a parameterized transition. */
    private static final String BODY_PARAM = "command";

    /** Constructor-body assignment template. */
    private static final String ASSIGN = "this.$N = $N";

    /** Annotation member {@code "value"}. */
    private static final String VALUE = "value";

    /** Entity metadata supplying names, id type, state machine, and REST path. */
    private final EntityMetadata metadata;

    /** Canonical processor name written to {@code @Generated}. */
    private final String processorName;

    /** The resolved state-machine naming helper. */
    private final StateMachineNaming naming;

    /** The injected transition-table bean field name. */
    private final String transitionsField;

    /**
     * Creates a generator for the entity's reactive transitions controller.
     *
     * @param entityMetadata the entity metadata; its
     *                       {@link EntityMetadata#hasStateMachine()} must be
     *                       {@code true}.
     * @param processor      the canonical processor name.
     */
    public ReactiveTransitionsControllerGenerator(final EntityMetadata entityMetadata, final String processor) {

        this.metadata = entityMetadata;
        this.processorName = processor;
        this.naming = new StateMachineNaming(entityMetadata);
        this.transitionsField = NamingConventions.decapitalize(naming.transitionsType().simpleName());
    }

    /**
     * Generates the reactive transitions controller class.
     *
     * @return the generated Java file.
     */
    public JavaFile generate() {

        final ClassName modelType = DomainTypes.domainOf(metadata);
        final TypeName idType = metadata.boxedIdType();
        final ParameterizedTypeName findByIdType;

        if (metadata.owned()) {

            findByIdType = ParameterizedTypeName.get(StateMachineClassNames.REACTIVE_INPUT_PORT_FIND_BY_ID_OWNED,
                idType, modelType);
        } else {

            findByIdType
                = ParameterizedTypeName.get(StateMachineClassNames.REACTIVE_INPUT_PORT_FIND_BY_ID, idType, modelType);
        }
        final List<TransitionDescriptor> transitions = transitions();

        final TypeSpec.Builder builder = TypeSpec.classBuilder(metadata.entitySimpleName() + SUFFIX)
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(SpringClassNames.REST_CONTROLLER)
            .addAnnotation(requestMapping())
            .addAnnotation(generatedAnnotation())
            .addField(FieldSpec.builder(findByIdType, FIND_BY_ID_FIELD, Modifier.PRIVATE, Modifier.FINAL).build())
            .addField(FieldSpec.builder(naming.transitionsType(), transitionsField, Modifier.PRIVATE, Modifier.FINAL)
                .build());

        for (final TransitionDescriptor transition: transitions) {

            builder.addField(FieldSpec
                .builder(useCaseType(metadata, transition), useCaseField(transition), Modifier.PRIVATE, Modifier.FINAL)
                .build());
        }

        if (metadata.owned()) {

            builder
                .addField(
                    FieldSpec
                        .builder(ReactiveLinkClassNames.REACTIVE_SCOPE_RESOLVER, SCOPE_RESOLVER_FIELD, Modifier.PRIVATE,
                            Modifier.FINAL)
                        .build())
                .addField(FieldSpec
                    .builder(ReactiveLinkClassNames.OWNERSHIP_POLICY, POLICY_FIELD, Modifier.PRIVATE, Modifier.FINAL)
                    .build());
        }
        builder.addMethod(constructor(findByIdType, transitions)).addMethod(transitionsEndpoint(idType));

        for (final TransitionDescriptor transition: transitions) {

            builder.addMethod(driveEndpoint(transition, idType, modelType));
        }

        return JavaFile.builder(metadata.packageName(), builder.build())
            .indent("    ")
            .skipJavaLangImports(true)
            .build();
    }

    private List<TransitionDescriptor> transitions() {

        return new ArrayList<>(metadata.stateMachine().publicTransitions());
    }

    /**
     * Returns the use-case class a drive endpoint of the transition injects: the method-backed action's use case, or
     * the generated type-level transition use case.
     *
     * @param  metadata   the entity metadata.
     * @param  transition the transition.
     * @return            the use-case type.
     */
    public static ClassName useCaseType(final EntityMetadata metadata, final TransitionDescriptor transition) {

        if (transition.hasMethod()) {

            return new ActionNaming(metadata).useCaseType(actionFor(metadata, transition));
        }
        return TypeTransitionUseCaseGenerator.useCaseType(metadata, transition);
    }

    /**
     * Returns the command class a drive endpoint of the transition builds from the path id and the request body.
     *
     * @param  metadata   the entity metadata.
     * @param  transition the transition.
     * @return            the command type.
     */
    public static ClassName commandType(final EntityMetadata metadata, final TransitionDescriptor transition) {

        if (transition.hasMethod()) {

            return new ActionNaming(metadata).commandType(actionFor(metadata, transition));
        }
        return TypeTransitionUseCaseGenerator.commandType(metadata, transition);
    }

    /**
     * Returns the action a method-backed transition runs.
     *
     * @param  metadata   the entity metadata.
     * @param  transition the method-backed transition.
     * @return            its action.
     */
    public static ActionDescriptor actionFor(final EntityMetadata metadata, final TransitionDescriptor transition) {

        for (final ActionDescriptor candidate: metadata.actions().actions()) {

            if (candidate.methodName().equals(transition.methodName())) {

                return candidate;
            }
        }
        throw new IllegalStateException("No action backs transition method " + transition.methodName());
    }

    private static String useCaseField(final TransitionDescriptor transition) {

        return NamingConventions.decapitalize(transition.event()) + "UseCase";
    }

    private
        MethodSpec constructor(final ParameterizedTypeName findByIdType, final List<TransitionDescriptor> transitions) {

        final MethodSpec.Builder constructor = MethodSpec.constructorBuilder()
            .addModifiers(Modifier.PUBLIC)
            .addParameter(ParameterSpec.builder(findByIdType, FIND_BY_ID_FIELD).addModifiers(Modifier.FINAL).build())
            .addParameter(
                ParameterSpec.builder(naming.transitionsType(), transitionsField).addModifiers(Modifier.FINAL).build());

        for (final TransitionDescriptor transition: transitions) {

            constructor.addParameter(ParameterSpec.builder(useCaseType(metadata, transition), useCaseField(transition))
                .addModifiers(Modifier.FINAL)
                .build());
        }
        constructor.addStatement(ASSIGN, FIND_BY_ID_FIELD, FIND_BY_ID_FIELD)
            .addStatement(ASSIGN, transitionsField, transitionsField);

        if (metadata.owned()) {

            constructor
                .addParameter(
                    ParameterSpec.builder(ReactiveLinkClassNames.REACTIVE_SCOPE_RESOLVER, SCOPE_RESOLVER_FIELD)
                        .addModifiers(Modifier.FINAL)
                        .build())
                .addParameter(ParameterSpec.builder(ReactiveLinkClassNames.OWNERSHIP_REGISTRY, REGISTRY_PARAM)
                    .addModifiers(Modifier.FINAL)
                    .build())
                .addStatement(ASSIGN, SCOPE_RESOLVER_FIELD, SCOPE_RESOLVER_FIELD)
                .addStatement("this.$N = $N.policyFor($S).orElseThrow()", POLICY_FIELD, REGISTRY_PARAM,
                    metadata.entitySimpleName());
        }

        for (final TransitionDescriptor transition: transitions) {

            constructor.addStatement(ASSIGN, useCaseField(transition), useCaseField(transition));
        }
        return constructor.build();
    }

    private MethodSpec driveEndpoint(
        final TransitionDescriptor transition, final TypeName idType, final ClassName modelType) {

        final ClassName commandType = commandType(metadata, transition);
        final MethodSpec.Builder method = MethodSpec.methodBuilder(transition.event())
            .addAnnotation(AnnotationSpec.builder(StateMachineClassNames.POST_MAPPING)
                .addMember(VALUE, "$S", "/{id}/" + NamingConventions.toKebabCase(transition.event()))
                .build())
            .addModifiers(Modifier.PUBLIC)
            .returns(ParameterizedTypeName.get(ReactorClassNames.MONO,
                ParameterizedTypeName.get(SpringClassNames.RESPONSE_ENTITY, modelType)))
            .addParameter(ParameterSpec.builder(idType, ID_PARAM)
                .addAnnotation(StateMachineClassNames.PATH_VARIABLE)
                .addModifiers(Modifier.FINAL)
                .build());
        final List<ActionDescriptor.Parameter> parameters = bodyParameters(transition);

        if (parameters.isEmpty()) {

            method.addStatement("return $T.toFlux($N.invoke(new $T($N))).next().map($T::ok)",
                ReactorClassNames.REACTOR_FLOW, useCaseField(transition), commandType, ID_PARAM,
                SpringClassNames.RESPONSE_ENTITY);
            return method.build();
        }
        method
            .addParameter(ParameterSpec.builder(commandType, BODY_PARAM)
                .addAnnotation(ActionClassNames.REQUEST_BODY)
                .addModifiers(Modifier.FINAL)
                .build())
            .addStatement("return $T.toFlux($N.invoke(new $T($N, $L))).next().map($T::ok)",
                ReactorClassNames.REACTOR_FLOW, useCaseField(transition), commandType, ID_PARAM,
                bodyArguments(parameters), SpringClassNames.RESPONSE_ENTITY);
        return method.build();
    }

    private List<ActionDescriptor.Parameter> bodyParameters(final TransitionDescriptor transition) {

        if (!transition.hasMethod()) {

            return List.of();
        }
        return actionFor(metadata, transition).parameters();
    }

    private static String bodyArguments(final List<ActionDescriptor.Parameter> parameters) {

        final StringJoiner joiner = new StringJoiner(", ");

        for (final ActionDescriptor.Parameter parameter: parameters) {

            joiner.add(BODY_PARAM + "." + parameter.name() + "()");
        }
        return joiner.toString();
    }

    private MethodSpec transitionsEndpoint(final TypeName idType) {

        final TypeName stateType = stateType();
        final String stateGetter = GetterNames.toGetterName(metadata.stateMachine().stateField(), stateType);
        final ParameterizedTypeName responseType = ParameterizedTypeName.get(ReactorClassNames.MONO,
            ParameterizedTypeName.get(SpringClassNames.RESPONSE_ENTITY,
                ParameterizedTypeName.get(StateMachineClassNames.SET, StateMachineClassNames.STRING)));
        // An owned entity answers only for the rows the caller's scope reaches, so the second subject of a
        // two-party entity sees the legal events of their own row and a stranger gets the answer an absent row gives.
        final MethodSpec.Builder method = MethodSpec.methodBuilder("transitions");
        return methodBody(method, stateGetter, responseType, idType);
    }

    private MethodSpec methodBody(
        final MethodSpec.Builder method, final String stateGetter, final ParameterizedTypeName responseType,
        final TypeName idType) {

        final CodeBlock body;

        if (metadata.owned()) {

            body = CodeBlock.of(
                "return $N.scopeFor($N).flatMap(scope -> $T.toFlux($N.findById(scope, $N)).next()"
                    + ".map(entity -> $T.ok($N.legalEvents(entity.$L()))))",
                SCOPE_RESOLVER_FIELD, POLICY_FIELD, ReactorClassNames.REACTOR_FLOW, FIND_BY_ID_FIELD, ID_PARAM,
                SpringClassNames.RESPONSE_ENTITY, transitionsField, stateGetter);
        } else {

            body = CodeBlock.of(
                "return $T.toFlux($N.findById($N)).next().map(entity -> $T.ok($N.legalEvents(entity.$L())))",
                ReactorClassNames.REACTOR_FLOW, FIND_BY_ID_FIELD, ID_PARAM, SpringClassNames.RESPONSE_ENTITY,
                transitionsField, stateGetter);
        }
        return method
            .addAnnotation(AnnotationSpec.builder(StateMachineClassNames.GET_MAPPING)
                .addMember(VALUE, "$S", "/{id}/transitions")
                .build())
            .addModifiers(Modifier.PUBLIC)
            .returns(responseType)
            .addParameter(ParameterSpec.builder(idType, ID_PARAM)
                .addAnnotation(StateMachineClassNames.PATH_VARIABLE)
                .addModifiers(Modifier.FINAL)
                .build())
            .addStatement(body)
            .build();
    }

    private AnnotationSpec requestMapping() {

        return AnnotationSpec.builder(SpringClassNames.REQUEST_MAPPING)
            .addMember(VALUE, "$S", metadata.restPath())
            .build();
    }

    private TypeName stateType() {

        final TypeName stateEnum = metadata.stateMachine().stateEnumType();

        if (stateEnum == null) {

            return TypeName.OBJECT;
        }
        return stateEnum;
    }

    private AnnotationSpec generatedAnnotation() {

        return AnnotationSpec.builder(Generated.class).addMember(VALUE, "$S", processorName).build();
    }
}
