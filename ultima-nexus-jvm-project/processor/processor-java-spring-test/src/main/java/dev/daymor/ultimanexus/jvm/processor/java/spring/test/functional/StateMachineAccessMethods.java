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

import java.util.Optional;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.statemachine.StateMachineDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.statemachine.TransitionDescriptor;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.ControllerSurfaceFlags;

/**
 * Emits the {@code FTStateMachineTest} template-method overrides on a
 * generated FT class whose entity declares a {@code @StateMachine}.
 *
 * <p>
 * Every such entity with a create surface asserts that a create answers in the
 * machine's initial state. When the request body is the full representation —
 * the entity itself, or one DTO shared by request and response — the state
 * field is part of what a client may send, so the richer
 * {@code FTStateMachineClientStateTest} also asserts that a create carrying
 * another state still starts in the initial one. A request DTO without the
 * field rejects it instead, which the split-DTO suite already covers.
 * </p>
 *
 * {@snippet :
 * StateMachineAccessMethods.mixinOf(metadata, flags).ifPresent(interfaces::add);
 * StateMachineAccessMethods.addAll(typeBuilder, metadata, flags);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class StateMachineAccessMethods {

    private StateMachineAccessMethods() {

        // Not instantiable
    }

    /**
     * Returns the state-machine suite the FT class mixes in, if any.
     *
     * @param  metadata the entity metadata
     * @param  flags    the resolved surface flags
     * @return          the mixin, or empty when the entity declares no state
     *                  machine or exposes no create
     */
    static Optional<ClassName> mixinOf(final EntityMetadata metadata, final ControllerSurfaceFlags flags) {

        if (!applies(metadata, flags)) {

            return Optional.empty();
        }

        if (requestCarriesState(metadata)) {

            return Optional.of(WriteContractTestClassNames.FT_STATE_MACHINE_CLIENT_TEST);
        }
        return Optional.of(WriteContractTestClassNames.FT_STATE_MACHINE_TEST);
    }

    /**
     * Adds the suite's override hooks when it applies; otherwise leaves the
     * builder untouched.
     *
     * @param typeBuilder the FT class builder
     * @param metadata    the entity metadata
     * @param flags       the resolved surface flags
     */
    static void addAll(
        final TypeSpec.Builder typeBuilder, final EntityMetadata metadata, final ControllerSurfaceFlags flags) {

        if (!applies(metadata, flags)) {

            return;
        }
        final StateMachineDescriptor stateMachine = metadata.stateMachine();
        typeBuilder
            .addMethod(FtOverrideMethods.stringReturn("getStateFieldResponsePath", "$." + stateMachine.stateField()))
            .addMethod(FtOverrideMethods.stringReturn("getInitialState", stateMachine.initialState()));

        if (requestCarriesState(metadata)) {

            typeBuilder.addMethod(
                FtOverrideMethods.stringReturn("getStateCarryingInputJson", stateCarryingBody(metadata, stateMachine)));
        }
    }

    private static boolean applies(final EntityMetadata metadata, final ControllerSurfaceFlags flags) {

        return metadata.hasStateMachine()
            && flags.writes().hasSave()
            && !metadata.stateMachine().initialState().isEmpty();
    }

    private static boolean requestCarriesState(final EntityMetadata metadata) {

        return metadata.naming().dtoTypology().isSame();
    }

    private static String stateCarryingBody(final EntityMetadata metadata, final StateMachineDescriptor stateMachine) {

        final String validBody = FtRequestBodyEmitter.bodyObject(metadata, false);
        final String stateFragment = '"' + stateMachine.stateField() + "\":\"" + laterState(stateMachine) + '"';

        if (FtRequestBodyEmitter.EMPTY_JSON_OBJECT.equals(validBody)) {

            return '{' + stateFragment + '}';
        }
        return validBody.substring(0, validBody.length() - 1) + ',' + stateFragment + '}';
    }

    private static String laterState(final StateMachineDescriptor stateMachine) {

        for (final TransitionDescriptor transition: stateMachine.transitions()) {

            if (!transition.to().equals(stateMachine.initialState())) {

                return transition.to();
            }
        }
        return stateMachine.initialState();
    }
}
