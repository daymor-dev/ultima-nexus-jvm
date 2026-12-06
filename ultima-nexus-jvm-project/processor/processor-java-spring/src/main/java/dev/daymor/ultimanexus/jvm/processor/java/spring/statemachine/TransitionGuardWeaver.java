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

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.common.element.GetterNames;
import dev.daymor.ultimanexus.jvm.processor.common.statemachine.TransitionDescriptor;
import dev.daymor.ultimanexus.jvm.processor.java.spring.CompareAndSetSurface;
import dev.daymor.ultimanexus.jvm.processor.java.spring.DomainTypes;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.event.EntityEventRecordGenerator;
import dev.daymor.ultimanexus.jvm.processor.java.spring.event.SpringEventClassNames;

/**
 * Weaves the lifecycle guard for a transition-backed action into the
 * generated use-case bean.
 *
 * <p>
 * A {@code @Transition}-annotated business method is auto-discovered as an
 * ordinary self-mutation action, so the action use case already loads the
 * entity, bridges it to the user's source record, calls the method, and
 * saves the result. This weaver adds the lifecycle gate to that same body:
 * the injected {@code {Entity}Transitions} bean, the constructor wiring for
 * it, and the {@code invoke} statements that refuse an event not legal from
 * the entity's current state — or refused by the transition's guard
 * predicate — with the {@code 409 Conflict}
 * {@code dev.daymor.ultimanexus.jvm.application.exception.TransitionRejectedException}.
 * Keeping the gate here keeps the state-machine concern out of the action
 * generator, which stays focused on the transport-neutral effect.
 * </p>
 *
 * {@snippet :
 *
 * TransitionGuardWeaver weaver = new TransitionGuardWeaver(metadata, transition);
 * weaver.addCollaborator(typeBuilder);
 * weaver.contributeConstructorParameter(constructorBuilder);
 * weaver.contributeConstructorAssignment(constructorBuilder);
 * weaver.weave(invokeBuilder); // after the entity is loaded and bridged to source
 * }
 *
 * @author Malcolm Rozé
 * @see    TransitionTableGenerator
 * @since  0.9.0
 */
public final class TransitionGuardWeaver {

    /** Constructor-body assignment template. */
    private static final String ASSIGN = "this.$N = $N";

    /** The injected event-publisher port field name. */
    private static final String EVENT_PUBLISHER_FIELD = "eventPublisher";

    /** The injected transition-history port field name. */
    private static final String HISTORY_PORT_FIELD = "transitionHistoryPort";

    /** The opening of every refusal message about an event. */
    private static final String EVENT_PREFIX = "Event '";

    /** The injected transition-handler field name. */
    private static final String HANDLER_FIELD = "transitionHandler";

    /** The injected security-context accessor provider whose subject a handler is told. */
    private static final String CALLER_FIELD = "callerAccessor";

    /** The security package holding the accessor and the caller helper. */
    private static final String SECURITY_PACKAGE = "dev.daymor.ultimanexus.jvm.application.contract.security";

    /** The caller helper. */
    private static final ClassName CALLER_NAMES = ClassName.get(SECURITY_PACKAGE, "CallerNames");

    /** The entity metadata supplying the state field and naming. */
    private final EntityMetadata metadata;

    /** The transition this guard enforces. */
    private final TransitionDescriptor transition;

    /** The injected transition-table bean field name. */
    private final String transitionsField;

    /** The use case's output-port field name, the port the conditional write goes through. */
    private final String portField;

    /** Whether a {@code TransitionedEvent} is published after the transition commits. */
    private final boolean eventsEnabled;

    /** Whether a {@code transition_history} audit row is appended after the transition commits. */
    private final boolean historyEnabled;

    /**
     * Creates a guard weaver for one transition-backed action.
     *
     * <p>
     * When the entity opts into events ({@code @Events} publishing
     * anything), the weaver also injects the
     * {@code dev.daymor.ultimanexus.jvm.application.contract.event.EventPublisherPort}
     * and publishes a {@code {Entity}TransitionedEvent} after a permitted
     * transition saves — so a state change surfaces as a domain event on the
     * same publisher CRUD changes use.
     * </p>
     *
     * @param entityMetadata the entity metadata.
     * @param transition     the transition the action backs.
     */
    public TransitionGuardWeaver(final EntityMetadata entityMetadata, final TransitionDescriptor transition) {

        this.metadata = entityMetadata;
        this.transition = transition;
        this.transitionsField
            = NamingConventions.decapitalize(new StateMachineNaming(entityMetadata).transitionsType().simpleName());
        this.portField = NamingConventions.decapitalize(DomainTypes.writeOutputPortSimpleName(entityMetadata));
        this.eventsEnabled = entityMetadata.dtoContext().eventsConfig().publishesAny();
        this.historyEnabled = entityMetadata.stateMachine().history();
    }

    /**
     * Returns whether this transition has a post-save side effect — a
     * published {@code TransitionedEvent} and/or a {@code transition_history}
     * audit row — and therefore whether the use case must route the
     * self-mutation save through {@link #emitTransitionReturn} rather than a
     * plain save-and-return.
     *
     * @return {@code true} when the transition publishes an event or records
     *         history.
     */
    public boolean hasPostSaveEffect() {

        return eventsEnabled || historyEnabled;
    }

    /**
     * Adds the injected {@code {Entity}Transitions} collaborator field to
     * the use-case type.
     *
     * @param typeBuilder the use-case type builder.
     */
    public void addCollaborator(final TypeSpec.Builder typeBuilder) {

        typeBuilder
            .addField(FieldSpec.builder(transitionsType(), transitionsField, Modifier.PRIVATE, Modifier.FINAL).build());

        if (eventsEnabled) {

            typeBuilder.addField(
                FieldSpec
                    .builder(SpringEventClassNames.EVENT_PUBLISHER_PORT, EVENT_PUBLISHER_FIELD, Modifier.PRIVATE,
                        Modifier.FINAL)
                    .build());
        }

        if (transition.hasHandler()) {

            typeBuilder
                .addField(FieldSpec.builder(handlerType(), HANDLER_FIELD, Modifier.PRIVATE, Modifier.FINAL).build())
                .addField(
                    FieldSpec.builder(callerAccessorType(), CALLER_FIELD, Modifier.PRIVATE, Modifier.FINAL).build());
        }

        if (historyEnabled) {

            typeBuilder.addField(
                FieldSpec
                    .builder(StateMachineClassNames.TRANSITION_HISTORY_PORT, HISTORY_PORT_FIELD, Modifier.PRIVATE,
                        Modifier.FINAL)
                    .build());
        }
    }

    /**
     * Adds the {@code {Entity}Transitions} parameter — and the event
     * publisher when the entity publishes transition events — to the
     * use-case constructor.
     *
     * @param constructor the constructor builder.
     */
    public void contributeConstructorParameter(final MethodSpec.Builder constructor) {

        constructor.addParameter(
            ParameterSpec.builder(transitionsType(), transitionsField).addModifiers(Modifier.FINAL).build());

        if (eventsEnabled) {

            constructor
                .addParameter(ParameterSpec.builder(SpringEventClassNames.EVENT_PUBLISHER_PORT, EVENT_PUBLISHER_FIELD)
                    .addModifiers(Modifier.FINAL)
                    .build());
        }

        if (transition.hasHandler()) {

            constructor.addParameter(ParameterSpec.builder(handlerType(), HANDLER_FIELD)
                .addAnnotation(AnnotationSpec.builder(StateMachineClassNames.QUALIFIER)
                    .addMember("value", "$S", transition.handler())
                    .build())
                .addModifiers(Modifier.FINAL)
                .build());
            constructor.addParameter(
                ParameterSpec.builder(callerAccessorType(), CALLER_FIELD).addModifiers(Modifier.FINAL).build());
        }

        if (historyEnabled) {

            constructor
                .addParameter(ParameterSpec.builder(StateMachineClassNames.TRANSITION_HISTORY_PORT, HISTORY_PORT_FIELD)
                    .addModifiers(Modifier.FINAL)
                    .build());
        }
    }

    /**
     * Adds the collaborator assignments to the use-case constructor body.
     *
     * @param constructor the constructor builder.
     */
    public void contributeConstructorAssignment(final MethodSpec.Builder constructor) {

        constructor.addStatement(ASSIGN, transitionsField, transitionsField);

        if (eventsEnabled) {

            constructor.addStatement(ASSIGN, EVENT_PUBLISHER_FIELD, EVENT_PUBLISHER_FIELD);
        }

        if (transition.hasHandler()) {

            constructor.addStatement(ASSIGN, HANDLER_FIELD, HANDLER_FIELD)
                .addStatement(ASSIGN, CALLER_FIELD, CALLER_FIELD);
        }

        if (historyEnabled) {

            constructor.addStatement(ASSIGN, HISTORY_PORT_FIELD, HISTORY_PORT_FIELD);
        }
    }

    /**
     * Wraps the body of a transition's use case so it runs with the transition's party in force.
     *
     * <p>
     * On an owned entity with a second subject ({@code alsoReadableBy}) the load and the compare-and-set write of
     * a transition must reach exactly the rows the transition's party may move: the owner, the second subject, or
     * either. The ownership bean the persistence adapter asks for its scope reads that party from
     * {@code TransitionScopes}, so the body runs inside {@code TransitionScopes.call(...)}. Any other entity keeps
     * its body as written.
     * </p>
     *
     * @param  body the statements of the use case's {@code invoke}, ending in a {@code return}.
     * @return      the statements, wrapped when the entity has a second subject.
     */
    public CodeBlock inPartyScope(final CodeBlock body) {

        if (!metadata.owned() || !metadata.ownership().twoParty()) {

            return body;
        }
        final ClassName scopes = ClassName.get(SECURITY_PACKAGE, "TransitionScopes");

        return CodeBlock.builder()
            .add("return $T.call($T.Party.$L, () -> {\n", scopes, scopes, transition.by())
            .indent()
            .add(body)
            .unindent()
            .add("});\n")
            .build();
    }

    private static ParameterizedTypeName callerAccessorType() {

        return ParameterizedTypeName.get(SpringClassNames.OBJECT_PROVIDER,
            ClassName.get(SECURITY_PACKAGE, "SecurityContextAccessor"));
    }

    /**
     * Emits the self-mutation save followed by the transition's post-save
     * side effects — publishing a {@code {Entity}TransitionedEvent} when the
     * entity opts into events, and appending a {@code transition_history}
     * audit row when {@code @StateMachine(history = true)} — then returns the
     * saved model. The side effects run inside the action's write
     * transaction, so an event consumer bound to {@code AFTER_COMMIT} and the
     * history row both observe only committed transitions.
     *
     * @param method     the {@code invoke} method builder.
     * @param saveTarget the merge expression saved (the transitioned model).
     */
    public void emitTransitionReturn(final MethodSpec.Builder method, final Object saveTarget) {

        if (CompareAndSetSurface.persistsConditionally(metadata)) {

            // Compare-and-set: the row moves only while it still holds the state this call loaded, decided by
            // the store in the statement that writes. A concurrent transition that got there first leaves
            // nothing to write, and the caller is refused like any other illegal event.
            method.addStatement(
                "final $T saved = $N.updateByIdIf(entity.getId(), $T.of($T.of($S, $T.EQ, currentState)), $L)"
                    + ".orElseThrow(() -> new $T($S))",
                DomainTypes.domainOf(metadata), portField, SpringClassNames.FILTER_REQUEST,
                SpringClassNames.FILTER_CRITERION, metadata.stateMachine().stateField(),
                SpringClassNames.FILTER_OPERATOR, saveTarget, StateMachineClassNames.TRANSITION_REJECTED_EXCEPTION,
                concurrentRefusal());
        } else {

            method.addStatement("final $T saved = getOutputPortSave().save($L)", DomainTypes.domainOf(metadata),
                saveTarget);
        }

        if (transition.hasHandler()) {

            // The side effect runs in the transition's transaction: an exception rolls the whole move back.
            method.addStatement("$N.handle(new $T<>(entity, saved, $S, $T.of($N.getIfAvailable())))", HANDLER_FIELD,
                StateMachineClassNames.TRANSITION_CONTEXT, transition.event(), CALLER_NAMES, CALLER_FIELD);
        }

        if (eventsEnabled) {

            method.addStatement("$N.publish(new $T(saved))", EVENT_PUBLISHER_FIELD, transitionedEventType());
        }

        if (historyEnabled) {

            method.addStatement("$N.record(new $T($S, saved.getId(), $S, $S, $S, $T.now(), null))", HISTORY_PORT_FIELD,
                StateMachineClassNames.TRANSITION_RECORD, metadata.entitySimpleName(), transition.from(),
                transition.to(), transition.event(), StateMachineClassNames.INSTANT);
        }
        method.addStatement("return saved");
    }

    /**
     * The message of the refusal a lost compare-and-set raises.
     *
     * @return the refusal message.
     */
    String concurrentRefusal() {

        return EVENT_PREFIX
            + transition.event()
            + "' lost to a concurrent change: the entity is no longer in the state "
            + "this call loaded it in";
    }

    private ParameterizedTypeName handlerType() {

        return ParameterizedTypeName.get(StateMachineClassNames.TRANSITION_HANDLER, DomainTypes.domainOf(metadata));
    }

    private ClassName transitionedEventType() {

        final String eventPackage = metadata.packageName() + '.' + EntityEventRecordGenerator.EVENT_SUBPACKAGE;
        return ClassName.get(eventPackage,
            EntityEventRecordGenerator.transitionedEventSimpleName(metadata.entitySimpleName()));
    }

    /**
     * Weaves the guard statements onto an {@code invoke} body that has
     * already loaded {@code entity} and bridged it to {@code source}.
     *
     * @param method the {@code invoke} method builder being assembled.
     */
    public void weave(final MethodSpec.Builder method) {

        final TypeName stateType = stateType();
        final String stateGetter = GetterNames.toGetterName(metadata.stateMachine().stateField(), stateType);
        method.addStatement("final $T currentState = entity.$L()", stateType, stateGetter);
        method.beginControlFlow("if (!$N.permits(currentState, $S))", transitionsField, transition.event())
            .addStatement("throw new $T($S + currentState)", StateMachineClassNames.TRANSITION_REJECTED_EXCEPTION,
                EVENT_PREFIX + transition.event() + "' is not legal from state ")
            .endControlFlow();

        if (transition.isGuarded()) {

            method.beginControlFlow("if (!source.$L())", transition.guard())
                .addStatement("throw new $T($S)", StateMachineClassNames.TRANSITION_REJECTED_EXCEPTION,
                    "Guard '" + transition.guard() + "' rejected event '" + transition.event() + "'")
                .endControlFlow();
        }
    }

    private ClassName transitionsType() {

        return new StateMachineNaming(metadata).transitionsType();
    }

    private TypeName stateType() {

        final TypeName stateEnum = metadata.stateMachine().stateEnumType();

        if (stateEnum == null) {

            return TypeName.OBJECT;
        }
        return stateEnum;
    }
}
