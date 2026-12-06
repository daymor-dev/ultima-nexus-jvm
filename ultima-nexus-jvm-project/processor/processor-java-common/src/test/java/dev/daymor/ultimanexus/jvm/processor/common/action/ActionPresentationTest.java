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

package dev.daymor.ultimanexus.jvm.processor.common.action;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for the neutral reading of {@code @UiAction}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ActionPresentationTest {

    /** A declared label fixture. */
    private static final String DECLARED = "Archive this post";

    /** The label a renderer derives when none is declared. */
    private static final String DERIVED_LABEL = "Archive Post";

    /** A feature-flag fixture. */
    private static final String FLAG = "archive-enabled";

    @Test
    void shouldRenderWithoutConfirmationWhenNothingWasDeclared() {

        assertThat(ActionPresentation.DERIVED.rendered()).isTrue();
        assertThat(ActionPresentation.DERIVED.confirm()).isFalse();
    }

    @Test
    void shouldFallBackToTheDerivedLabelWhenNoneWasDeclared() {

        assertThat(ActionPresentation.DERIVED.labelOr(DERIVED_LABEL)).isEqualTo(DERIVED_LABEL);
    }

    @Test
    void shouldPreferTheDeclaredLabelWhenOneWasGiven() {

        final ActionPresentation presentation = new ActionPresentation(DECLARED, false, "", true);

        assertThat(presentation.labelOr(DERIVED_LABEL)).isEqualTo(DECLARED);
    }

    @Test
    void shouldReportNoFlagWhenTheControlIsAlwaysShown() {

        assertThat(ActionPresentation.DERIVED.flagOrNull()).isNull();
    }

    @Test
    void shouldReportTheFlagWhenTheControlIsGated() {

        final ActionPresentation presentation = new ActionPresentation("", false, FLAG, true);

        assertThat(presentation.flagOrNull()).isEqualTo(FLAG);
    }

    @Test
    void shouldRejectNullLabelWhenBuildingThePresentation() {

        assertThatThrownBy(() -> new ActionPresentation(null, false, "", true))
            .isInstanceOf(NullPointerException.class);
    }
}
