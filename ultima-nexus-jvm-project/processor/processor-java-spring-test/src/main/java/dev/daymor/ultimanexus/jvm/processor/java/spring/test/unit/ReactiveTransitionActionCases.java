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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test.unit;

import java.util.List;
import java.util.Objects;

import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.action.ActionDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.common.statemachine.TransitionDescriptor;
import dev.daymor.ultimanexus.jvm.processor.java.spring.ReactorClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.statemachine.StateMachineClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.SpringTestClassNames;

/**
 * The reactive use-case unit tests of an action backed by a lifecycle transition, which
 * {@link ReactiveActionUseCaseUnitTestEmitter} adds to its output.
 *
 * <p>
 * A transition-backed use case is a self-mutation that also carries the transition table, the write transaction and
 * the post-save effects (event, handler, history). The tests mock those collaborators and pin the contract a legal
 * event honours (the method runs, the row moves through the compare-and-set write and each effect runs) and the
 * three ways the move is refused without writing: the table does not permit the event, the guard rejects the row, and
 * the compare-and-set matches nothing because a concurrent transition won.
 * </p>
 *
 * {@snippet :
 *
 * ReactiveTransitionActionCases.addMockFields(typeBuilder, naming, actions);
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactiveActionUseCaseUnitTestEmitter
 * @since  0.9.0
 */
@SuppressWarnings("PMD.TooManyMethods")
final class ReactiveTransitionActionCases {

    /** Codegen template verifying a collaborator was never touched. */
    private static final String NEVER_USED = "$T.then($N).shouldHaveNoInteractions()";

    /** The stubbed answer of a check that holds. */
    private static final String TRUE = "true";

    /** The stubbed answer of a check that fails. */
    private static final String FALSE = "false";

    /** Field name of the mocked transition table. */
    private static final String TRANSITIONS_FIELD = "transitions";

    /** Field name of the mocked transition event publisher. */
    private static final String EVENT_PUBLISHER_FIELD = "eventPublisher";

    /** Field name of the mocked transition handler. */
    private static final String HANDLER_FIELD = "transitionHandler";

    /** Field name of the mocked transition-history port. */
    private static final String HISTORY_PORT_FIELD = "transitionHistoryPort";

    /** Codegen template stubbing the table to permit (or refuse) the event from any state. */
    private static final String STUB_PERMITS = "$T.given($N.permits($T.any(), $T.eq($S))).willReturn($L)";

    /** Codegen template stubbing the compare-and-set write of a transition. */
    private static final String STUB_CONDITIONAL_WRITE = "$T.given($N.updateByIdIf($L)).willReturn($L)";

    /** Codegen template verifying the compare-and-set write of a transition ran. */
    private static final String VERIFY_CONDITIONAL_WRITE = "$T.then($N).should().updateByIdIf($L)";

    /** Codegen template stubbing a post-save effect to complete empty. */
    private static final String STUB_EFFECT = "$T.given($N.$L($T.any())).willReturn($L)";

    /** Codegen template expecting the publisher to fail with a refused transition. */
    private static final String EXPECT_REFUSED = ".expectError($T.class).verify($N)";

    private ReactiveTransitionActionCases() {

        // Not instantiable
    }

    /**
     * Adds the constructor arguments of a transition-backed use case, in the order the generated constructor declares
     * them: the transition table, the write transaction, then the event publisher, the handler and the history port
     * the entity opts into.
     *
     * @param arguments  the argument list being built.
     * @param naming     the test naming.
     * @param transition the transition the action backs.
     */
    static void addConstructorArguments(
        final List<CodeBlock> arguments, final ActionTestNaming naming, final TransitionDescriptor transition) {

        arguments.add(CodeBlock.of("$N", TRANSITIONS_FIELD));
        arguments.add(CodeBlock.of("new $T(null)", ReactorClassNames.REACTIVE_WRITE_TRANSACTION));

        if (naming.eventsEnabled()) {

            arguments.add(CodeBlock.of("$N", EVENT_PUBLISHER_FIELD));
        }

        if (transition.hasHandler()) {

            arguments.add(CodeBlock.of("$N", HANDLER_FIELD));
        }

        if (naming.historyEnabled()) {

            arguments.add(CodeBlock.of("$N", HISTORY_PORT_FIELD));
        }
    }

    static void addMockFields(
        final TypeSpec.Builder typeBuilder, final ActionTestNaming naming, final List<ActionDescriptor> actions) {

        final List<TransitionDescriptor> transitions
            = actions.stream().map(naming::transitionFor).filter(Objects::nonNull).toList();

        if (transitions.isEmpty()) {

            return;
        }
        typeBuilder
            .addField(ReactiveActionUseCaseUnitTestEmitter.mockField(naming.transitionsType(), TRANSITIONS_FIELD));

        if (naming.eventsEnabled()) {

            typeBuilder.addField(ReactiveActionUseCaseUnitTestEmitter
                .mockField(StateMachineClassNames.REACTIVE_EVENT_PUBLISHER_PORT, EVENT_PUBLISHER_FIELD));
        }

        if (transitions.stream().anyMatch(TransitionDescriptor::hasHandler)) {

            typeBuilder.addField(ReactiveActionUseCaseUnitTestEmitter.mockField(
                ParameterizedTypeName.get(StateMachineClassNames.REACTIVE_TRANSITION_HANDLER, naming.domainType()),
                HANDLER_FIELD));
        }

        if (naming.historyEnabled()) {

            typeBuilder.addField(ReactiveActionUseCaseUnitTestEmitter
                .mockField(StateMachineClassNames.REACTIVE_TRANSITION_HISTORY_PORT, HISTORY_PORT_FIELD));
        }
    }

    static void selfMutationOrTransition(
        final MethodSpec.Builder method, final ActionTestNaming naming, final ActionDescriptor action) {

        final TransitionDescriptor transition = naming.transitionFor(action);

        if (transition == null) {

            ReactiveActionUseCaseUnitTestEmitter.selfMutation(method, naming, action);
            return;
        }
        arrangeTransition(method, naming, action, transition);
        stubConditionalWrite(method, naming, action, ReactiveActionUseCaseUnitTestEmitter.emitsEntity());
        stubPostSaveEffects(method, naming, transition);
        method.addStatement(
            ReactiveActionUseCaseUnitTestEmitter.VERIFY_START
                + ReactiveActionUseCaseUnitTestEmitter.EXPECT_NEXT
                + ReactiveActionUseCaseUnitTestEmitter.VERIFY_COMPLETE,
            SpringTestClassNames.STEP_VERIFIER, ReactorClassNames.REACTOR_FLOW,
            ReactiveActionUseCaseUnitTestEmitter.USE_CASE_VAR, ReactiveActionUseCaseUnitTestEmitter.COMMAND_VAR,
            ReactiveActionUseCaseUnitTestEmitter.ENTITY_FIELD, ReactiveActionUseCaseUnitTestEmitter.TIMEOUT_FIELD);
        ReactiveActionUseCaseUnitTestEmitter.verifySourceCalled(method, action);
        verifyConditionalWrite(method, naming, action);
        verifyPostSaveEffects(method, naming);
    }

    static MethodSpec illegalEventTest(
        final EntityMetadata metadata, final ActionTestNaming naming, final ActionDescriptor action,
        final TransitionDescriptor transition) {

        final MethodSpec.Builder method = ReactiveActionUseCaseUnitTestEmitter.testMethod(
            ReactiveActionUseCaseUnitTestEmitter.SHOULD
                + NamingConventions.capitalize(action.methodName())
                + "BeRefusedWhenItsEventIsNotLegal",
            action.methodName() + " use-case is refused and writes nothing when its event is not legal");
        ReactiveActionUseCaseUnitTestEmitter.declareCommand(method, metadata, naming, action);
        ReactiveActionUseCaseUnitTestEmitter.newUseCase(method, naming, action);
        ReactiveActionUseCaseUnitTestEmitter.stubScope(method, naming, action);
        ReactiveActionUseCaseUnitTestEmitter.stubLoad(method, naming, action);
        method.addStatement(ReactiveActionUseCaseUnitTestEmitter.STUB_TO_SOURCE, SpringTestClassNames.BDD_MOCKITO,
            ReactiveActionUseCaseUnitTestEmitter.MAPPER_FIELD, ReactiveActionUseCaseUnitTestEmitter.ENTITY_FIELD,
            ReactiveActionUseCaseUnitTestEmitter.SOURCE_FIELD);
        method.addStatement(STUB_PERMITS, SpringTestClassNames.BDD_MOCKITO, TRANSITIONS_FIELD,
            SpringTestClassNames.BDD_MOCKITO, SpringTestClassNames.BDD_MOCKITO, transition.event(), FALSE);
        method.addStatement(ReactiveActionUseCaseUnitTestEmitter.VERIFY_START + EXPECT_REFUSED,
            SpringTestClassNames.STEP_VERIFIER, ReactorClassNames.REACTOR_FLOW,
            ReactiveActionUseCaseUnitTestEmitter.USE_CASE_VAR, ReactiveActionUseCaseUnitTestEmitter.COMMAND_VAR,
            StateMachineClassNames.TRANSITION_REJECTED_EXCEPTION, ReactiveActionUseCaseUnitTestEmitter.TIMEOUT_FIELD);
        verifyRefusedWithoutWriting(method, naming, action);
        return method.build();
    }

    static MethodSpec guardRejectedTest(
        final EntityMetadata metadata, final ActionTestNaming naming, final ActionDescriptor action,
        final TransitionDescriptor transition) {

        final MethodSpec.Builder method = ReactiveActionUseCaseUnitTestEmitter.testMethod(
            ReactiveActionUseCaseUnitTestEmitter.SHOULD
                + NamingConventions.capitalize(action.methodName())
                + "BeRefusedWhenItsGuardRejectsTheRow",
            action.methodName() + " use-case is refused and writes nothing when its guard rejects the row");
        ReactiveActionUseCaseUnitTestEmitter.declareCommand(method, metadata, naming, action);
        ReactiveActionUseCaseUnitTestEmitter.newUseCase(method, naming, action);
        ReactiveActionUseCaseUnitTestEmitter.stubScope(method, naming, action);
        ReactiveActionUseCaseUnitTestEmitter.stubLoad(method, naming, action);
        method.addStatement(ReactiveActionUseCaseUnitTestEmitter.STUB_TO_SOURCE, SpringTestClassNames.BDD_MOCKITO,
            ReactiveActionUseCaseUnitTestEmitter.MAPPER_FIELD, ReactiveActionUseCaseUnitTestEmitter.ENTITY_FIELD,
            ReactiveActionUseCaseUnitTestEmitter.SOURCE_FIELD);
        method.addStatement(STUB_PERMITS, SpringTestClassNames.BDD_MOCKITO, TRANSITIONS_FIELD,
            SpringTestClassNames.BDD_MOCKITO, SpringTestClassNames.BDD_MOCKITO, transition.event(), TRUE);
        method.addStatement("$T.given($N.$L()).willReturn(false)", SpringTestClassNames.BDD_MOCKITO,
            ReactiveActionUseCaseUnitTestEmitter.SOURCE_FIELD, transition.guard());
        method.addStatement(ReactiveActionUseCaseUnitTestEmitter.VERIFY_START + EXPECT_REFUSED,
            SpringTestClassNames.STEP_VERIFIER, ReactorClassNames.REACTOR_FLOW,
            ReactiveActionUseCaseUnitTestEmitter.USE_CASE_VAR, ReactiveActionUseCaseUnitTestEmitter.COMMAND_VAR,
            StateMachineClassNames.TRANSITION_REJECTED_EXCEPTION, ReactiveActionUseCaseUnitTestEmitter.TIMEOUT_FIELD);
        verifyRefusedWithoutWriting(method, naming, action);
        return method.build();
    }

    static MethodSpec concurrentLossTest(
        final EntityMetadata metadata, final ActionTestNaming naming, final ActionDescriptor action,
        final TransitionDescriptor transition) {

        final MethodSpec.Builder method = ReactiveActionUseCaseUnitTestEmitter.testMethod(
            ReactiveActionUseCaseUnitTestEmitter.SHOULD
                + NamingConventions.capitalize(action.methodName())
                + "BeRefusedWhenAConcurrentTransitionWon",
            action.methodName() + " use-case is refused and runs no effect when the compare-and-set matches no row");
        ReactiveActionUseCaseUnitTestEmitter.declareCommand(method, metadata, naming, action);
        arrangeTransition(method, naming, action, transition);
        stubConditionalWrite(method, naming, action, CodeBlock.of(ReactiveActionUseCaseUnitTestEmitter.EMITS_NOTHING,
            ReactorClassNames.REACTOR_FLOW, ReactorClassNames.MONO));
        method.addStatement(ReactiveActionUseCaseUnitTestEmitter.VERIFY_START + EXPECT_REFUSED,
            SpringTestClassNames.STEP_VERIFIER, ReactorClassNames.REACTOR_FLOW,
            ReactiveActionUseCaseUnitTestEmitter.USE_CASE_VAR, ReactiveActionUseCaseUnitTestEmitter.COMMAND_VAR,
            StateMachineClassNames.TRANSITION_REJECTED_EXCEPTION, ReactiveActionUseCaseUnitTestEmitter.TIMEOUT_FIELD);
        verifyConditionalWrite(method, naming, action);
        verifyNoPostSaveEffects(method, naming);
        return method.build();
    }

    static MethodSpec outsideScopeTest(
        final EntityMetadata metadata, final ActionTestNaming naming, final ActionDescriptor action) {

        final MethodSpec.Builder method = ReactiveActionUseCaseUnitTestEmitter.testMethod(
            ReactiveActionUseCaseUnitTestEmitter.SHOULD
                + NamingConventions.capitalize(action.methodName())
                + "FailAsNotFoundForARowOutsideTheCallersScope",
            action.methodName()
                + " use-case fails as not found, writes nothing and runs no effect for a row outside the caller's"
                + " scope");
        ReactiveActionUseCaseUnitTestEmitter.declareCommand(method, metadata, naming, action);
        ReactiveActionUseCaseUnitTestEmitter.newUseCase(method, naming, action);
        ReactiveActionUseCaseUnitTestEmitter.stubScope(method, naming, action);
        method.addStatement(ReactiveActionUseCaseUnitTestEmitter.STUB_FIND_BY_ID, SpringTestClassNames.BDD_MOCKITO,
            ReactiveActionUseCaseUnitTestEmitter.PORT_FIELD,
            ReactiveActionUseCaseUnitTestEmitter.findByIdArguments(naming, action), emitsNothing());
        method.addStatement(ReactiveActionUseCaseUnitTestEmitter.VERIFY_START + EXPECT_REFUSED,
            SpringTestClassNames.STEP_VERIFIER, ReactorClassNames.REACTOR_FLOW,
            ReactiveActionUseCaseUnitTestEmitter.USE_CASE_VAR, ReactiveActionUseCaseUnitTestEmitter.COMMAND_VAR,
            StateMachineClassNames.NOT_FOUND_EXCEPTION, ReactiveActionUseCaseUnitTestEmitter.TIMEOUT_FIELD);
        verifyRefusedWithoutWriting(method, naming, action);
        return method.build();
    }

    // The arrangement every transition test that gets as far as the write shares: the use case, the loaded row, the
    // bridged source, a table that permits the event, a guard that holds, and the merge of the method's result.
    static void arrangeTransition(
        final MethodSpec.Builder method, final ActionTestNaming naming, final ActionDescriptor action,
        final TransitionDescriptor transition) {

        ReactiveActionUseCaseUnitTestEmitter.newUseCase(method, naming, action);
        ReactiveActionUseCaseUnitTestEmitter.stubScope(method, naming, action);
        ReactiveActionUseCaseUnitTestEmitter.stubLoad(method, naming, action);
        method.addStatement(ReactiveActionUseCaseUnitTestEmitter.STUB_TO_SOURCE, SpringTestClassNames.BDD_MOCKITO,
            ReactiveActionUseCaseUnitTestEmitter.MAPPER_FIELD, ReactiveActionUseCaseUnitTestEmitter.ENTITY_FIELD,
            ReactiveActionUseCaseUnitTestEmitter.SOURCE_FIELD);
        method.addStatement(STUB_PERMITS, SpringTestClassNames.BDD_MOCKITO, TRANSITIONS_FIELD,
            SpringTestClassNames.BDD_MOCKITO, SpringTestClassNames.BDD_MOCKITO, transition.event(), TRUE);

        if (transition.isGuarded()) {

            method.addStatement("$T.given($N.$L()).willReturn(true)", SpringTestClassNames.BDD_MOCKITO,
                ReactiveActionUseCaseUnitTestEmitter.SOURCE_FIELD, transition.guard());
        }
        method.addStatement(ReactiveActionUseCaseUnitTestEmitter.STUB_TO_MODEL, SpringTestClassNames.BDD_MOCKITO,
            ReactiveActionUseCaseUnitTestEmitter.MAPPER_FIELD, SpringTestClassNames.BDD_MOCKITO,
            ReactiveActionUseCaseUnitTestEmitter.ENTITY_FIELD);
        method.addStatement("$T.given($N.getId()).willReturn($L)", SpringTestClassNames.BDD_MOCKITO,
            ReactiveActionUseCaseUnitTestEmitter.ENTITY_FIELD, ReactiveActionUseCaseUnitTestEmitter.ID_VAR);
        ReactiveActionUseCaseUnitTestEmitter.stubBuilderMerge(method, naming.domainClassName());
    }

    static void stubConditionalWrite(
        final MethodSpec.Builder method, final ActionTestNaming naming, final ActionDescriptor action,
        final CodeBlock answer) {

        method.addStatement(STUB_CONDITIONAL_WRITE, SpringTestClassNames.BDD_MOCKITO,
            ReactiveActionUseCaseUnitTestEmitter.PORT_FIELD, conditionalWriteArguments(naming, action), answer);
    }

    private static void verifyConditionalWrite(
        final MethodSpec.Builder method, final ActionTestNaming naming, final ActionDescriptor action) {

        method.addStatement(VERIFY_CONDITIONAL_WRITE, SpringTestClassNames.BDD_MOCKITO,
            ReactiveActionUseCaseUnitTestEmitter.PORT_FIELD, conditionalWriteArguments(naming, action));
    }

    // The scope-taking write of an owned entity names the scope the transition narrowed to and the row it moves; the
    // store's own default would write in no scope and reach nothing.
    private static CodeBlock conditionalWriteArguments(final ActionTestNaming naming, final ActionDescriptor action) {

        if (ReactiveActionUseCaseUnitTestEmitter.ownedInstance(naming, action)) {

            return CodeBlock.of("$T.eq($L), $T.eq($L), $T.any(), $T.eq($N)", SpringTestClassNames.BDD_MOCKITO,
                ReactiveActionUseCaseUnitTestEmitter.TRANSITION_SCOPE_VAR, SpringTestClassNames.BDD_MOCKITO,
                ReactiveActionUseCaseUnitTestEmitter.ID_VAR, SpringTestClassNames.BDD_MOCKITO,
                SpringTestClassNames.BDD_MOCKITO, ReactiveActionUseCaseUnitTestEmitter.ENTITY_FIELD);
        }
        return CodeBlock.of("$T.any(), $T.any(), $T.eq($N)", SpringTestClassNames.BDD_MOCKITO,
            SpringTestClassNames.BDD_MOCKITO, SpringTestClassNames.BDD_MOCKITO,
            ReactiveActionUseCaseUnitTestEmitter.ENTITY_FIELD);
    }

    static CodeBlock emitsNothing() {

        return CodeBlock.of(ReactiveActionUseCaseUnitTestEmitter.EMITS_NOTHING, ReactorClassNames.REACTOR_FLOW,
            ReactorClassNames.MONO);
    }

    static void stubPostSaveEffects(
        final MethodSpec.Builder method, final ActionTestNaming naming, final TransitionDescriptor transition) {

        if (transition.hasHandler()) {

            method.addStatement(STUB_EFFECT, SpringTestClassNames.BDD_MOCKITO, HANDLER_FIELD, "handle",
                SpringTestClassNames.BDD_MOCKITO, emitsNothing());
        }

        if (naming.eventsEnabled()) {

            method.addStatement(STUB_EFFECT, SpringTestClassNames.BDD_MOCKITO, EVENT_PUBLISHER_FIELD, "publish",
                SpringTestClassNames.BDD_MOCKITO, emitsNothing());
        }

        if (naming.historyEnabled()) {

            method.addStatement(STUB_EFFECT, SpringTestClassNames.BDD_MOCKITO, HISTORY_PORT_FIELD, "record",
                SpringTestClassNames.BDD_MOCKITO, emitsNothing());
        }
    }

    static void verifyPostSaveEffects(final MethodSpec.Builder method, final ActionTestNaming naming) {

        if (naming.eventsEnabled()) {

            method.addStatement("$T.then($N).should().publish($T.any())", SpringTestClassNames.BDD_MOCKITO,
                EVENT_PUBLISHER_FIELD, SpringTestClassNames.BDD_MOCKITO);
        }

        if (naming.historyEnabled()) {

            method.addStatement("$T.then($N).should().record($T.any())", SpringTestClassNames.BDD_MOCKITO,
                HISTORY_PORT_FIELD, SpringTestClassNames.BDD_MOCKITO);
        }
    }

    static void verifyNoPostSaveEffects(final MethodSpec.Builder method, final ActionTestNaming naming) {

        if (naming.eventsEnabled()) {

            method.addStatement(NEVER_USED, SpringTestClassNames.BDD_MOCKITO, EVENT_PUBLISHER_FIELD);
        }

        if (naming.historyEnabled()) {

            method.addStatement(NEVER_USED, SpringTestClassNames.BDD_MOCKITO, HISTORY_PORT_FIELD);
        }
    }

    static void verifyRefusedWithoutWriting(
        final MethodSpec.Builder method, final ActionTestNaming naming, final ActionDescriptor action) {

        method.addStatement(ReactiveActionUseCaseUnitTestEmitter.VERIFY_LOADED, SpringTestClassNames.BDD_MOCKITO,
            ReactiveActionUseCaseUnitTestEmitter.PORT_FIELD,
            ReactiveActionUseCaseUnitTestEmitter.findByIdArguments(naming, action));
        method.addStatement(ReactiveActionUseCaseUnitTestEmitter.NO_MORE_INTERACTIONS, SpringTestClassNames.BDD_MOCKITO,
            ReactiveActionUseCaseUnitTestEmitter.PORT_FIELD);
        verifyNoPostSaveEffects(method, naming);
    }
}
