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

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.html.Anchor;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.ui.UiAction;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiActionKind;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiActionVisibility;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiFlagEvaluatorHolder;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiText;

/**
 * Renders a neutral {@link UiAction} as a Vaadin control.
 *
 * <p>
 * This is the single place the framework decides what an action
 * <em>kind</em> looks like on Vaadin, so a feature that adds a new kind
 * contributes only its handler and inherits the confirmation, navigation,
 * and download behaviour every other kind already has. Without it each
 * feature would grow its own button and the kinds would drift apart.
 * </p>
 *
 * <p>
 * A kind resolves to one of three shapes: a navigation control that follows
 * {@link UiAction#targetRoute()} without touching data
 * ({@link UiActionKind#CREATE}, {@link UiActionKind#EDIT},
 * {@link UiActionKind#NAVIGATE}, {@link UiActionKind#CANCEL}); a download
 * anchor that reaches the backend and yields a file
 * ({@link UiActionKind#EXPORT}); or a button bound to the handler registered
 * for its {@link UiAction#operationId()} ({@link UiActionKind#SUBMIT},
 * {@link UiActionKind#DELETE}). An action declaring
 * {@link UiAction#confirm()} is wrapped in a confirmation dialog first.
 * </p>
 *
 * {@snippet :
 *
 * Component control = UiActionControls.render(action, Map.of("deleteById", id -> service.delete(id)), "/products");
 * }
 *
 * @author Malcolm Rozé
 * @see    UiActionKind
 * @since  0.9.0
 */
public final class UiActionControls {

    /** The CSS class every rendered control carries. */
    public static final String ACTION_CLASS = "un-ui-action";

    /** The confirmation dialog's confirm-button text. */
    private static final String CONFIRM_TEXT = "Confirm";

    /** The confirmation dialog's cancel-button text. */
    private static final String CANCEL_TEXT = "Cancel";

    private UiActionControls() {

        // Not instantiable
    }

    /**
     * Renders every action of a view, skipping any whose kind needs a
     * handler that was not supplied.
     *
     * @param  actions  the neutral actions to render.
     * @param  handlers the operation handlers, keyed by operation id.
     * @param  basePath the entity's route base, prefixed to a relative
     *                  target route.
     * @return          the rendered controls, in declaration order.
     */
    public static List<Component> renderAll(
        final List<UiAction> actions, final Map<String, Runnable> handlers, final String basePath) {

        return renderAll(actions, handlers, basePath, UiFlagEvaluatorHolder.current());
    }

    /**
     * Renders the actions a caller may currently be offered.
     *
     * <p>
     * A control whose gating flag is off is not rendered at all rather
     * than rendered disabled: the backend answers {@code 404} for it, so
     * showing a greyed-out control would advertise a capability that
     * does not exist for this caller.
     * </p>
     *
     * @param  actions   the neutral actions to render.
     * @param  handlers  the data-operation handlers by operation id.
     * @param  basePath  the base path navigation targets resolve against.
     * @param  isEnabled resolves whether a named flag is currently on.
     * @return           the rendered controls, in declaration order.
     */
    public static List<Component> renderAll(
        final List<UiAction> actions, final Map<String, Runnable> handlers, final String basePath,
        final Predicate<String> isEnabled) {

        final List<Component> controls = new ArrayList<>();

        for (final UiAction action: UiActionVisibility.visible(actions, isEnabled)) {

            final Component control = render(action, handlers, basePath);

            if (control != null) {

                controls.add(control);
            }
        }
        return controls;
    }

    /**
     * Renders one action, or returns {@code null} when the action names an
     * operation no handler was registered for.
     *
     * @param  action   the neutral action to render.
     * @param  handlers the operation handlers, keyed by operation id.
     * @param  basePath the entity's route base.
     * @return          the control, or {@code null} when unrenderable.
     */
    public static @Nullable
        Component render(final UiAction action, final Map<String, Runnable> handlers, final String basePath) {

        return switch (action.kind()) {

            case CREATE, EDIT, NAVIGATE, CANCEL -> navigation(action, basePath);
            case EXPORT -> download(action, basePath);
            case SUBMIT, DELETE -> operation(action, handlers);
        };
    }

    private static Component navigation(final UiAction action, final String basePath) {

        final String route = resolve(action.targetRoute(), basePath);
        final Button button = labelled(new Button(action.label()));
        button.addClickListener(click -> UI.getCurrent().navigate(route));
        return button;
    }

    private static Component download(final UiAction action, final String basePath) {

        final Anchor anchor = new Anchor(resolve(action.targetRoute(), basePath), action.label());
        anchor.getElement().setAttribute("download", true);
        anchor.addClassName(ACTION_CLASS);
        return anchor;
    }

    private static @Nullable Component operation(final UiAction action, final Map<String, Runnable> handlers) {

        final Runnable handler = handlers.get(action.operationId());

        if (handler == null) {

            return null;
        }
        final Button button = labelled(new Button(action.label()));

        if (action.confirm()) {

            button.addClickListener(click -> confirm(action.label(), handler));
        } else {

            button.addClickListener(click -> handler.run());
        }
        return button;
    }

    private static void confirm(final String label, final Runnable handler) {

        final Dialog dialog = new Dialog();
        dialog.setHeaderTitle(label);
        dialog.add(new Span(VaadinText.of(UiText.DELETE_WARNING)));

        final Button confirm = labelled(new Button(CONFIRM_TEXT));
        confirm.addClickListener(click -> {

            dialog.close();
            handler.run();
        });
        final Button cancel = labelled(new Button(CANCEL_TEXT));
        cancel.addClickListener(click -> dialog.close());
        dialog.getFooter().add(new HorizontalLayout(cancel, confirm));
        dialog.open();
    }

    private static Button labelled(final Button button) {

        button.addClassName(ACTION_CLASS);
        return button;
    }

    private static String resolve(final @Nullable String targetRoute, final String basePath) {

        if (targetRoute == null || targetRoute.isEmpty()) {

            return basePath;
        }

        if (targetRoute.startsWith("/")) {

            return targetRoute;
        }
        return basePath + '/' + targetRoute;
    }
}
