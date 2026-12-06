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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test.functional;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.action.ActionDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.action.ActionShape;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.ControllerSurfaceFlags;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.SpringTestClassNames;

/**
 * Selects and emits the {@code FTActionStateGuardTest} suite on a generated
 * FT class whose entity is driven by a {@code @StateMachine}.
 *
 * <p>
 * Only a transition may move the state, so every synchronous self-mutation on
 * a persisted target of such an entity is driven by this suite rather than by
 * the fixed-contract {@code FTActionTest}: it asserts each either answers its
 * success status with the stored state, or is refused with
 * {@code 409 Conflict} and leaves the row untouched. The suite reads the row
 * back by id, so it applies only when the entity serves find-by-id; otherwise
 * those actions stay in the contract suite.
 * </p>
 *
 * {@snippet :
 * List<ActionDescriptor> guarded = ActionStateGuardAccessMethods.guardedActions(metadata, flags, sampleable);
 * ActionStateGuardAccessMethods.mixinOf(guarded).ifPresent(mixins::add);
 * ActionStateGuardAccessMethods.addAll(typeBuilder, metadata, guarded);
 * }
 *
 * @author Malcolm Rozé
 * @see    ActionAccessMethods
 * @since  0.9.0
 */
final class ActionStateGuardAccessMethods {

    private ActionStateGuardAccessMethods() {

        // Not instantiable
    }

    /**
     * Returns the actions the state-guard suite drives: the synchronous
     * self-mutations on a persisted target, when the entity is driven by a
     * state machine and serves find-by-id.
     *
     * @param  metadata   the entity metadata
     * @param  flags      the resolved surface flags
     * @param  sampleable the actions whose request body the generator can
     *                    synthesise
     * @return            the guarded actions, in declaration order; empty
     *                    when the suite does not apply
     */
    static List<ActionDescriptor> guardedActions(
        final EntityMetadata metadata, final ControllerSurfaceFlags flags, final List<ActionDescriptor> sampleable) {

        final List<ActionDescriptor> guarded = new ArrayList<>();

        if (!metadata.hasStateMachine() || !flags.reads().hasFindById()) {

            return guarded;
        }

        for (final ActionDescriptor action: sampleable) {

            if (action.shape() == ActionShape.SELF_MUTATION && action.operatesOnTarget() && !action.async()) {

                guarded.add(action);
            }
        }
        return guarded;
    }

    /**
     * Returns the state-guard suite when any action is guarded.
     *
     * @param  guarded the guarded actions
     * @return         the mixin, or empty when no action is guarded
     */
    static Optional<ClassName> mixinOf(final List<ActionDescriptor> guarded) {

        if (guarded.isEmpty()) {

            return Optional.empty();
        }
        return Optional.of(SpringTestClassNames.FT_ACTION_STATE_GUARD_TEST);
    }

    /**
     * Adds the suite's {@code stateGuardedActionInvocations()} and
     * {@code getActionGuardedStatePath()} hooks when any action is guarded;
     * otherwise leaves the builder untouched.
     *
     * @param typeBuilder the FT class builder
     * @param metadata    the entity metadata
     * @param guarded     the guarded actions
     */
    static void addAll(
        final TypeSpec.Builder typeBuilder, final EntityMetadata metadata, final List<ActionDescriptor> guarded) {

        if (guarded.isEmpty()) {

            return;
        }
        typeBuilder.addMethod(ActionAccessMethods.invocationsMethod("stateGuardedActionInvocations", guarded))
            .addMethod(FtOverrideMethods.stringReturn("getActionGuardedStatePath",
                "$." + metadata.stateMachine().stateField()));
    }
}
