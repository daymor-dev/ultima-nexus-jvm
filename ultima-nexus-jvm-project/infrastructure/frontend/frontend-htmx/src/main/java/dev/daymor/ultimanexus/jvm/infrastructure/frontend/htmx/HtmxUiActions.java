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

package dev.daymor.ultimanexus.jvm.infrastructure.frontend.htmx;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.ui.UiAction;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiActionKind;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiActionVisibility;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiFlagEvaluatorHolder;

/**
 * Resolves a neutral {@link UiAction} into the render-ready attributes the
 * htmx fragments bind.
 *
 * <p>
 * This is the htmx peer of the Vaadin action dispatch: the single place the
 * framework decides what an action <em>kind</em> means on a hypermedia
 * frontend, so a feature that adds a kind contributes only its target and
 * inherits the verb, swap behaviour, and confirmation prompt every other
 * kind already has.
 * </p>
 *
 * <p>
 * A kind resolves to one of three shapes: a link that navigates
 * ({@link UiActionKind#CREATE}, {@link UiActionKind#EDIT},
 * {@link UiActionKind#NAVIGATE}, {@link UiActionKind#CANCEL}); a plain
 * download link whose response is a file rather than a fragment
 * ({@link UiActionKind#EXPORT}); or an htmx-issued request that swaps the
 * affected markup in place ({@link UiActionKind#SUBMIT},
 * {@link UiActionKind#DELETE}). The template renders whichever shape the
 * {@code control} key names, so adding a kind never edits the template.
 * </p>
 *
 * {@snippet :
 *
 * List<Map<String, Object>> actions = HtmxUiActions.resolveAll(view.actions(), "/products", null);
 * }
 *
 * @author Malcolm Rozé
 * @see    UiActionKind
 * @since  0.9.0
 */
public final class HtmxUiActions {

    /** Model key carrying the resolved actions a view offers. */
    public static final String ACTIONS_KEY = "actions";

    /** Model key naming which control shape the template renders. */
    public static final String CONTROL_KEY = "control";

    /** Model key carrying the control's visible label. */
    public static final String LABEL_KEY = "label";

    /** Model key carrying the resolved target path. */
    public static final String HREF_KEY = "href";

    /** Model key carrying the HTTP verb an htmx request issues. */
    public static final String VERB_KEY = "verb";

    /** Model key carrying the confirmation prompt, absent when not required. */
    public static final String CONFIRM_KEY = "confirm";

    /** Control shape for a plain navigation link. */
    public static final String CONTROL_LINK = "link";

    /** Control shape for a file download link. */
    public static final String CONTROL_DOWNLOAD = "download";

    /** Control shape for an htmx-issued request. */
    public static final String CONTROL_REQUEST = "request";

    /** The verb a delete action issues. */
    private static final String DELETE_VERB = "delete";

    /** The verb a submit action issues. */
    private static final String POST_VERB = "post";

    private HtmxUiActions() {

        // Not instantiable
    }

    /**
     * Adds the resolved actions to a view model under {@link #ACTIONS_KEY}.
     *
     * <p>
     * Owning the key here keeps every action concern — the key, the control
     * shapes, and the target resolution — in one type, so a view-model
     * builder needs to know only that actions exist.
     * </p>
     *
     * @param model    the view model to add to.
     * @param actions  the neutral actions the view offers.
     * @param basePath the entity's route base.
     */
    public static
        void contribute(final Map<String, Object> model, final List<UiAction> actions, final String basePath) {

        model.put(ACTIONS_KEY, resolveAll(actions, basePath, null));
    }

    /**
     * Resolves every action of a view into its render-ready attributes.
     *
     * @param  actions  the neutral actions to resolve.
     * @param  basePath the entity's route base, prefixed to a relative
     *                  target route.
     * @param  rowId    the identifier of the row the actions belong to, or
     *                  {@code null} for view-level actions.
     * @return          the resolved attribute maps, in declaration order.
     */
    public static List<Map<String, Object>> resolveAll(
        final List<UiAction> actions, final String basePath, final @Nullable String rowId) {

        return resolveAll(actions, basePath, rowId, UiFlagEvaluatorHolder.current());
    }

    /**
     * Resolves the actions a caller may currently be offered.
     *
     * <p>
     * A control whose gating flag is off is omitted from the model
     * entirely rather than emitted disabled: the backend answers
     * {@code 404} for it, so rendering it would advertise a capability
     * that does not exist for this caller.
     * </p>
     *
     * @param  actions   the neutral actions to resolve.
     * @param  basePath  the base path targets resolve against.
     * @param  rowId     the row identifier, or {@code null} for a
     *                   collection-level action.
     * @param  isEnabled resolves whether a named flag is currently on.
     * @return           the resolved attribute maps, in declaration
     *                   order.
     */
    public static List<Map<String, Object>> resolveAll(
        final List<UiAction> actions, final String basePath, final @Nullable String rowId,
        final Predicate<String> isEnabled) {

        final List<Map<String, Object>> resolved = new ArrayList<>();

        for (final UiAction action: UiActionVisibility.visible(actions, isEnabled)) {

            resolved.add(resolve(action, basePath, rowId));
        }
        return resolved;
    }

    /**
     * Resolves one action into its render-ready attributes.
     *
     * @param  action   the neutral action to resolve.
     * @param  basePath the entity's route base.
     * @param  rowId    the row identifier, or {@code null} for a
     *                  view-level action.
     * @return          the resolved attributes.
     */
    public static
        Map<String, Object> resolve(final UiAction action, final String basePath, final @Nullable String rowId) {

        final Map<String, Object> model = new LinkedHashMap<>();
        model.put(LABEL_KEY, action.label());
        model.put(CONTROL_KEY, controlOf(action.kind()));
        model.put(HREF_KEY, target(action, basePath, rowId));

        if (action.kind() == UiActionKind.DELETE) {

            model.put(VERB_KEY, DELETE_VERB);
        } else if (action.kind() == UiActionKind.SUBMIT) {

            model.put(VERB_KEY, POST_VERB);
        }

        if (action.confirm()) {

            model.put(CONFIRM_KEY, action.label() + '?');
        }
        return model;
    }

    private static String controlOf(final UiActionKind kind) {

        return switch (kind) {

            case CREATE, EDIT, NAVIGATE, CANCEL -> CONTROL_LINK;
            case EXPORT -> CONTROL_DOWNLOAD;
            case SUBMIT, DELETE -> CONTROL_REQUEST;
        };
    }

    private static String target(final UiAction action, final String basePath, final @Nullable String rowId) {

        final String route = action.targetRoute();

        if (route != null && route.startsWith("/")) {

            return route;
        }
        final StringBuilder path = new StringBuilder(basePath);

        if (route != null && !route.isEmpty()) {

            path.append('/').append(route);
        }

        if (rowId != null) {

            path.append('/').append(rowId);
        }
        return path.toString();
    }
}
