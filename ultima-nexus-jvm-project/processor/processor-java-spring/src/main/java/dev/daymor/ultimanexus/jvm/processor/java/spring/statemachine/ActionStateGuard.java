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

import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.MethodSpec;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.statemachine.StateMachineDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.statemachine.TransitionDescriptor;
import dev.daymor.ultimanexus.jvm.processor.java.spring.ReactorClassNames;

/**
 * Keeps a business action from moving a {@code @StateMachine} entity's state
 * outside its transition table.
 *
 * <p>
 * A self-mutating action patches the value its method returned back onto the
 * loaded entity. On an entity driven by a state machine that value may carry a
 * different state — which would bypass the transition table and every guard
 * on it. This weave closes that path in the generated use case, after the
 * method's result is mapped to {@code mapped} and before anything is saved:
 * </p>
 * <ul>
 * <li>a <strong>plain action</strong> may not change the state at all — the
 * merge keeps the stored state, and a result naming another state is refused
 * with the {@code 409 Conflict} {@code TransitionRejectedException}, naming
 * the action and the events that do move the state;</li>
 * <li>a <strong>transition-backed action</strong> moves the state to its
 * declared target — the merge writes that target, and a result naming any
 * state other than the stored one or the target is refused the same way.</li>
 * </ul>
 *
 * <p>
 * The refusal is never a silent drop: discarding the state the method
 * returned while keeping its other changes would lose part of what the caller
 * asked for without telling them. Whether a method changes the state depends
 * on the values it computes at run time, so the check is emitted into the
 * use case rather than decided at compile time. Nothing is emitted for an
 * entity without a state machine.
 * </p>
 *
 * {@snippet :
 *
 * ActionStateGuard guard = new ActionStateGuard(metadata, "retitle", null);
 * guard.weave(invokeBuilder);            // blocking: throw before the save
 * CodeBlock refusal = guard.refusalFragment(); // reactive: Mono.error before the save
 * }
 *
 * @author Malcolm Rozé
 * @see    TransitionGuardWeaver
 * @since  0.9.0
 */
public final class ActionStateGuard {

    /** The local holding the action's result mapped to the domain type. */
    private static final String MAPPED = "mapped";

    /** The local holding the loaded entity. */
    private static final String ENTITY = "entity";

    /** The word joining the refused state to the state before it in a refusal message. */
    private static final String TO = " to ";

    /** The entity's state machine; {@link StateMachineDescriptor#NONE} when absent. */
    private final StateMachineDescriptor stateMachine;

    /** The user's method the action calls. */
    private final String methodName;

    /** The transition the action backs, or {@code null} for a plain action. */
    @Nullable
    private final TransitionDescriptor transition;

    /**
     * Creates the state guard for one action.
     *
     * @param metadata   the entity metadata supplying the state machine.
     * @param methodName the user's method the action calls.
     * @param transition the transition the action backs, or {@code null} for
     *                   a plain action.
     */
    public ActionStateGuard(
        final EntityMetadata metadata, final String methodName, final @Nullable TransitionDescriptor transition) {

        this.stateMachine = metadata.stateMachine();
        this.methodName = methodName;
        this.transition = transition;
    }

    /**
     * Returns whether the merge must not copy {@code fieldName} from the
     * method's result — true for the state field of a present machine, whose
     * value the merge decides itself.
     *
     * @param  fieldName the field being merged.
     * @return           {@code true} for the state field.
     */
    public boolean excludesFromMerge(final String fieldName) {

        return stateMachine.isStateField(fieldName);
    }

    /**
     * Appends the state a transition-backed action writes — its declared
     * target — to the merge builder chain. A plain action appends nothing, so
     * the loaded entity's {@code toBuilder()} keeps the stored state.
     *
     * @param merge the {@code entity.toBuilder()...} chain being built.
     */
    public void contributeMergedState(final CodeBlock.Builder merge) {

        if (stateMachine.isPresent() && transition != null) {

            merge.add(".$L($T.$L)", stateMachine.stateField(), stateMachine.stateType(), transition.to());
        }
    }

    /**
     * Emits the blocking refusal onto a use-case body that has already
     * declared {@code entity} and {@code mapped}: an {@code if} throwing the
     * {@code TransitionRejectedException} when the result names a state the
     * action may not write.
     *
     * @param method the method builder being assembled.
     */
    public void weave(final MethodSpec.Builder method) {

        if (!stateMachine.isPresent()) {

            return;
        }
        method.beginControlFlow("if ($L)", refusedCondition())
            .addStatement("throw new $T($L)", StateMachineClassNames.TRANSITION_REJECTED_EXCEPTION, message())
            .endControlFlow();
    }

    /**
     * Returns the reactive refusal for a {@code flatMap} body that has already
     * declared {@code entity} and {@code mapped}: an {@code if} returning
     * {@code Mono.error(...)} with the {@code TransitionRejectedException}
     * when the result names a state the action may not write.
     *
     * @return the refusal fragment; empty for an entity without a state
     *         machine.
     */
    public CodeBlock refusalFragment() {

        if (!stateMachine.isPresent()) {

            return CodeBlock.builder().build();
        }
        return CodeBlock.builder()
            .add("if ($L) {\n", refusedCondition())
            .add("    return $T.error(new $T($L));\n", ReactorClassNames.MONO,
                StateMachineClassNames.TRANSITION_REJECTED_EXCEPTION, message())
            .add("}\n")
            .build();
    }

    private CodeBlock refusedCondition() {

        final String getter = stateMachine.stateGetterName();
        final CodeBlock unchanged = CodeBlock.of("$T.equals($N.$L(), $N.$L())", StateMachineClassNames.OBJECTS, MAPPED,
            getter, ENTITY, getter);

        if (transition == null) {

            return CodeBlock.of("!$L", unchanged);
        }
        return CodeBlock.of("!$L && !$T.equals($N.$L(), $T.$L)", unchanged, StateMachineClassNames.OBJECTS, MAPPED,
            getter, stateMachine.stateType(), transition.to());
    }

    private CodeBlock message() {

        final String getter = stateMachine.stateGetterName();
        final String field = stateMachine.stateField();

        if (transition == null) {

            return CodeBlock.of("$S + $N.$L() + $S + $N.$L() + $S",
                "Action '" + methodName + "' cannot change " + field + " from ", ENTITY, getter, TO, MAPPED, getter,
                ": the state changes only through a transition event ("
                    + String.join(", ", stateMachine.events())
                    + ")");
        }
        return CodeBlock.of("$S + $N.$L() + $S", "Transition method '" + methodName + "' cannot move " + field + TO,
            MAPPED, getter, ": event '" + transition.event() + "' moves it to " + transition.to());
    }
}
