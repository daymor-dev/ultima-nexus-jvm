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
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.action.ActionDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.common.statemachine.TransitionDescriptor;
import dev.daymor.ultimanexus.jvm.processor.java.spring.DomainTypes;
import dev.daymor.ultimanexus.jvm.processor.java.spring.ReactiveLinkClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.ReactorClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.action.ActionMergeExpression;
import dev.daymor.ultimanexus.jvm.processor.java.spring.action.ActionNaming;

/**
 * Generates the reactive {@code {Entity}{Verb}UseCase} {@code @Service} for a
 * method-backed {@code @Transition} on a {@code @PersistR2dbc} entity.
 *
 * <p>
 * The reactive peer of the self-mutation path in {@code ActionUseCaseGenerator}.
 * A {@code @Transition}-annotated business method carries the transition's
 * effect, so the use case bridges the loaded entity to the user's source
 * record, calls the pure method, maps the result back, and merges it onto the
 * loaded entity preserving every server-managed field — here over the reactive
 * output ports, inside a Reactor {@code Mono.flatMap}. The lifecycle guard
 * (refusing an illegal or guard-rejected event with the {@code 409 Conflict}
 * transition-rejected error) and the reactive post-save effects (transition
 * event, history audit) are woven by {@link ReactiveTransitionGuardWeaver}.
 * Reactor stays confined to this generated bean; the port contract it returns
 * is the JDK-native {@code Flow.Publisher}. The merge writes the transition's
 * declared target state rather than the state the method returned, and a
 * result naming any state other than the stored one or that target is refused
 * with the same {@code 409 Conflict} error before anything is saved (see
 * {@link ActionStateGuard}).
 * </p>
 *
 * <p>
 * Only the self-mutation shape is generated: a {@code @Transition} method is
 * always a self-mutation (it returns a new instance of the entity carrying the
 * state change), so the read-only / factory / void action shapes do not arise
 * on the transition path.
 * </p>
 *
 * {@snippet :
 *
 * JavaFile file = new ReactiveActionUseCaseGenerator(metadata, action, transition, "proc.Name").generate();
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactiveTransitionGuardWeaver
 * @see    ReactiveTypeTransitionUseCaseGenerator
 * @since  0.9.0
 */
public final class ReactiveActionUseCaseGenerator {

    /** Constructor-body assignment template. */
    private static final String ASSIGN = "this.$N = $N";

    /** A returned expression line. */
    private static final String RETURN_LINE = "return $L;\n";

    /** The injected scope-resolver field name. */
    private static final String SCOPE_RESOLVER_FIELD = "ownershipScopeResolver";

    /** The resolved ownership policy field name. */
    private static final String POLICY_FIELD = "ownershipPolicy";

    /** The ownership registry constructor parameter name. */
    private static final String REGISTRY_PARAM = "ownershipRegistry";

    /** The command parameter name. */
    private static final String COMMAND_PARAM = "command";

    /** Annotation member {@code "value"}. */
    private static final String VALUE = "value";

    /** Port-accessor return statement template. */
    private static final String RETURN_FIELD = "return $N";

    /** The id field name, excluded from the self-mutation merge. */
    private static final String ID_FIELD = "id";

    /** The entity metadata. */
    private final EntityMetadata metadata;

    /** The self-mutation action backing the transition. */
    private final ActionDescriptor action;

    /** The action-naming helper supplying the use-case, command, and mapper types. */
    private final ActionNaming naming;

    /** Canonical processor name written to {@code @Generated}. */
    private final String processorName;

    /** The user's source record type the transition method lives on. */
    private final ClassName sourceType;

    /** The reactive domain type the use case loads and persists. */
    private final ClassName domainType;

    /** The reactive output-port field name (one bean fulfils both load and save). */
    private final String portField;

    /** The action bridge-mapper field name. */
    private final String mapperField;

    /** The guard / effect weaver. */
    private final ReactiveTransitionGuardWeaver guardWeaver;

    /** The transition the action backs, whose party narrows the rows it loads and writes. */
    private final TransitionDescriptor transition;

    /** The guard keeping the method's result from moving the state off the transition's target. */
    private final ActionStateGuard stateGuard;

    /**
     * Creates a reactive use-case generator for one method-backed transition.
     *
     * @param entityMetadata the entity metadata.
     * @param action         the self-mutation action backing the transition.
     * @param transition     the transition the action backs.
     * @param processor      the canonical processor name.
     */
    public ReactiveActionUseCaseGenerator(
        final EntityMetadata entityMetadata, final ActionDescriptor action, final TransitionDescriptor transition,
        final String processor) {

        this.metadata = entityMetadata;
        this.action = action;
        this.naming = new ActionNaming(entityMetadata);
        this.processorName = processor;
        this.sourceType = entityMetadata.sourceTypeName();
        this.domainType = DomainTypes.domainOf(entityMetadata);
        this.portField = NamingConventions.decapitalize(DomainTypes.writeOutputPortSimpleName(entityMetadata));
        this.mapperField = NamingConventions.decapitalize(naming.actionMapperType().simpleName());
        this.guardWeaver = new ReactiveTransitionGuardWeaver(entityMetadata, transition);
        this.transition = transition;
        this.stateGuard = new ActionStateGuard(entityMetadata, action.methodName(), transition);
    }

    /**
     * Generates the reactive method-backed transition use-case bean.
     *
     * @return the generated Java file.
     */
    public JavaFile generate() {

        final ClassName portType
            = ClassName.get(metadata.packageName(), DomainTypes.writeOutputPortSimpleName(metadata));
        final ClassName mapperType = naming.actionMapperType();
        final TypeSpec.Builder builder = TypeSpec.classBuilder(naming.useCaseType(action).simpleName())
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(SpringClassNames.SERVICE)
            .addAnnotation(generatedAnnotation())
            .addSuperinterface(ParameterizedTypeName.get(StateMachineClassNames.REACTIVE_INPUT_PORT_ACTION,
                metadata.boxedIdType(), domainType, naming.commandType(action), domainType))
            .addField(FieldSpec.builder(portType, portField, Modifier.PRIVATE, Modifier.FINAL).build())
            .addField(FieldSpec.builder(mapperType, mapperField, Modifier.PRIVATE, Modifier.FINAL).build());
        guardWeaver.addCollaborators(builder);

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
        builder.addMethod(constructor(portType, mapperType));
        addInheritedPortAccessors(builder);
        builder.addMethod(invokeMethod());

        return JavaFile.builder(metadata.packageName(), builder.build())
            .indent("    ")
            .skipJavaLangImports(true)
            .build();
    }

    private MethodSpec constructor(final ClassName portType, final ClassName mapperType) {

        final MethodSpec.Builder constructor = MethodSpec.constructorBuilder()
            .addModifiers(Modifier.PUBLIC)
            .addParameter(ParameterSpec.builder(portType, portField).addModifiers(Modifier.FINAL).build())
            .addParameter(ParameterSpec.builder(mapperType, mapperField).addModifiers(Modifier.FINAL).build());
        guardWeaver.contributeConstructorParameters(constructor);
        constructor.addStatement(ASSIGN, portField, portField).addStatement(ASSIGN, mapperField, mapperField);
        guardWeaver.contributeConstructorAssignments(constructor);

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
        return constructor.build();
    }

    private void addInheritedPortAccessors(final TypeSpec.Builder builder) {

        builder.addMethod(MethodSpec.methodBuilder("getReactiveOutputPortFindById")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(ParameterizedTypeName.get(StateMachineClassNames.REACTIVE_OUTPUT_PORT_FIND_BY_ID,
                metadata.boxedIdType(), domainType))
            .addStatement(RETURN_FIELD, portField)
            .build());
        builder.addMethod(MethodSpec.methodBuilder("getReactiveOutputPortSave")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(ParameterizedTypeName.get(StateMachineClassNames.REACTIVE_OUTPUT_PORT_SAVE, domainType))
            .addStatement(RETURN_FIELD, portField)
            .build());
        // No @Override: the use-case interface declares only the load and save accessors, and a
        // transition needs the update port because the row it writes back already exists.
        builder.addMethod(MethodSpec.methodBuilder("getReactiveOutputPortUpdateById")
            .addModifiers(Modifier.PUBLIC)
            .returns(ParameterizedTypeName.get(StateMachineClassNames.REACTIVE_OUTPUT_PORT_UPDATE_BY_ID,
                metadata.boxedIdType(), domainType))
            .addStatement(RETURN_FIELD, portField)
            .build());
    }

    private MethodSpec invokeMethod() {

        final boolean owned = metadata.owned();
        final CodeBlock saved;

        if (owned) {

            saved = guardWeaver.saveFragment(mergeExpression(), "transitionScope");
        } else {

            saved = guardWeaver.saveFragment(mergeExpression());
        }
        final CodeBlock flatMapBody = CodeBlock.builder()
            .add("final $T source = $N.toSource(entity);\n", sourceType, mapperField)
            .add(guardWeaver.guardFragment("source"))
            .add("final $T result = source.$L($L);\n", sourceType, action.methodName(), callArguments())
            .add("final $T mapped = $N.toModel(result);\n", domainType, mapperField)
            .add(stateGuard.refusalFragment())
            .add(RETURN_LINE, saved)
            .build();
        final CodeBlock load;

        // An owned entity is loaded inside the rows the transition's party may move, so a caller outside it gets
        // "not found" and the method never runs for them.
        if (owned) {

            load = CodeBlock.of("$T.toFlux($N.findById(transitionScope, $N.$L())).next()\n",
                ReactorClassNames.REACTOR_FLOW, portField, COMMAND_PARAM, ID_FIELD);
        } else {

            load = CodeBlock.of("$T.toFlux(getReactiveOutputPortFindById().findById($N.$L())).next()\n",
                ReactorClassNames.REACTOR_FLOW, COMMAND_PARAM, ID_FIELD);
        }
        final CodeBlock flat = CodeBlock.builder()
            .add(load)
            .add(".switchIfEmpty($T.error(new $T($T.class, $N.$L())))\n", ReactorClassNames.MONO,
                StateMachineClassNames.NOT_FOUND_EXCEPTION, domainType, COMMAND_PARAM, ID_FIELD)
            .add(".flatMap(entity -> {\n")
            .indent()
            .add(flatMapBody)
            .unindent()
            .add("})")
            .build();
        final CodeBlock pipeline;

        if (owned) {

            pipeline = CodeBlock.builder()
                .add("$N.scopeFor($N).flatMap(scope -> {\n", SCOPE_RESOLVER_FIELD, POLICY_FIELD)
                .indent()
                .add("final $T transitionScope = scope.$L();\n", ReactiveLinkClassNames.OWNERSHIP_SCOPE,
                    transition.scopeMethod())
                .add(RETURN_LINE, flat)
                .unindent()
                .add("})")
                .build();
        } else {

            pipeline = flat;
        }
        return MethodSpec.methodBuilder("invoke")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(ParameterizedTypeName.get(StateMachineClassNames.FLOW.nestedClass("Publisher"), domainType))
            .addParameter(
                ParameterSpec.builder(naming.commandType(action), COMMAND_PARAM).addModifiers(Modifier.FINAL).build())
            .addStatement("return $L", guardWeaver.transactional(pipeline))
            .build();
    }

    private CodeBlock mergeExpression() {

        return ActionMergeExpression.of(metadata, stateGuard);
    }

    private String callArguments() {

        final StringJoiner joiner = new StringJoiner(", ");

        for (final ActionDescriptor.Parameter parameter: action.parameters()) {

            joiner.add(COMMAND_PARAM + "." + parameter.name() + "()");
        }
        return joiner.toString();
    }

    private AnnotationSpec generatedAnnotation() {

        return AnnotationSpec.builder(Generated.class).addMember(VALUE, "$S", processorName).build();
    }
}
