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
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.common.element.GetterNames;
import dev.daymor.ultimanexus.jvm.processor.common.statemachine.TransitionDescriptor;
import dev.daymor.ultimanexus.jvm.processor.java.spring.DomainTypes;
import dev.daymor.ultimanexus.jvm.processor.java.spring.ReactorClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.event.EntityEventRecordGenerator;

/**
 * Weaves the lifecycle guard and post-save effects for a transition into a
 * <em>reactive</em> use-case bean.
 *
 * <p>
 * The reactive peer of {@link TransitionGuardWeaver}. Where the blocking
 * weaver emits sequential statements onto an {@code invoke} body, this weaver
 * contributes {@link CodeBlock} fragments that slot into a Reactor
 * {@code Mono.flatMap} pipeline: a guard fragment that refuses an illegal or
 * guard-rejected event by returning {@code Mono.error(...)} with the
 * {@code 409 Conflict}
 * {@code dev.daymor.ultimanexus.jvm.application.exception.TransitionRejectedException},
 * and a save fragment that publishes the
 * {@code {Entity}TransitionedEvent} through the reactive event-publisher port
 * and appends a {@code transition_history} row before emitting the saved
 * model. The blocking history port is a synchronous JDBC write, so it is
 * deferred onto a bounded-elastic scheduler — the framework-correct way to
 * fold a blocking call into a reactive pipeline without stalling the event
 * loop.
 * </p>
 *
 * {@snippet :
 *
 * ReactiveTransitionGuardWeaver weaver = new ReactiveTransitionGuardWeaver(metadata, transition);
 * weaver.addCollaborators(typeBuilder);
 * weaver.contributeConstructorParameters(constructorBuilder);
 * weaver.contributeConstructorAssignments(constructorBuilder);
 * CodeBlock guard = weaver.guardFragment();      // refuse illegal / guarded events
 * CodeBlock save = weaver.saveFragment(merged);  // save + reactive event + history
 * }
 *
 * @author Malcolm Rozé
 * @see    TransitionGuardWeaver
 * @see    ReactiveTypeTransitionUseCaseGenerator
 * @since  0.9.0
 */
public final class ReactiveTransitionGuardWeaver {

    /** Constructor-body assignment template. */
    private static final String ASSIGN = "this.$N = $N";

    /** The injected write-transaction seam the transition's load and save run in. */
    private static final String WRITE_TRANSACTION_FIELD = "writeTransaction";

    /** Reactor pipeline fragment terminated by a newline for readable emission. */
    private static final String FRAGMENT_LINE = "$L\n";

    /** The injected reactive event-publisher port field name. */
    private static final String EVENT_PUBLISHER_FIELD = "eventPublisher";

    /** The injected transition-history port field name. */
    private static final String HISTORY_PORT_FIELD = "transitionHistoryPort";

    /** The opening of every refusal message about an event. */
    private static final String EVENT_PREFIX = "Event '";

    /** The injected transition-handler field name. */
    private static final String HANDLER_FIELD = "transitionHandler";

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
     * Creates a reactive guard weaver for one transition.
     *
     * @param entityMetadata the entity metadata.
     * @param transition     the transition the use case drives.
     */
    public ReactiveTransitionGuardWeaver(final EntityMetadata entityMetadata, final TransitionDescriptor transition) {

        this.metadata = entityMetadata;
        this.transition = transition;
        this.transitionsField
            = NamingConventions.decapitalize(new StateMachineNaming(entityMetadata).transitionsType().simpleName());
        this.portField = NamingConventions.decapitalize(DomainTypes.writeOutputPortSimpleName(entityMetadata));
        this.eventsEnabled = entityMetadata.dtoContext().eventsConfig().publishesAny();
        this.historyEnabled = entityMetadata.stateMachine().history();
    }

    /**
     * Adds the injected collaborator fields — the {@code {Entity}Transitions}
     * bean, and the reactive event-publisher port and transition-history port
     * when enabled — to the use-case type.
     *
     * @param typeBuilder the use-case type builder.
     */
    public void addCollaborators(final TypeSpec.Builder typeBuilder) {

        typeBuilder
            .addField(FieldSpec.builder(transitionsType(), transitionsField, Modifier.PRIVATE, Modifier.FINAL).build())
            .addField(
                FieldSpec
                    .builder(ReactorClassNames.REACTIVE_WRITE_TRANSACTION, WRITE_TRANSACTION_FIELD, Modifier.PRIVATE,
                        Modifier.FINAL)
                    .build());

        if (eventsEnabled) {

            typeBuilder.addField(
                FieldSpec
                    .builder(StateMachineClassNames.REACTIVE_EVENT_PUBLISHER_PORT, EVENT_PUBLISHER_FIELD,
                        Modifier.PRIVATE, Modifier.FINAL)
                    .build());
        }

        if (transition.hasHandler()) {

            typeBuilder
                .addField(FieldSpec.builder(handlerType(), HANDLER_FIELD, Modifier.PRIVATE, Modifier.FINAL).build());
        }

        if (historyEnabled) {

            typeBuilder.addField(
                FieldSpec
                    .builder(StateMachineClassNames.REACTIVE_TRANSITION_HISTORY_PORT, HISTORY_PORT_FIELD,
                        Modifier.PRIVATE, Modifier.FINAL)
                    .build());
        }
    }

    /**
     * Adds the collaborator parameters to the use-case constructor.
     *
     * @param constructor the constructor builder.
     */
    public void contributeConstructorParameters(final MethodSpec.Builder constructor) {

        constructor.addParameter(
            ParameterSpec.builder(transitionsType(), transitionsField).addModifiers(Modifier.FINAL).build());
        constructor
            .addParameter(ParameterSpec.builder(ReactorClassNames.REACTIVE_WRITE_TRANSACTION, WRITE_TRANSACTION_FIELD)
                .addModifiers(Modifier.FINAL)
                .build());

        if (eventsEnabled) {

            constructor.addParameter(
                ParameterSpec.builder(StateMachineClassNames.REACTIVE_EVENT_PUBLISHER_PORT, EVENT_PUBLISHER_FIELD)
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
        }

        if (historyEnabled) {

            constructor.addParameter(
                ParameterSpec.builder(StateMachineClassNames.REACTIVE_TRANSITION_HISTORY_PORT, HISTORY_PORT_FIELD)
                    .addModifiers(Modifier.FINAL)
                    .build());
        }
    }

    /**
     * Adds the collaborator assignments to the use-case constructor body.
     *
     * @param constructor the constructor builder.
     */
    public void contributeConstructorAssignments(final MethodSpec.Builder constructor) {

        constructor.addStatement(ASSIGN, transitionsField, transitionsField);
        constructor.addStatement(ASSIGN, WRITE_TRANSACTION_FIELD, WRITE_TRANSACTION_FIELD);

        if (eventsEnabled) {

            constructor.addStatement(ASSIGN, EVENT_PUBLISHER_FIELD, EVENT_PUBLISHER_FIELD);
        }

        if (transition.hasHandler()) {

            constructor.addStatement(ASSIGN, HANDLER_FIELD, HANDLER_FIELD);
        }

        if (historyEnabled) {

            constructor.addStatement(ASSIGN, HISTORY_PORT_FIELD, HISTORY_PORT_FIELD);
        }
    }

    /**
     * Wraps a transition's pipeline in one transaction, and exposes it as the
     * use case's {@code Flow.Publisher}.
     *
     * <p>
     * Instead of {@code @Transactional} on the bean, which cannot reach inside
     * a method returning a {@code Flow.Publisher}: the load, the guard, the save
     * and any event or history record then commit or roll back together.
     * </p>
     *
     * @param  pipeline the transition's Reactor {@code Mono}.
     * @return          the {@code return} expression for the use case's
     *                  {@code invoke}.
     */
    public CodeBlock transactional(final CodeBlock pipeline) {

        return CodeBlock.of("$T.toFlow($N.run($L))", ReactorClassNames.REACTOR_FLOW, WRITE_TRANSACTION_FIELD, pipeline);
    }

    /**
     * Returns the guard fragment evaluated inside the {@code flatMap} on the
     * loaded {@code entity} (and, for a guarded transition, the bridged
     * {@code source}). It refuses an event not legal from the current state —
     * or refused by the transition's guard predicate — by returning a
     * {@code Mono.error(...)}; the caller short-circuits the pipeline when the
     * fragment is non-empty.
     *
     * @param  guardTarget the local variable the guard predicate is read from —
     *                     {@code entity} for a type-level transition, the
     *                     bridged {@code source} for a method-backed one.
     * @return             the guard fragment; the legality check is always
     *                     present, the predicate check only when the transition
     *                     is guarded.
     */
    public CodeBlock guardFragment(final String guardTarget) {

        final TypeName stateType = stateType();
        final String stateGetter = GetterNames.toGetterName(metadata.stateMachine().stateField(), stateType);
        final CodeBlock.Builder fragment = CodeBlock.builder()
            .add("if (!$N.permits(entity.$L(), $S)) {\n", transitionsField, stateGetter, transition.event())
            .add("    return $T.error(new $T($S + entity.$L()));\n", ReactorClassNames.MONO,
                StateMachineClassNames.TRANSITION_REJECTED_EXCEPTION,
                EVENT_PREFIX + transition.event() + "' is not legal from state ", stateGetter)
            .add("}\n");

        if (transition.isGuarded()) {

            fragment.add("if (!$L.$L()) {\n", guardTarget, transition.guard())
                .add("    return $T.error(new $T($S));\n", ReactorClassNames.MONO,
                    StateMachineClassNames.TRANSITION_REJECTED_EXCEPTION,
                    "Guard '" + transition.guard() + "' rejected event '" + transition.event() + "'")
                .add("}\n");
        }
        return fragment.build();
    }

    /**
     * Returns whether this transition has a post-save side effect — a reactive
     * {@code TransitionedEvent} publication and/or a {@code transition_history}
     * audit row.
     *
     * @return {@code true} when the transition publishes an event or records
     *         history.
     */
    public boolean hasPostSaveEffect() {

        return transition.hasHandler() || eventsEnabled || historyEnabled;
    }

    /**
     * Returns the save expression saving {@code mergeTarget} through the
     * reactive save port and, when enabled, publishing the transition event
     * and recording the audit row before emitting the saved model. The
     * expression is a Reactor {@code Mono<M>} that the caller returns from the
     * {@code flatMap}.
     *
     * @param  mergeTarget the transitioned model to save.
     * @return             the save Reactor expression.
     */
    public CodeBlock saveFragment(final CodeBlock mergeTarget) {

        return saveFragment(mergeTarget, null);
    }

    /**
     * The compare-and-set write of a transition on an owned entity, narrowed by the scope the transition was
     * loaded with.
     *
     * @param  mergeTarget the expression building the entity in its target state.
     * @param  scopeName   the name of the local holding the caller's transition scope, {@code null} for an entity
     *                     that is not owned.
     * @return             the {@code Mono} expression performing the write.
     */
    public CodeBlock saveFragment(final CodeBlock mergeTarget, final @Nullable String scopeName) {

        // Compare-and-set, not save or a plain updateById: the row moves only while it still holds the state this
        // call loaded, decided by the store in the statement that writes. A concurrent transition that got there
        // first leaves nothing to write and the call is refused like any other illegal event. It is also not a
        // save: a transition acts on a row it just loaded, and a save would re-insert it.
        final TypeName stateType = stateType();
        final String stateGetter = GetterNames.toGetterName(metadata.stateMachine().stateField(), stateType);
        final CodeBlock scoped;

        if (scopeName == null) {

            scoped = CodeBlock.of("");
        } else {

            scoped = CodeBlock.of("$N, ", scopeName);
        }
        final CodeBlock saved = CodeBlock.builder()
            .add("$T.toFlux($N.updateByIdIf($Lentity.getId(), $T.of($T.of($S, $T.EQ, entity.$L())), $L)).next()\n",
                ReactorClassNames.REACTOR_FLOW, portField, scoped, SpringClassNames.FILTER_REQUEST,
                SpringClassNames.FILTER_CRITERION, metadata.stateMachine().stateField(),
                SpringClassNames.FILTER_OPERATOR, stateGetter, mergeTarget)
            .add(".switchIfEmpty($T.error(new $T($S)))", ReactorClassNames.MONO,
                StateMachineClassNames.TRANSITION_REJECTED_EXCEPTION, concurrentRefusal())
            .build();

        if (!hasPostSaveEffect()) {

            return saved;
        }
        return CodeBlock.builder().add(FRAGMENT_LINE, saved).add(".flatMap(saved -> $L)", postSaveChain()).build();
    }

    private CodeBlock postSaveChain() {

        // Every step is a Mono<Void> composed into the transition's own pipeline, so it runs on the
        // transition's connection and transaction: an error in any of them rolls the whole move back.
        final List<CodeBlock> steps = new ArrayList<>();

        if (transition.hasHandler()) {

            // A reactive owned entity reports the subject its transition scope is bound to; the others know none.
            final String caller;

            if (metadata.owned()) {

                caller = "transitionScope.boundOwner().map(String::valueOf).orElse(null)";
            } else {

                caller = "null";
            }
            steps.add(CodeBlock.of("$T.toFlux($N.handle(new $T<>(entity, saved, $S, $L))).then()",
                ReactorClassNames.REACTOR_FLOW, HANDLER_FIELD, StateMachineClassNames.TRANSITION_CONTEXT,
                transition.event(), caller));
        }

        if (eventsEnabled) {

            steps.add(CodeBlock.of("$T.toFlux($N.publish(new $T(saved))).then()", ReactorClassNames.REACTOR_FLOW,
                EVENT_PUBLISHER_FIELD, transitionedEventType()));
        }

        if (historyEnabled) {

            final CodeBlock record = CodeBlock.of("new $T($S, saved.getId(), $S, $S, $S, $T.now(), null)",
                StateMachineClassNames.TRANSITION_RECORD, metadata.entitySimpleName(), transition.from(),
                transition.to(), transition.event(), StateMachineClassNames.INSTANT);
            steps.add(CodeBlock.of("$T.toFlux($N.record($L)).then()", ReactorClassNames.REACTOR_FLOW,
                HISTORY_PORT_FIELD, record));
        }
        final CodeBlock.Builder chain = CodeBlock.builder().add(FRAGMENT_LINE, steps.get(0));

        for (final CodeBlock step: steps.subList(1, steps.size())) {

            chain.add(".then($L)\n", step);
        }
        return chain.add(".thenReturn(saved)").build();
    }

    private ParameterizedTypeName handlerType() {

        return ParameterizedTypeName.get(StateMachineClassNames.REACTIVE_TRANSITION_HANDLER,
            DomainTypes.domainOf(metadata));
    }

    private String concurrentRefusal() {

        return EVENT_PREFIX
            + transition.event()
            + "' lost to a concurrent change: the entity is no longer in the state "
            + "this call loaded it in";
    }

    private ClassName transitionedEventType() {

        final String eventPackage = metadata.packageName() + '.' + EntityEventRecordGenerator.EVENT_SUBPACKAGE;
        return ClassName.get(eventPackage,
            EntityEventRecordGenerator.transitionedEventSimpleName(metadata.entitySimpleName()));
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
