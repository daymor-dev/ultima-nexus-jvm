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

import java.io.Serial;
import java.io.Serializable;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.security.RestrictedFieldWrites;
import dev.daymor.ultimanexus.jvm.application.contract.security.WriteKind;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiValidationText;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiViewer;

/**
 * The restricted fields of the entity a Vaadin form writes, as they apply to the
 * viewer filling it in.
 *
 * <p>
 * Kept apart from the form view so the view asks three plain questions — may this
 * viewer write this field, does a new record need it, and what stops this
 * submission — while the answers stay the ones every other write surface gives,
 * through {@link RestrictedFieldWrites}.
 * </p>
 *
 * {@snippet :
 *
 * ViewerFieldWrites access = new ViewerFieldWrites(viewers.currentViewer(), RESTRICTED_WRITES);
 *
 * if (!access.writable("salary")) {
 *
 *     salaryInput.setVisible(false);
 * }
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class ViewerFieldWrites implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** Who is filling in the form. */
    private final UiViewer viewer;

    /** The entity's restricted fields. */
    private final RestrictedFieldWrites writes;

    /**
     * Applies the restricted fields to one viewer.
     *
     * @param viewer who is filling in the form.
     * @param writes the entity's restricted fields.
     */
    ViewerFieldWrites(final UiViewer viewer, final RestrictedFieldWrites writes) {

        this.viewer = Objects.requireNonNull(viewer, "viewer");
        this.writes = Objects.requireNonNull(writes, "writes");
    }

    /**
     * Returns whether the viewer may fill in the named field.
     *
     * @param  field the field's name.
     * @return       {@code true} for an unrestricted field or one the viewer
     *               holds a role for.
     */
    boolean writable(final String field) {

        return writes.writable(field, viewer::canPerform);
    }

    /**
     * Returns whether the form offers the named field and submits its value:
     * the viewer may write it, and an edit does not show it masked — a masked
     * value submitted back would be refused, and leaving it out keeps the stored
     * one.
     *
     * @param  field the field's name.
     * @param  kind  whether the form creates a record or edits one.
     * @return       {@code true} when the input is shown and submitted.
     */
    boolean shown(final String field, final WriteKind kind) {

        return writable(field) && !(kind == WriteKind.REPLACE && writes.readsMasked(field, viewer::canPerform));
    }

    /**
     * Returns whether the form marks the named field required.
     *
     * @param  field the field's name.
     * @param  kind  whether the form creates a record or edits one.
     * @return       {@code true} on a create, for a restricted field a new
     *               record needs and the viewer may fill in.
     */
    boolean markedRequired(final String field, final WriteKind kind) {

        return kind == WriteKind.CREATE && writes.requiredOnCreate(field) && writable(field);
    }

    /**
     * Returns the fields that keep the viewer from creating a record at all.
     *
     * @param  kind whether the form creates a record or edits one.
     * @return      the blocking fields' names; empty on an edit.
     */
    List<String> blocking(final WriteKind kind) {

        if (kind == WriteKind.CREATE) {

            return writes.unwritableRequired(viewer::canPerform);
        }
        return List.of();
    }

    /**
     * Returns why the submitted values may not be written, or empty.
     *
     * @param  values the submitted values, a blank one counting as absent.
     * @param  kind   whether the submission creates a record or edits one.
     * @return        the refusal, or empty.
     */
    Optional<RestrictedFieldWrites.Refusal> refusal(final Map<String, @Nullable String> values, final WriteKind kind) {

        return writes.refusal(field -> blankToNull(values.get(field)), kind, viewer::canPerform);
    }

    /**
     * Returns the words explaining a refusal to the viewer.
     *
     * @param  refusal the refused write.
     * @return         the field-not-permitted sentence, or the required-field one.
     */
    static UiValidationText reasonOf(final RestrictedFieldWrites.Refusal refusal) {

        if (refusal.reason() == RestrictedFieldWrites.Reason.NOT_PERMITTED) {

            return UiValidationText.FIELD_RESTRICTED;
        }

        if (refusal.reason() == RestrictedFieldWrites.Reason.MASKED_VALUE) {

            return UiValidationText.FIELD_MASKED;
        }
        return UiValidationText.INVALID_REQUIRED;
    }

    private static @Nullable String blankToNull(final @Nullable String text) {

        if (text == null || text.isBlank()) {

            return null;
        }
        return text;
    }
}
