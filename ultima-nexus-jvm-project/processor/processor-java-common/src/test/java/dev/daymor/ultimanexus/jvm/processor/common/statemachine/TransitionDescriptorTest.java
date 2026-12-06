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

package dev.daymor.ultimanexus.jvm.processor.common.statemachine;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link TransitionDescriptor}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class TransitionDescriptorTest {

    /** The {@code DRAFT} state constant name. */
    private static final String DRAFT = "DRAFT";

    /** The {@code SUBMITTED} state constant name. */
    private static final String SUBMITTED = "SUBMITTED";

    /** The {@code SHIPPED} state constant name. */
    private static final String SHIPPED = "SHIPPED";

    /** The {@code submit} event name. */
    private static final String SUBMIT = "submit";

    /** The {@code ship} event name. */
    private static final String SHIP = "ship";

    @Test
    void shouldReportMethodBackedWhenMethodNamePresent() {

        final TransitionDescriptor transition = new TransitionDescriptor(DRAFT, SUBMIT, SUBMITTED, "", SUBMIT);

        assertThat(transition.hasMethod()).isTrue();
    }

    @Test
    void shouldReportPureStateChangeWhenNoMethod() {

        final TransitionDescriptor transition = new TransitionDescriptor(SUBMITTED, "cancel", "CANCELLED", "", null);

        assertThat(transition.hasMethod()).isFalse();
    }

    @Test
    void shouldReportGuardedWhenGuardPresent() {

        final TransitionDescriptor transition = new TransitionDescriptor(SUBMITTED, SHIP, SHIPPED, "paid", SHIP);

        assertThat(transition.isGuarded()).isTrue();
    }

    @Test
    void shouldReportUnguardedWhenGuardEmpty() {

        final TransitionDescriptor transition = new TransitionDescriptor(DRAFT, SUBMIT, SUBMITTED, "", SUBMIT);

        assertThat(transition.isGuarded()).isFalse();
    }

    @Test
    void shouldReportHandledWhenHandlerNamed() {

        final TransitionDescriptor transition
            = new TransitionDescriptor(DRAFT, SUBMIT, SUBMITTED, "", null, "submitHandler", false);

        assertThat(transition.hasHandler()).isTrue();
        assertThat(transition.internal()).isFalse();
    }

    @Test
    void shouldReportNoHandlerAndPublicByDefault() {

        final TransitionDescriptor transition = new TransitionDescriptor(DRAFT, SUBMIT, SUBMITTED, "", null);

        assertThat(transition.hasHandler()).isFalse();
        assertThat(transition.internal()).isFalse();
    }
}
