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

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.action.ActionDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.action.ActionShape;
import dev.daymor.ultimanexus.jvm.processor.common.statemachine.TransitionDescriptor;
import dev.daymor.ultimanexus.jvm.processor.java.spring.statemachine.StateMachineActionFixtures;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the state guard {@link ActionUseCaseGenerator} weaves into
 * the use case of an action on a {@code @StateMachine} entity.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ActionUseCaseGeneratorStateGuardTest {

    /** The plain self-mutation's method name. */
    private static final String RETITLE = "retitle";

    /** The generated self-mutation / transition body. */
    private static final String INVOKE = "invoke";

    /** The generated bulk per-row body. */
    private static final String APPLY_TO = "applyTo";

    /** The rendered save the refusal must precede. */
    private static final String SAVE = "getOutputPortSave().save(";

    /** The rendered plain-action refusal condition. */
    private static final String UNCHANGED_CONDITION = "if (!Objects.equals(mapped.getStatus(), entity.getStatus()))";

    @Test
    void shouldRefuseStateChangeBeforeSaveWhenPlainActionMutatesStateMachineEntity() {

        final String body = generatedBody(StateMachineActionFixtures.stateMachineOrder(),
            StateMachineActionFixtures.action(RETITLE, ActionShape.SELF_MUTATION), null, INVOKE);

        assertThat(body).contains(UNCHANGED_CONDITION)
            .contains(StateMachineActionFixtures.THROW_REFUSAL + "(\"Action 'retitle' cannot change status")
            .contains("the state changes only through a transition event (submit)");
        assertThat(body.indexOf(StateMachineActionFixtures.REFUSAL)).isPositive().isLessThan(body.indexOf(SAVE));
    }

    @Test
    void shouldKeepStoredStateInMergeWhenPlainActionMutatesStateMachineEntity() {

        final String body = generatedBody(StateMachineActionFixtures.stateMachineOrder(),
            StateMachineActionFixtures.action(RETITLE, ActionShape.SELF_MUTATION), null, INVOKE);

        assertThat(body).contains(StateMachineActionFixtures.merge(StateMachineActionFixtures.REFERENCE_FROM_RESULT))
            .doesNotContain(StateMachineActionFixtures.STATE_FROM_RESULT)
            .doesNotContain(StateMachineActionFixtures.STATE_FROM_TARGET);
    }

    @Test
    void shouldWriteDeclaredTargetWhenActionBacksTransition() {

        final String body = generatedBody(StateMachineActionFixtures.stateMachineOrder(),
            StateMachineActionFixtures.action(StateMachineActionFixtures.SUBMIT, ActionShape.SELF_MUTATION),
            StateMachineActionFixtures.submitTransition(), INVOKE);

        assertThat(body)
            .contains(StateMachineActionFixtures.merge(StateMachineActionFixtures.REFERENCE_FROM_RESULT,
                StateMachineActionFixtures.STATE_FROM_TARGET))
            .contains("if (!Objects.equals(mapped.getStatus(), entity.getStatus()) "
                + "&& !Objects.equals(mapped.getStatus(), OrderStatus.SUBMITTED))")
            .contains("\"Transition method 'submit' cannot move status to \"")
            .doesNotContain(StateMachineActionFixtures.STATE_FROM_RESULT);
    }

    @Test
    void shouldRefuseStateChangeInApplyToWhenBulkActionMutatesStateMachineEntity() {

        final String body = generatedBody(StateMachineActionFixtures.stateMachineOrder(),
            StateMachineActionFixtures.action("archive", ActionShape.BULK_MUTATION), null, APPLY_TO);

        assertThat(body).contains(UNCHANGED_CONDITION)
            .contains(StateMachineActionFixtures.THROW_REFUSAL)
            .contains("return " + StateMachineActionFixtures.merge(StateMachineActionFixtures.REFERENCE_FROM_RESULT));
        assertThat(body.indexOf(StateMachineActionFixtures.REFUSAL)).isLessThan(body.indexOf("return entity"));
    }

    @Test
    void shouldCopyEveryFieldWithoutGuardWhenEntityDeclaresNoStateMachine() {

        final String body = generatedBody(StateMachineActionFixtures.plainOrder(),
            StateMachineActionFixtures.action(RETITLE, ActionShape.SELF_MUTATION), null, INVOKE);

        assertThat(body).doesNotContain(StateMachineActionFixtures.REFUSAL)
            .contains(StateMachineActionFixtures.merge(StateMachineActionFixtures.REFERENCE_FROM_RESULT,
                StateMachineActionFixtures.STATE_FROM_RESULT));
    }

    private static String generatedBody(
        final EntityMetadata metadata, final ActionDescriptor action, final @Nullable TransitionDescriptor transition,
        final String methodName) {

        final ActionUseCaseGenerator generator = new ActionUseCaseGenerator(metadata, action,
            new ActionNaming(metadata), StateMachineActionFixtures.PROCESSOR_NAME, transition);
        return StateMachineActionFixtures.methodSource(generator.generate(), methodName);
    }
}
