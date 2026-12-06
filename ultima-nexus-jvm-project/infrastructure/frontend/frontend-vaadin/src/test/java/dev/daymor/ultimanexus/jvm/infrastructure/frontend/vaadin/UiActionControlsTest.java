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

package dev.daymor.ultimanexus.jvm.infrastructure.frontend.vaadin;

import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.html.Anchor;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.ui.UiAction;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiActionKind;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link UiActionControls}, verifying that every neutral
 * action kind maps to a Vaadin control and that an operation with no
 * registered handler is skipped rather than rendered dead.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class UiActionControlsTest {

    /** The entity route base used across the fixtures. */
    private static final String BASE = "/products";

    /** The operation id the handler fixtures are registered under. */
    private static final String OPERATION = "deleteById";

    /** The export route used across the download fixtures. */
    private static final String EXPORT_ROUTE = "export.csv";

    /** An absolute route used by the pass-through fixture. */
    private static final String ABSOLUTE_ROUTE = "/downloads/all.csv";

    /** The create route used across the navigation fixtures. */
    private static final String FORM_ROUTE = "form";

    private static UiAction action(final UiActionKind kind, final String route, final boolean confirm) {

        return new UiAction("Go", kind, route, OPERATION, confirm);
    }

    @Test
    void shouldRenderEveryKindWhenItsHandlerIsPresent() {

        final Map<String, Runnable> handlers = Map.of(OPERATION, () -> {

            // the handler is never invoked by this assertion
        });

        for (final UiActionKind kind: UiActionKind.values()) {

            assertThat(UiActionControls.render(action(kind, null, false), handlers, BASE))
                .as("kind %s must render a control", kind)
                .isNotNull();
        }
    }

    @Test
    void shouldRenderNavigationKindsAsButtons() {

        final Component control
            = UiActionControls.render(action(UiActionKind.CREATE, FORM_ROUTE, false), Map.of(), BASE);

        assertThat(control).isInstanceOf(Button.class);
        assertThat(((Button) control).getText()).isEqualTo("Go");
    }

    @Test
    void shouldRenderExportAsDownloadAnchor() {

        final Component control
            = UiActionControls.render(action(UiActionKind.EXPORT, EXPORT_ROUTE, false), Map.of(), BASE);

        assertThat(control).isInstanceOf(Anchor.class);
        assertThat(((Anchor) control).getHref()).isEqualTo(BASE + '/' + EXPORT_ROUTE);
        assertThat(control.getElement().hasAttribute("download")).isTrue();
    }

    @Test
    void shouldSkipAnOperationWithNoRegisteredHandler() {

        assertThat(UiActionControls.render(action(UiActionKind.DELETE, null, false), Map.of(), BASE)).isNull();
    }

    @Test
    void shouldInvokeTheHandlerWhenAnUnconfirmedOperationIsClicked() {

        final AtomicBoolean invoked = new AtomicBoolean();
        final Component control = UiActionControls.render(action(UiActionKind.DELETE, null, false),
            Map.of(OPERATION, () -> invoked.set(true)), BASE);

        ((Button) control).click();

        assertThat(invoked).isTrue();
    }

    @Test
    void shouldRenderConfirmingOperationWithoutInvokingItsHandler() {

        final AtomicBoolean invoked = new AtomicBoolean();

        final Component control = UiActionControls.render(action(UiActionKind.DELETE, null, true),
            Map.of(OPERATION, () -> invoked.set(true)), BASE);

        assertThat(control).isInstanceOf(Button.class);
        assertThat(invoked).as("rendering must never perform the operation").isFalse();
    }

    @Test
    void shouldKeepAnAbsoluteRouteUnchanged() {

        final Component control
            = UiActionControls.render(action(UiActionKind.EXPORT, ABSOLUTE_ROUTE, false), Map.of(), BASE);

        assertThat(((Anchor) control).getHref()).isEqualTo(ABSOLUTE_ROUTE);
    }

    @Test
    void shouldRenderOnlyTheActionsWhoseHandlersArePresent() {

        final List<Component> controls = UiActionControls.renderAll(
            List.of(action(UiActionKind.CREATE, FORM_ROUTE, false), action(UiActionKind.DELETE, null, false)), Map.of(),
            BASE);

        assertThat(controls).as("the create navigates, the delete has no handler").hasSize(1);
    }

    @Test
    void shouldTagEveryControlWithTheSharedActionClass() {

        final Component control
            = UiActionControls.render(action(UiActionKind.EXPORT, EXPORT_ROUTE, false), Map.of(), BASE);

        assertThat(control.getElement().getClassList()).contains(UiActionControls.ACTION_CLASS);
    }
}
