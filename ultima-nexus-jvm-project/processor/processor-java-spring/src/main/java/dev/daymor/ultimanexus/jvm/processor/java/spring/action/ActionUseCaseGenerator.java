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
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.action.ActionDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.action.ActionShape;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;
import dev.daymor.ultimanexus.jvm.processor.common.statemachine.TransitionDescriptor;
import dev.daymor.ultimanexus.jvm.processor.java.spring.DomainTypes;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.statemachine.ActionStateGuard;
import dev.daymor.ultimanexus.jvm.processor.java.spring.statemachine.TransitionGuardWeaver;

/**
 * Generates the transport-neutral use-case bean for one business action —
 * {@code {Entity}{Verb}UseCase}.
 *
 * <p>
 * The bean implements the use-case base matching the action's shape,
 * supplying the output ports it inherits from the entity's persistence
 * bean and a typed {@code invoke} body. Except for a static query, the
 * body bridges the loaded domain instance to the user's source record
 * through the per-entity {@code {Entity}ActionMapper}:
 * </p>
 * <ul>
 * <li><strong>self-mutation</strong>: load → bridge to source → call →
 * patch the result back onto the managed instance → save;</li>
 * <li><strong>void</strong>: load → bridge to source → call (no save),
 * returning {@code null};</li>
 * <li><strong>query</strong>: load → bridge to source → call, returning
 * the computed value (no save);</li>
 * <li><strong>static factory</strong>: call the user's static method →
 * bridge the produced source to a new domain instance → save;</li>
 * <li><strong>static query</strong>: call the user's static method,
 * returning its value (no port, no bridge, no save);</li>
 * <li><strong>bulk mutation</strong>: implement the filtered-set seams of
 * {@code InputPortBulkAction} — the base loads the matching set, calls the
 * generated {@code applyTo} (bridge → call → patch) on each, and saves.</li>
 * </ul>
 *
 * <p>
 * On a {@code @StateMachine} entity the patch-back of a self-mutation and a
 * bulk mutation never writes the state field from the method's result: the
 * {@link ActionStateGuard} keeps the stored state for a plain action, writes
 * the declared target for a transition-backed one, and refuses — with the
 * {@code 409 Conflict} {@code TransitionRejectedException}, before anything
 * is saved — a result naming any other state.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class ActionUseCaseGenerator {

    /** Constructor-body assignment template. */
    private static final String ASSIGN = "this.$N = $N";

    /** Single-field return statement template. */
    private static final String RETURN_FIELD = "return $N";

    /** Loads the action's target entity from the command id. */
    private static final String LOAD_ENTITY = "final $T entity = loadEntity(command.$L())";

    /** Bridges the loaded entity to the user's source record. */
    private static final String TO_SOURCE = "final $T source = $N.toSource(entity)";

    /** Calls the user's method on the bridged source, capturing the result. */
    private static final String CALL_SOURCE = "final $T result = source.$L($L)";

    /** Maps the source result to a typed entity so embeddable / enum fields convert before the merge. */
    private static final String MAP_RESULT = "final $T mapped = $N.toModel(result)";

    /** Persists the target entity (static-factory path, no merge). */
    private static final String SAVE_ENTITY = "return getOutputPortSave().save(entity)";

    /** Returns a single emitted code-block expression. */
    private static final String RETURN_EXPRESSION = "return $L";

    /** The save-output-port accessor method name. */
    private static final String GET_OUTPUT_PORT_SAVE = "getOutputPortSave";

    /** The action command parameter name. */
    private static final String COMMAND_PARAM = "command";

    /**
     * The default cap on rows a bulk action mutates, matching the
     * framework's filtered-write default — a safety bound against an
     * unbounded filter selecting the whole table.
     */
    private static final String DEFAULT_BULK_ROW_CAP = "10_000";

    /** The entity metadata. */
    private final EntityMetadata metadata;

    /** The action this use case wraps. */
    private final ActionDescriptor action;

    /** The shared naming helper. */
    private final ActionNaming naming;

    /** The canonical processor name for {@code @Generated}. */
    private final String processorName;

    /** The source-record type carrying the user's pure method. */
    private final ClassName sourceType;

    /** The domain type the action loads and persists. */
    private final ClassName domainType;

    /** The output-port bean field name. */
    private final String portField;

    /** The action-mapper field name. */
    private final String mapperField;

    /**
     * The lifecycle-guard weaver when this action backs a transition, or
     * {@code null} when the action is an ordinary business action with no
     * state-machine guard.
     */
    @Nullable
    private final TransitionGuardWeaver guardWeaver;

    /** The guard keeping the action's patch-back from moving a state-machine state. */
    private final ActionStateGuard stateGuard;

    /**
     * Creates a use-case generator for one ordinary business action with no
     * lifecycle guard.
     *
     * @param metadata      the entity metadata.
     * @param action        the action to wrap.
     * @param naming        the shared naming helper.
     * @param processorName the canonical processor name.
     */
    public ActionUseCaseGenerator(
        final EntityMetadata metadata, final ActionDescriptor action, final ActionNaming naming,
        final String processorName) {

        this(metadata, action, naming, processorName, null);
    }

    /**
     * Creates a use-case generator for one action, optionally guarded by a
     * lifecycle transition.
     *
     * <p>
     * When {@code lifecycleTransition} is non-{@code null} the generated
     * {@code invoke} body reads the loaded entity's current state, refuses
     * the call with a {@code 409 Conflict}
     * {@code TransitionRejectedException} when the event is not legal from
     * that state, and — when the transition declares a guard — evaluates the
     * guard predicate against the bridged source before applying the change.
     * </p>
     *
     * @param metadata            the entity metadata.
     * @param action              the action to wrap.
     * @param naming              the shared naming helper.
     * @param processorName       the canonical processor name.
     * @param lifecycleTransition the transition this action backs, or
     *                            {@code null} for an unguarded action.
     */
    public ActionUseCaseGenerator(
        final EntityMetadata metadata, final ActionDescriptor action, final ActionNaming naming,
        final String processorName, final @Nullable TransitionDescriptor lifecycleTransition) {

        this.metadata = metadata;
        this.action = action;
        this.naming = naming;
        this.processorName = processorName;
        this.sourceType = metadata.sourceTypeName();
        this.domainType = DomainTypes.domainOf(metadata);
        this.portField = NamingConventions.decapitalize(DomainTypes.writeOutputPortSimpleName(metadata));
        this.mapperField = NamingConventions.decapitalize(naming.actionMapperType().simpleName());
        this.stateGuard = new ActionStateGuard(metadata, action.methodName(), lifecycleTransition);

        if (lifecycleTransition == null) {

            this.guardWeaver = null;
        } else {

            this.guardWeaver = new TransitionGuardWeaver(metadata, lifecycleTransition);
        }
    }

    /**
     * Generates the use-case bean as a {@link JavaFile}.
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

        final AnnotationSpec transactional = transactionalAnnotation();

        if (transactional != null) {

            builder.addAnnotation(transactional);
        }

        if (action.isBulk()) {

            addBulkMembers(builder);
        } else {

            if (action.shape() != ActionShape.STATIC_QUERY) {

                addCollaborators(builder);
            }
            builder.addMethod(invokeMethod());
        }

        return JavaFile.builder(metadata.packageName(), builder.build())
            .indent("    ")
            .skipJavaLangImports(true)
            .build();
    }

    private void addCollaborators(final TypeSpec.Builder builder) {

        final ClassName portType
            = ClassName.get(metadata.packageName(), DomainTypes.writeOutputPortSimpleName(metadata));
        final ClassName mapperType = naming.actionMapperType();

        builder.addField(FieldSpec.builder(portType, portField, Modifier.PRIVATE, Modifier.FINAL).build())
            .addField(FieldSpec.builder(mapperType, mapperField, Modifier.PRIVATE, Modifier.FINAL).build());

        if (guardWeaver != null) {

            guardWeaver.addCollaborator(builder);
        }
        builder.addMethod(constructor(portType, mapperType));
        addInheritedPortAccessors(builder);
    }

    private void addBulkMembers(final TypeSpec.Builder builder) {

        final ClassName portType
            = ClassName.get(metadata.packageName(), DomainTypes.writeOutputPortSimpleName(metadata));
        final ClassName mapperType = naming.actionMapperType();

        builder.addField(FieldSpec.builder(portType, portField, Modifier.PRIVATE, Modifier.FINAL).build())
            .addField(FieldSpec.builder(mapperType, mapperField, Modifier.PRIVATE, Modifier.FINAL).build())
            .addMethod(constructor(portType, mapperType));

        builder.addMethod(MethodSpec.methodBuilder("getOutputPortFindAllFiltered")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(ParameterizedTypeName.get(SpringClassNames.OUTPUT_PORT_FIND_ALL_FILTERED, metadata.boxedIdType(),
                domainType))
            .addStatement(RETURN_FIELD, portField)
            .build());
        builder.addMethod(MethodSpec.methodBuilder(GET_OUTPUT_PORT_SAVE)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(ParameterizedTypeName.get(SpringClassNames.OUTPUT_PORT_SAVE, domainType))
            .addStatement(RETURN_FIELD, portField)
            .build());
        builder.addMethod(MethodSpec.methodBuilder("filterOf")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(SpringClassNames.FILTER_REQUEST)
            .addParameter(
                ParameterSpec.builder(naming.commandType(action), COMMAND_PARAM).addModifiers(Modifier.FINAL).build())
            .addStatement("return $N.$L()", COMMAND_PARAM, ActionCommandRecordGenerator.FILTER_COMPONENT)
            .build());
        builder.addMethod(MethodSpec.methodBuilder("maxAffectedRows")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(TypeName.INT)
            .addStatement(RETURN_EXPRESSION, DEFAULT_BULK_ROW_CAP)
            .build());
        builder.addMethod(bulkApplyToMethod());
    }

    private MethodSpec bulkApplyToMethod() {

        final MethodSpec.Builder method = MethodSpec.methodBuilder("applyTo")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(domainType)
            .addParameter(ParameterSpec.builder(domainType, "entity").addModifiers(Modifier.FINAL).build())
            .addParameter(
                ParameterSpec.builder(naming.commandType(action), COMMAND_PARAM).addModifiers(Modifier.FINAL).build());
        method.addStatement(TO_SOURCE, sourceType, mapperField);
        method.addStatement(CALL_SOURCE, sourceType, action.methodName(), callArguments());
        method.addStatement(MAP_RESULT, domainType, mapperField);
        stateGuard.weave(method);
        method.addStatement(RETURN_EXPRESSION, mergeExpression());
        return method.build();
    }

    private TypeName baseInterface() {

        if (action.isBulk()) {

            return ParameterizedTypeName.get(ActionClassNames.INPUT_PORT_BULK_ACTION, metadata.boxedIdType(),
                domainType, naming.commandType(action));
        }

        if (action.operatesOnTarget()) {

            return ParameterizedTypeName.get(ActionClassNames.INPUT_PORT_ACTION, metadata.boxedIdType(), domainType,
                naming.commandType(action), returnModelType());
        }
        return staticBaseInterface();
    }

    private TypeName staticBaseInterface() {

        if (action.shape() == ActionShape.STATIC_QUERY) {

            return ParameterizedTypeName.get(ActionClassNames.INPUT_PORT_STATIC_QUERY_ACTION,
                naming.commandType(action), returnModelType());
        }
        return ParameterizedTypeName.get(ActionClassNames.INPUT_PORT_FACTORY_ACTION, domainType,
            naming.commandType(action), returnModelType());
    }

    private TypeName returnModelType() {

        return switch (action.shape()) {

            case SELF_MUTATION, STATIC_FACTORY, BULK_MUTATION -> domainType;
            case VOID -> ClassName.get(Void.class);
            case QUERY, STATIC_QUERY -> action.returnType().box();
        };
    }

    private MethodSpec constructor(final ClassName portType, final ClassName mapperType) {

        final MethodSpec.Builder constructor = MethodSpec.constructorBuilder()
            .addModifiers(Modifier.PUBLIC)
            .addParameter(ParameterSpec.builder(portType, portField).addModifiers(Modifier.FINAL).build())
            .addParameter(ParameterSpec.builder(mapperType, mapperField).addModifiers(Modifier.FINAL).build());

        if (guardWeaver != null) {

            guardWeaver.contributeConstructorParameter(constructor);
        }
        constructor.addStatement(ASSIGN, portField, portField).addStatement(ASSIGN, mapperField, mapperField);

        if (guardWeaver != null) {

            guardWeaver.contributeConstructorAssignment(constructor);
        }
        return constructor.build();
    }

    private void addInheritedPortAccessors(final TypeSpec.Builder builder) {

        builder.addMethod(MethodSpec.methodBuilder(GET_OUTPUT_PORT_SAVE)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(ParameterizedTypeName.get(SpringClassNames.OUTPUT_PORT_SAVE, domainType))
            .addStatement(RETURN_FIELD, portField)
            .build());

        if (action.operatesOnTarget()) {

            builder.addMethod(MethodSpec.methodBuilder("getOutputPortFindById")
                .addAnnotation(Override.class)
                .addModifiers(Modifier.PUBLIC)
                .returns(ParameterizedTypeName.get(SpringClassNames.OUTPUT_PORT_FIND_BY_ID, metadata.boxedIdType(),
                    domainType))
                .addStatement(RETURN_FIELD, portField)
                .build());
            builder.addMethod(MethodSpec.methodBuilder("getModelClass")
                .addAnnotation(Override.class)
                .addModifiers(Modifier.PUBLIC)
                .returns(ParameterizedTypeName.get(ClassName.get(Class.class), domainType))
                .addStatement("return $T.class", domainType)
                .build());
        }
    }

    private MethodSpec invokeMethod() {

        final MethodSpec.Builder method = MethodSpec.methodBuilder("invoke")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(returnModelType())
            .addParameter(
                ParameterSpec.builder(naming.commandType(action), COMMAND_PARAM).addModifiers(Modifier.FINAL).build());
        final MethodSpec.Builder body = MethodSpec.methodBuilder("body");

        if (action.operatesOnTarget()) {

            body.addStatement(LOAD_ENTITY, domainType, ActionCommandRecordGenerator.ID_COMPONENT);
            body.addStatement(TO_SOURCE, sourceType, mapperField);

            if (guardWeaver != null) {

                guardWeaver.weave(body);
            }
        }

        switch (action.shape()) {

            case SELF_MUTATION -> emitSelfMutation(body);
            case VOID -> {

                body.addStatement("source.$L($L)", action.methodName(), callArguments());
                body.addStatement("return null");
            }
            case QUERY -> body.addStatement("return source.$L($L)", action.methodName(), callArguments());
            case STATIC_FACTORY -> {

                body.addStatement("final $T source = $T.$L($L)", sourceType, sourceType, action.methodName(),
                    callArguments());
                body.addStatement("final $T entity = $N.toModel(source)", domainType, mapperField);
                body.addStatement(SAVE_ENTITY);
            }
            case STATIC_QUERY
                -> body.addStatement("return $T.$L($L)", sourceType, action.methodName(), callArguments());
            default -> {

                // ActionShape is exhaustively handled above; this arm is unreachable.
            }
        }

        if (guardWeaver == null) {

            return method.addCode(body.build().code).build();
        }
        return method.addCode(guardWeaver.inPartyScope(body.build().code)).build();
    }

    private void emitSelfMutation(final MethodSpec.Builder method) {

        method.addStatement(CALL_SOURCE, sourceType, action.methodName(), callArguments());
        method.addStatement(MAP_RESULT, domainType, mapperField);
        stateGuard.weave(method);

        if (guardWeaver != null) {

            guardWeaver.emitTransitionReturn(method, mergeExpression());
        } else {

            method.addStatement("return getOutputPortSave().save($L)", mergeExpression());
        }
    }

    private @Nullable AnnotationSpec transactionalAnnotation() {

        if (action.shape() == ActionShape.STATIC_QUERY) {

            return null;
        }

        if (action.persistsResult()) {

            return AnnotationSpec.builder(ActionClassNames.TRANSACTIONAL).build();
        }
        return AnnotationSpec.builder(ActionClassNames.TRANSACTIONAL).addMember("readOnly", "$L", true).build();
    }

    private String callArguments() {

        final StringJoiner joiner = new StringJoiner(", ");

        for (final ActionDescriptor.Parameter parameter: action.parameters()) {

            joiner.add(COMMAND_PARAM + "." + parameter.name() + "()");
        }
        return joiner.toString();
    }

    /**
     * Builds the in-place merge of a self-mutation's mapped result onto
     * the loaded {@code entity}.
     *
     * <p>
     * The framework's domain types are immutable (builder, no setters), so
     * a MapStruct {@code @MappingTarget} merge cannot write them in place.
     * Instead the loaded entity's {@code toBuilder()} seeds every
     * server-managed field (id, version, soft-delete marker, audit
     * columns, relationships) and each non-id scalar is overwritten from
     * {@code mapped} — the source result first mapped to the entity type
     * so embeddable and enum fields are converted to the entity's field
     * types (the source {@code Address} becomes the entity's
     * {@code AddressEmbeddable}, not copied raw). The result is a new
     * instance carrying the action's change with every managed field
     * preserved. The state field of a {@code @StateMachine} entity is never
     * copied from {@code mapped}: the {@link ActionStateGuard} decides it.
     * </p>
     *
     * @return the merge expression {@code entity.toBuilder()....build()}.
     */
    private CodeBlock mergeExpression() {

        return ActionMergeExpression.of(metadata, stateGuard);
    }
}
