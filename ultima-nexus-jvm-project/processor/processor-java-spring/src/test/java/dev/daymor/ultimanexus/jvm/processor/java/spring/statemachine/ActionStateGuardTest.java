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
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ActionStateGuard}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ActionStateGuardTest {

    /** The plain action's method name. */
    private static final String RETITLE = "retitle";

    /** The generated method the guard is woven into. */
    private static final String INVOKE = "invoke";

    /** The non-state field. */
    private static final String REFERENCE = "reference";

    @Test
    void shouldExcludeOnlyStateFieldWhenEntityDeclaresStateMachine() {

        final ActionStateGuard guard
            = new ActionStateGuard(StateMachineActionFixtures.stateMachineOrder(), RETITLE, null);

        assertThat(guard.excludesFromMerge(StateMachineActionFixtures.STATUS)).isTrue();
        assertThat(guard.excludesFromMerge(REFERENCE)).isFalse();
    }

    @Test
    void shouldExcludeNothingWhenEntityDeclaresNoStateMachine() {

        final ActionStateGuard guard = new ActionStateGuard(StateMachineActionFixtures.plainOrder(), RETITLE, null);

        assertThat(guard.excludesFromMerge(StateMachineActionFixtures.STATUS)).isFalse();
    }

    @Test
    void shouldAddNoMergedStateWhenActionBacksNoTransition() {

        final CodeBlock.Builder merge = CodeBlock.builder().add(StateMachineActionFixtures.MERGE_START);

        new ActionStateGuard(StateMachineActionFixtures.stateMachineOrder(), RETITLE, null)
            .contributeMergedState(merge);

        assertThat(merge.build()).hasToString(StateMachineActionFixtures.MERGE_START);
    }

    @Test
    void shouldEmitThrowingBranchWhenWovenIntoBlockingBody() {

        final MethodSpec.Builder method = MethodSpec.methodBuilder(INVOKE);

        new ActionStateGuard(StateMachineActionFixtures.stateMachineOrder(), RETITLE, null).weave(method);

        assertThat(method.build().code.toString()).startsWith("if (!java.util.Objects.equals(")
            .contains(
                "throw new dev.daymor.ultimanexus.jvm.application.exception." + StateMachineActionFixtures.REFUSAL);
    }

    @Test
    void shouldEmitNothingWhenEntityDeclaresNoStateMachine() {

        final ActionStateGuard guard = new ActionStateGuard(StateMachineActionFixtures.plainOrder(), RETITLE, null);
        final MethodSpec.Builder method = MethodSpec.methodBuilder(INVOKE);

        guard.weave(method);

        assertThat(method.build().code.isEmpty()).isTrue();
        assertThat(guard.refusalFragment().isEmpty()).isTrue();
    }
}
