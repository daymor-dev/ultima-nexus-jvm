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

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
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
import dev.daymor.ultimanexus.jvm.processor.java.spring.DomainTypes;
import dev.daymor.ultimanexus.jvm.processor.java.spring.ReactiveLinkClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.ReactorClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.statemachine.ActionStateGuard;
import dev.daymor.ultimanexus.jvm.processor.java.spring.statemachine.StateMachineClassNames;

/**
 * Generates the reactive use case of a business action that no state-machine
 * transition backs, for every action shape.
 *
 * <p>
 * The peer of {@link ActionUseCaseGenerator} for the reactive stack. The use
 * case implements the neutral reactive input port of its shape and composes the
 * action as one publisher over the reactive output ports: an instance action
 * loads the row, runs the user's method on its source view and writes the
 * result back; a static factory builds and saves a new row; a static query only
 * computes; a bulk action runs the method over every row its filter selects,
 * bounded by the affected-row cap. A write runs in one reactive transaction.
 * </p>
 *
 * <p>
 * On an {@code @OwnedBy} entity an instance action loads and writes inside the
 * caller's ownership scope, so a row the caller may not touch is "not found"
 * and the method never runs for it.
 * </p>
 *
 * {@snippet :
 *
 * JavaFile file = new ReactivePlainActionUseCaseGenerator(metadata, action, naming, "proc.Name").generate();
 * }
 *
 * @author Malcolm Rozé
 * @see    ActionUseCaseGenerator
 * @since  0.9.0
 */
public final class ReactivePlainActionUseCaseGenerator {

    /** Constructor-body assignment template. */
    private static final String ASSIGN = "this.$N = $N";

    /** Template of a one-line accessor body. */
    private static final String RETURN_FIELD = "return $N";

    /** Template of a returned value. */
    private static final String RETURN_VALUE = "return $L";

    /** The name of the command parameter. */
    private static final String COMMAND_PARAM = "command";

    /** The write-transaction field. */
    private static final String TRANSACTION_FIELD = "writeTransaction";

    /** The ownership scope resolver field. */
    private static final String SCOPE_RESOLVER_FIELD = "ownershipScopeResolver";

    /** The ownership policy field. */
    private static final String POLICY_FIELD = "ownershipPolicy";

    /** The registry the policy is looked up in. */
    private static final String REGISTRY_PARAM = "ownershipRegistry";

    /** The cap one bulk invocation may write. */
    private static final String DEFAULT_BULK_ROW_CAP = "10_000";

    /** The entity metadata. */
    private final EntityMetadata metadata;

    /** The action. */
    private final ActionDescriptor action;

    /** The shared action naming helper. */
    private final ActionNaming naming;

    /** The canonical processor name for {@code @Generated}. */
    private final String processorName;

    /** The user's source type. */
    private final ClassName sourceType;

    /** The domain type. */
    private final ClassName domainType;

    /** The write output port field name. */
    private final String portField;

    /** The action mapper field name. */
    private final String mapperField;

    /** The state-machine guard of an entity that has one. */
    private final ActionStateGuard stateGuard;

    /**
     * Creates the generator of one action's reactive use case.
     *
     * @param metadata      the entity metadata.
     * @param action        the action, which no transition backs.
     * @param naming        the shared action naming helper.
     * @param processorName the canonical processor name.
     */
    public ReactivePlainActionUseCaseGenerator(
        final EntityMetadata metadata, final ActionDescriptor action, final ActionNaming naming,
        final String processorName) {

        this.metadata = metadata;
        this.action = action;
        this.naming = naming;
        this.processorName = processorName;
        this.sourceType = metadata.sourceTypeName();
        this.domainType = DomainTypes.domainOf(metadata);
        this.portField = NamingConventions.decapitalize(DomainTypes.writeOutputPortSimpleName(metadata));
        this.mapperField = NamingConventions.decapitalize(naming.actionMapperType().simpleName());
        this.stateGuard = new ActionStateGuard(metadata, action.methodName(), null);
    }

    /**
     * Generates the use case as a {@link JavaFile}.
     *
     * @return the generated Java file.
     */
    public JavaFile generate() {

        final TypeSpec.Builder builder = TypeSpec.classBuilder(naming.useCaseType(action).simpleName())
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(SpringClassNames.SERVICE)
            .addAnnotation(
                AnnotationSpec.builder(ProcessorClassNames.GENERATED).addMember("value", "$S", processorName).build())
            .addSuperinterface(baseInterface());

        addCollaborators(builder);
        builder.addMethod(constructor());
        addPortAccessors(builder);

        if (action.isBulk()) {

            addBulkMembers(builder);
        }
        builder.addMethod(invokeMethod());
        return JavaFile.builder(metadata.packageName(), builder.build())
            .indent("    ")
            .skipJavaLangImports(true)
            .build();
    }

    private boolean usesStore() {

        return action.shape() != ActionShape.STATIC_QUERY;
    }

    private boolean ownedInstance() {

        return metadata.owned() && action.operatesOnTarget();
    }

    private ClassName portType() {

        return ClassName.get(metadata.packageName(), DomainTypes.writeOutputPortSimpleName(metadata));
    }

    private TypeName resultType() {

        return switch (action.shape()) {

            case SELF_MUTATION, STATIC_FACTORY -> domainType;
            case VOID -> ClassName.get(Void.class);
            case QUERY, STATIC_QUERY -> action.returnType().box();
            case BULK_MUTATION -> ParameterizedTypeName.get(ActionClassNames.BULK_RESULT, domainType);
        };
    }

    private TypeName baseInterface() {

        return switch (action.shape()) {

            case SELF_MUTATION, VOID, QUERY
                -> ParameterizedTypeName.get(StateMachineClassNames.REACTIVE_INPUT_PORT_ACTION, metadata.boxedIdType(),
                    domainType, naming.commandType(action), resultType());
            case STATIC_FACTORY -> ParameterizedTypeName.get(ReactiveActionClassNames.INPUT_PORT_FACTORY_ACTION,
                domainType, naming.commandType(action), domainType);
            case STATIC_QUERY -> ParameterizedTypeName.get(ReactiveActionClassNames.INPUT_PORT_STATIC_QUERY_ACTION,
                naming.commandType(action), resultType());
            case BULK_MUTATION -> ParameterizedTypeName.get(ReactiveActionClassNames.INPUT_PORT_BULK_ACTION,
                metadata.boxedIdType(), domainType, naming.commandType(action));
        };
    }

    private void addCollaborators(final TypeSpec.Builder builder) {

        if (usesStore()) {

            builder.addField(FieldSpec.builder(portType(), portField, Modifier.PRIVATE, Modifier.FINAL).build())
                .addField(FieldSpec.builder(naming.actionMapperType(), mapperField, Modifier.PRIVATE, Modifier.FINAL)
                    .build());
        }

        if (action.persistsResult()) {

            builder.addField(
                FieldSpec
                    .builder(ReactorClassNames.REACTIVE_WRITE_TRANSACTION, TRANSACTION_FIELD, Modifier.PRIVATE,
                        Modifier.FINAL)
                    .build());
        }

        if (ownedInstance()) {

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
    }

    private MethodSpec constructor() {

        final MethodSpec.Builder constructor = MethodSpec.constructorBuilder().addModifiers(Modifier.PUBLIC);

        if (usesStore()) {

            addParameter(constructor, portType(), portField);
            addParameter(constructor, naming.actionMapperType(), mapperField);
            constructor.addStatement(ASSIGN, portField, portField).addStatement(ASSIGN, mapperField, mapperField);
        }

        if (action.persistsResult()) {

            addParameter(constructor, ReactorClassNames.REACTIVE_WRITE_TRANSACTION, TRANSACTION_FIELD);
            constructor.addStatement(ASSIGN, TRANSACTION_FIELD, TRANSACTION_FIELD);
        }

        if (ownedInstance()) {

            addParameter(constructor, ReactiveLinkClassNames.REACTIVE_SCOPE_RESOLVER, SCOPE_RESOLVER_FIELD);
            addParameter(constructor, ReactiveLinkClassNames.OWNERSHIP_REGISTRY, REGISTRY_PARAM);
            constructor.addStatement(ASSIGN, SCOPE_RESOLVER_FIELD, SCOPE_RESOLVER_FIELD)
                .addStatement("this.$N = $N.policyFor($S).orElseThrow()", POLICY_FIELD, REGISTRY_PARAM,
                    metadata.entitySimpleName());
        }
        return constructor.build();
    }

    private static void addParameter(final MethodSpec.Builder constructor, final TypeName type, final String name) {

        constructor.addParameter(ParameterSpec.builder(type, name).addModifiers(Modifier.FINAL).build());
    }

    private void addPortAccessors(final TypeSpec.Builder builder) {

        if (action.operatesOnTarget()) {

            builder.addMethod(accessor("getReactiveOutputPortFindById", ParameterizedTypeName
                .get(StateMachineClassNames.REACTIVE_OUTPUT_PORT_FIND_BY_ID, metadata.boxedIdType(), domainType)));
        }

        if (action.isBulk()) {

            builder.addMethod(accessor("getReactiveOutputPortFindAllFiltered", ParameterizedTypeName
                .get(ReactiveActionClassNames.OUTPUT_PORT_FIND_ALL_FILTERED, metadata.boxedIdType(), domainType)));
            builder.addMethod(accessor("getReactiveOutputPortUpdateById", ParameterizedTypeName
                .get(StateMachineClassNames.REACTIVE_OUTPUT_PORT_UPDATE_BY_ID, metadata.boxedIdType(), domainType)));
        } else if (usesStore()) {

            builder.addMethod(accessor("getReactiveOutputPortSave",
                ParameterizedTypeName.get(StateMachineClassNames.REACTIVE_OUTPUT_PORT_SAVE, domainType)));
        }
    }

    private MethodSpec accessor(final String name, final TypeName type) {

        return MethodSpec.methodBuilder(name)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(type)
            .addStatement(RETURN_FIELD, portField)
            .build();
    }

    private void addBulkMembers(final TypeSpec.Builder builder) {

        builder.addMethod(MethodSpec.methodBuilder("filterOf")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(SpringClassNames.FILTER_REQUEST)
            .addParameter(commandParameter())
            .addStatement("return $N.$L()", COMMAND_PARAM, ActionCommandRecordGenerator.FILTER_COMPONENT)
            .build());
        builder.addMethod(MethodSpec.methodBuilder("maxAffectedRows")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(TypeName.INT)
            .addStatement(RETURN_VALUE, DEFAULT_BULK_ROW_CAP)
            .build());
        final MethodSpec.Builder apply = MethodSpec.methodBuilder("applyTo")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(domainType)
            .addParameter(ParameterSpec.builder(domainType, "entity").addModifiers(Modifier.FINAL).build())
            .addParameter(commandParameter())
            .addStatement("final $T source = $N.toSource(entity)", sourceType, mapperField)
            .addStatement("final $T result = source.$L($L)", sourceType, action.methodName(), callArguments())
            .addStatement("final $T mapped = $N.toModel(result)", domainType, mapperField);
        stateGuard.weave(apply);
        builder.addMethod(apply.addStatement(RETURN_VALUE, ActionMergeExpression.of(metadata, stateGuard)).build());
    }

    private ParameterSpec commandParameter() {

        return ParameterSpec.builder(naming.commandType(action), COMMAND_PARAM).addModifiers(Modifier.FINAL).build();
    }

    private MethodSpec invokeMethod() {

        return MethodSpec.methodBuilder("invoke")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(ParameterizedTypeName.get(StateMachineClassNames.FLOW.nestedClass("Publisher"), resultType()))
            .addParameter(commandParameter())
            .addStatement(RETURN_VALUE, new ReactiveActionPipeline(metadata, action, naming).build())
            .build();
    }

    private String callArguments() {

        return ReactiveActionPipeline.callArguments(action);
    }
}
