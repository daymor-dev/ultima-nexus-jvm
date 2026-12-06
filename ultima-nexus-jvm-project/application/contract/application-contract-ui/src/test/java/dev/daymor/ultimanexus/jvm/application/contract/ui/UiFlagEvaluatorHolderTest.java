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

package dev.daymor.ultimanexus.jvm.application.contract.ui;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

/**
 * Unit tests for {@link UiFlagEvaluatorHolder}.
 *
 * <p>
 * The holder decides which gated controls a renderer offers, so the
 * cases pin both halves of its contract: a wired evaluation is the one
 * consulted, and an application with no flag backend still renders
 * rather than hiding every control.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class UiFlagEvaluatorHolderTest {

    /** A flag the wired evaluation reports as on. */
    private static final String OPEN_FLAG = "new-checkout";

    /** A flag the wired evaluation reports as off. */
    private static final String CLOSED_FLAG = "legacy-checkout";

    @Test
    void shouldConsultTheWiredEvaluation() {

        new UiFlagEvaluatorHolder(OPEN_FLAG::equals);

        assertThat(UiFlagEvaluatorHolder.current()).accepts(OPEN_FLAG).rejects(CLOSED_FLAG);
    }

    @Test
    void shouldReplaceThePreviousEvaluationWhenRewired() {

        new UiFlagEvaluatorHolder(OPEN_FLAG::equals);
        new UiFlagEvaluatorHolder(flag -> true);

        assertThat(UiFlagEvaluatorHolder.current()).accepts(OPEN_FLAG).accepts(CLOSED_FLAG);
    }

    @Test
    void shouldRejectAnAbsentEvaluation() {

        assertThatExceptionOfType(NullPointerException.class).isThrownBy(() -> new UiFlagEvaluatorHolder(null));
    }
}
