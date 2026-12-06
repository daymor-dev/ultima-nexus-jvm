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

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;

import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import dev.daymor.ultimanexus.jvm.application.contract.security.MaskedReadWrite;
import dev.daymor.ultimanexus.jvm.application.contract.security.RestrictedFieldWrite;
import dev.daymor.ultimanexus.jvm.application.contract.security.RestrictedFieldWrites;
import dev.daymor.ultimanexus.jvm.application.contract.security.WriteKind;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiViewer;

/**
 * The htmx form's handling of fields only some roles may write.
 *
 * <p>
 * A generated htmx controller runs on the server and hands the model straight to
 * the service, so no serializer guard stands between the viewer and a
 * restricted field. The form therefore renders such a field only for a viewer
 * holding one of its roles, marks it required where a new record needs it, and
 * tells a viewer who can never complete a create why instead of offering one —
 * and the controller checks every submission with {@link #enforce} before it
 * writes, because a request can carry a parameter whatever the form showed.
 * </p>
 *
 * {@snippet :
 *
 * model.addAllAttributes(
 *     HtmxRestrictedWrites.formAttributes(RESTRICTED_WRITES, viewers.currentViewer(), WriteKind.CREATE));
 *
 * HtmxRestrictedWrites.enforce(RESTRICTED_WRITES, viewers.currentViewer(), WriteKind.CREATE,
 *     field -> "salary".equals(field) ? salary : null);
 * }
 *
 * @author Malcolm Rozé
 * @see    RestrictedFieldWrites
 * @since  0.9.0
 */
public final class HtmxRestrictedWrites {

    /** The model key naming the fields the viewer may not write, whose inputs are not rendered. */
    public static final String HIDDEN_KEY = "unHiddenFields";

    /** The model key naming the fields a new record needs and the viewer may write. */
    public static final String REQUIRED_KEY = "unRequiredFields";

    /** The model key naming the fields that keep this viewer from creating a record at all. */
    public static final String CREATE_BLOCKED_KEY = "unCreateBlocked";

    private HtmxRestrictedWrites() {

        // Not instantiable
    }

    /**
     * The form-model entries describing which restricted inputs the form renders,
     * which it marks required, and whether it may offer a create at all.
     *
     * {@snippet :
     *
     * model.addAllAttributes(
     *     HtmxRestrictedWrites.formAttributes(RESTRICTED_WRITES, viewers.currentViewer(), WriteKind.REPLACE));
     * }
     *
     * @param  writes the entity's restricted fields.
     * @param  viewer who is looking at the form.
     * @param  kind   whether the form creates a record or edits one.
     * @return        the model entries; the required and blocking sets are
     *                empty on an edit, which keeps a stored value when a field
     *                is left out.
     */
    public static Map<String, Object> formAttributes(
        final RestrictedFieldWrites writes, final UiViewer viewer, final WriteKind kind) {

        final Set<String> hidden = new LinkedHashSet<>();
        final Set<String> required = new LinkedHashSet<>();
        final boolean creating = kind == WriteKind.CREATE;

        for (final RestrictedFieldWrite write: writes.writes()) {

            if (write.writableBy(viewer::canPerform)) {

                addIf(required, write.field(), creating && write.requiredOnCreate());
            } else {

                hidden.add(write.field());
            }
        }

        for (final MaskedReadWrite read: writes.maskedReads()) {

            if (!creating && !read.readableBy(viewer::canPerform)) {

                hidden.add(read.field());
            }
        }
        List<String> blocking = List.of();

        if (creating) {

            blocking = writes.unwritableRequired(viewer::canPerform);
        }

        return Map.of(HIDDEN_KEY, Set.copyOf(hidden), REQUIRED_KEY, Set.copyOf(required), CREATE_BLOCKED_KEY, blocking);
    }

    /**
     * Refuses a submission the viewer may not make: {@code 403} for a restricted
     * field supplied without its role, {@code 400} naming a field a new record
     * needs and the submission left blank.
     *
     * {@snippet :
     *
     * HtmxRestrictedWrites.enforce(RESTRICTED_WRITES, viewers.currentViewer(), WriteKind.CREATE,
     *     field -> "salary".equals(field) ? salary : null);
     * }
     *
     * @param  writes                  the entity's restricted fields.
     * @param  viewer                  who submitted the form.
     * @param  kind                    whether the submission creates a record or
     *                                 edits one.
     * @param  submitted               reads a restricted field's submitted text,
     *                                 {@code null} when the request carries none.
     * @throws ResponseStatusException when the submission is refused.
     */
    public static void enforce(
        final RestrictedFieldWrites writes, final UiViewer viewer, final WriteKind kind,
        final Function<String, @Nullable String> submitted) {

        final Optional<RestrictedFieldWrites.Refusal> refusal
            = writes.refusal(field -> blankToNull(submitted.apply(field)), kind, viewer::canPerform);

        if (refusal.isPresent()) {

            throw new ResponseStatusException(statusOf(refusal.get()), refusal.get().message());
        }
    }

    private static void addIf(final Set<String> names, final String name, final boolean wanted) {

        if (wanted) {

            names.add(name);
        }
    }

    private static HttpStatus statusOf(final RestrictedFieldWrites.Refusal refusal) {

        if (refusal.reason() == RestrictedFieldWrites.Reason.NOT_PERMITTED) {

            return HttpStatus.FORBIDDEN;
        }
        return HttpStatus.BAD_REQUEST;
    }

    private static @Nullable String blankToNull(final @Nullable String text) {

        if (text == null || text.isBlank()) {

            return null;
        }
        return text;
    }
}
