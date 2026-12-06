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

package dev.daymor.ultimanexus.jvm.processor.java.spring.stack;

import com.squareup.javapoet.MethodSpec;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.statemachine.StateMachineDescriptor;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;

/**
 * Emits the patch-applier case refusing a change to a {@code @StateMachine}
 * entity's state field.
 *
 * <p>
 * The state of such an entity moves only through its declared transitions,
 * which check that the event is legal from the current state and run its guard.
 * A patch naming the state field would step around both, so every patch
 * flavour — a merge-patch map entry, a JSON Patch {@code add}, {@code replace},
 * {@code remove}, {@code move} or {@code copy} targeting it — answers with an
 * invalid-patch error naming the events that do change it. A patch is an
 * explicit instruction to change a field, so it is refused rather than
 * silently ignored: the caller learns the change was never made.
 * </p>
 *
 * {@snippet :
 *
 * if (StateFieldPatchRefusal.appendIfStateField(method, metadata, property)) {
 *
 *     return;
 * }
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class StateFieldPatchRefusal {

    private StateFieldPatchRefusal() {

        // Not instantiable
    }

    /**
     * Appends the refusing {@code case} when {@code property} is the entity's
     * state field.
     *
     * @param  method   the {@code switch} being emitted.
     * @param  metadata the entity metadata.
     * @param  property the property the next case is for.
     * @return          {@code true} when the refusing case was appended.
     */
    static boolean appendIfStateField(
        final MethodSpec.Builder method, final EntityMetadata metadata, final PropertyDescriptor property) {

        final StateMachineDescriptor stateMachine = metadata.stateMachine();

        if (!stateMachine.isStateField(property.fieldName())) {

            return false;
        }
        method.addCode("case $S -> throw new $T($S);\n", property.fieldName(),
            SpringClassNames.INVALID_PATCH_OPERATION_EXCEPTION, message(stateMachine));
        return true;
    }

    private static String message(final StateMachineDescriptor stateMachine) {

        return "'"
            + stateMachine.stateField()
            + "' changes only through its transitions ("
            + String.join(", ", stateMachine.events())
            + ") and cannot be patched.";
    }
}
