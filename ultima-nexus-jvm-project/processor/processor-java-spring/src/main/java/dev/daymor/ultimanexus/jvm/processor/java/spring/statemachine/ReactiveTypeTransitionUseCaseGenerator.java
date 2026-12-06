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
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.common.statemachine.TransitionDescriptor;
import dev.daymor.ultimanexus.jvm.processor.java.spring.DomainTypes;
import dev.daymor.ultimanexus.jvm.processor.java.spring.ReactiveLinkClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.ReactorClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;

/**
 * Generates the reactive {@code {Entity}{Event}UseCase} {@code @Service} for a
 * pure type-level transition on a {@code @PersistR2dbc} entity.
 *
 * <p>
 * The reactive peer of {@link TypeTransitionUseCaseGenerator}. A type-level
 * {@code @Transition} declares a plain state change with no backing business
 * method, so the framework performs the state set itself — here over the
 * reactive output ports. The generated use case implements the
 * transport-neutral {@code ReactiveInputPortAction} over the entity's id-only
 * transition command: its {@code invoke} composes a Reactor pipeline that
 * loads the entity reactively, refuses an illegal or guard-rejected event with
 * the {@code 409 Conflict} transition-rejected error inside the pipeline,
 * rebuilds the entity with the state field set to the transition's target,
 * saves it, and runs the same reactive post-save effects (transition event,
 * history audit) the blocking path does. Reactor stays confined to this
 * generated bean; the port contract it returns is the JDK-native
 * {@code Flow.Publisher}.
 * </p>
 *
 * {@snippet :
 *
 * JavaFile file = new ReactiveTypeTransitionUseCaseGenerator(metadata, transition, "proc.Name").generate();
 *
 * // Produces (for a type-level @Transition from OPEN on "archive" to ARCHIVED):
 * // @Service
 * // public class TicketArchiveUseCase implements the reactive action port {
 * // public Flow.Publisher<TicketEntity> invoke(TicketArchiveCommand command) {
 * // return ReactorFlow.toFlow(writeTransaction.run(load(id).next()
 * // .switchIfEmpty(Mono.error(notFound))
 * // .flatMap(entity -> { guard; return save(entity.toBuilder().status(ARCHIVED).build()); })));
 * // }
 * // }
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactiveTransitionGuardWeaver
 * @see    TypeTransitionUseCaseGenerator
 * @since  0.9.0
 */
public final class ReactiveTypeTransitionUseCaseGenerator {

    /** Constructor-body assignment template. */
    private static final String ASSIGN = "this.$N = $N";

    /** The command parameter name. */
    private static final String COMMAND_PARAM = "command";

    /** Annotation member {@code "value"}. */
    private static final String VALUE = "value";

    /** The not-found fallback of the load. */
    private static final String SWITCH_IF_EMPTY = ".switchIfEmpty($T.error(new $T($T.class, $N.id())))\n";

    /** The opening of the guarded write. */
    private static final String FLAT_MAP_ENTITY = ".flatMap(entity -> {\n";

    /** A returned expression line. */
    private static final String RETURN_LINE = "return $L;\n";

    /** The use case method name. */
    private static final String INVOKE = "invoke";

    /** The nested publisher type name. */
    private static final String PUBLISHER = "Publisher";

    /** A return statement. */
    private static final String RETURN_STATEMENT = "return $L";

    /** The loaded entity's local name. */
    private static final String ENTITY = "entity";

    /** The injected scope-resolver field name. */
    private static final String SCOPE_RESOLVER_FIELD = "ownershipScopeResolver";

    /** The resolved ownership policy field name. */
    private static final String POLICY_FIELD = "ownershipPolicy";

    /** The ownership registry constructor parameter name. */
    private static final String REGISTRY_PARAM = "ownershipRegistry";

    /** Port-accessor return statement template. */
    private static final String RETURN_FIELD = "return $N";

    /** The entity metadata. */
    private final EntityMetadata metadata;

    /** The type-level transition this use case drives. */
    private final TransitionDescriptor transition;

    /** Canonical processor name written to {@code @Generated}. */
    private final String processorName;

    /** The reactive domain type the transition loads and persists. */
    private final ClassName domainType;

    /** The reactive output-port field name (one bean fulfils both load and save). */
    private final String portField;

    /** The guard / effect weaver shared shape with the method-backed path. */
    private final ReactiveTransitionGuardWeaver guardWeaver;

    /**
     * Creates a reactive use-case generator for one type-level transition.
     *
     * @param entityMetadata the entity metadata.
     * @param transition     the methodless type-level transition.
     * @param processor      the canonical processor name.
     */
    public ReactiveTypeTransitionUseCaseGenerator(
        final EntityMetadata entityMetadata, final TransitionDescriptor transition, final String processor) {

        this.metadata = entityMetadata;
        this.transition = transition;
        this.processorName = processor;
        this.domainType = DomainTypes.domainOf(entityMetadata);
        this.portField = NamingConventions.decapitalize(DomainTypes.writeOutputPortSimpleName(entityMetadata));
        this.guardWeaver = new ReactiveTransitionGuardWeaver(entityMetadata, transition);
    }

    /**
     * Generates the reactive type-level transition use-case bean.
     *
     * @return the generated Java file.
     */
    public JavaFile generate() {

        final ClassName portType
            = ClassName.get(metadata.packageName(), DomainTypes.writeOutputPortSimpleName(metadata));
        final TypeSpec.Builder builder
            = TypeSpec.classBuilder(TypeTransitionUseCaseGenerator.useCaseType(metadata, transition).simpleName())
                .addModifiers(Modifier.PUBLIC)
                .addAnnotation(SpringClassNames.SERVICE)
                .addAnnotation(generatedAnnotation())
                .addSuperinterface(
                    ParameterizedTypeName.get(StateMachineClassNames.REACTIVE_INPUT_PORT_ACTION, metadata.boxedIdType(),
                        domainType, TypeTransitionUseCaseGenerator.commandType(metadata, transition), domainType))
                .addField(FieldSpec.builder(portType, portField, Modifier.PRIVATE, Modifier.FINAL).build());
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
        builder.addMethod(constructor(portType));
        addInheritedPortAccessors(builder);
        builder.addMethod(invokeMethod());

        return JavaFile.builder(metadata.packageName(), builder.build())
            .indent("    ")
            .skipJavaLangImports(true)
            .build();
    }

    private MethodSpec constructor(final ClassName portType) {

        final MethodSpec.Builder constructor = MethodSpec.constructorBuilder()
            .addModifiers(Modifier.PUBLIC)
            .addParameter(ParameterSpec.builder(portType, portField).addModifiers(Modifier.FINAL).build());
        guardWeaver.contributeConstructorParameters(constructor);
        constructor.addStatement(ASSIGN, portField, portField);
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

        final TypeName stateType = stateType();
        final String stateField = metadata.stateMachine().stateField();
        final CodeBlock setStateMerge
            = CodeBlock.of("entity.toBuilder().$L($T.$L).build()", stateField, stateType, transition.to());

        if (metadata.owned()) {

            return ownedInvokeMethod(setStateMerge);
        }
        final CodeBlock pipeline = CodeBlock.builder()
            .add("$T.toFlux(getReactiveOutputPortFindById().findById($N.id())).next()\n",
                ReactorClassNames.REACTOR_FLOW, COMMAND_PARAM)
            .add(SWITCH_IF_EMPTY, ReactorClassNames.MONO, StateMachineClassNames.NOT_FOUND_EXCEPTION, domainType,
                COMMAND_PARAM)
            .add(FLAT_MAP_ENTITY)
            .indent()
            .add(guardWeaver.guardFragment(ENTITY))
            .add(RETURN_LINE, guardWeaver.saveFragment(setStateMerge))
            .unindent()
            .add("})")
            .build();
        return MethodSpec.methodBuilder(INVOKE)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(ParameterizedTypeName.get(StateMachineClassNames.FLOW.nestedClass(PUBLISHER), domainType))
            .addParameter(
                ParameterSpec.builder(TypeTransitionUseCaseGenerator.commandType(metadata, transition), COMMAND_PARAM)
                    .addModifiers(Modifier.FINAL)
                    .build())
            .addStatement(RETURN_STATEMENT, guardWeaver.transactional(pipeline))
            .build();
    }

    // The transition of an owned entity is loaded and written inside the rows the caller may move, which the
    // transition's party narrows further: the narrowing is the same query that scopes every owned read, so a caller
    // outside the party gets "not found" and the guard never has to learn who is calling.
    private MethodSpec ownedInvokeMethod(final CodeBlock setStateMerge) {

        final CodeBlock pipeline = CodeBlock.builder()
            .add("$N.scopeFor($N).flatMap(scope -> {\n", SCOPE_RESOLVER_FIELD, POLICY_FIELD)
            .indent()
            .add("final $T transitionScope = scope.$L();\n", ReactiveLinkClassNames.OWNERSHIP_SCOPE, scopeMethod())
            .add("return $T.toFlux($N.findById(transitionScope, $N.id())).next()\n", ReactorClassNames.REACTOR_FLOW,
                portField, COMMAND_PARAM)
            .add(SWITCH_IF_EMPTY, ReactorClassNames.MONO, StateMachineClassNames.NOT_FOUND_EXCEPTION, domainType,
                COMMAND_PARAM)
            .add(FLAT_MAP_ENTITY)
            .indent()
            .add(guardWeaver.guardFragment(ENTITY))
            .add(RETURN_LINE, guardWeaver.saveFragment(setStateMerge, "transitionScope"))
            .unindent()
            .add("});\n")
            .unindent()
            .add("})")
            .build();
        return MethodSpec.methodBuilder(INVOKE)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(ParameterizedTypeName.get(StateMachineClassNames.FLOW.nestedClass(PUBLISHER), domainType))
            .addParameter(
                ParameterSpec.builder(TypeTransitionUseCaseGenerator.commandType(metadata, transition), COMMAND_PARAM)
                    .addModifiers(Modifier.FINAL)
                    .build())
            .addStatement(RETURN_STATEMENT, guardWeaver.transactional(pipeline))
            .build();
    }

    private String scopeMethod() {

        return switch (transition.by()) {

            case TransitionDescriptor.OWNER -> "ownerOnly";
            case TransitionDescriptor.PARTY -> "partyOnly";
            default -> "transitionable";
        };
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
