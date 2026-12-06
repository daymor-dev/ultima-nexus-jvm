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
import java.util.function.UnaryOperator;
import java.util.stream.Collectors;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.notification.NotificationVariant;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.security.RestrictedFieldWrites;
import dev.daymor.ultimanexus.jvm.application.contract.security.WriteKind;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiValidationText;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiViewer;

/**
 * What an entity's write-restricted fields do to its Vaadin form, for the viewer
 * filling it in.
 *
 * <p>
 * A generated form hands one of these to
 * {@link AbstractEntityFormView#enableRestrictedWrites}. It hides an input the
 * viewer may not write, marks one a new record needs, replaces the save with an
 * explanation when the viewer can never complete a create, and refuses a
 * submission the rules refuse — the form writes in-process, so this check is
 * what stands where the serializer guard stands on REST.
 * </p>
 *
 * {@snippet :
 *
 * enableRestrictedWrites(new RestrictedFormGate(viewers.currentViewer(), RESTRICTED_WRITES));
 * }
 *
 * @author Malcolm Rozé
 * @see    RestrictedFieldWrites
 * @since  0.9.0
 */
public final class RestrictedFormGate implements Serializable {

    /** The stable DOM id of the notice explaining why a create is not offered. */
    public static final String CREATE_BLOCKED_ID = "un-create-blocked";

    /** How long a refused submission's notification stays on screen, in milliseconds. */
    private static final int REFUSAL_DURATION_MILLIS = 6000;

    @Serial
    private static final long serialVersionUID = 1L;

    /** The restricted fields as they apply to the viewer. */
    private final ViewerFieldWrites access;

    /** Explains why a create is not offered, shown only while it is not; a component is serializable. */
    private final Span noticeSpan = new Span();

    /**
     * Applies an entity's restricted fields to the viewer filling in its form.
     *
     * @param viewer who is filling in the form.
     * @param writes the entity's restricted fields.
     */
    public RestrictedFormGate(final UiViewer viewer, final RestrictedFieldWrites writes) {

        this.access
            = new ViewerFieldWrites(Objects.requireNonNull(viewer, "viewer"), Objects.requireNonNull(writes, "writes"));
        noticeSpan.setId(CREATE_BLOCKED_ID);
        noticeSpan.setVisible(false);
    }

    /**
     * Returns the notice the form places above its inputs.
     *
     * @return the notice component.
     */
    Component notice() {

        return noticeSpan;
    }

    /**
     * Returns whether the named field's input is shown and its value submitted.
     *
     * @param  field    the field's name.
     * @param  editedId the id being edited, {@code null} when the form creates one.
     * @return          {@code true} when the input is shown and submitted.
     */
    boolean submits(final String field, final @Nullable String editedId) {

        return access.shown(field, kindOf(editedId));
    }

    /**
     * Shows, marks and gates the form's inputs for a create or an edit.
     *
     * @param inputs   the form's inputs keyed by field name.
     * @param labelOf  reads a field's label from its name.
     * @param editedId the identifier of the record being edited, or
     *                 {@code null} when the form creates one.
     * @param save     the form's save button.
     */
    void apply(
        final Map<String, FormInput> inputs, final UnaryOperator<String> labelOf, final @Nullable String editedId,
        final Button save) {

        final WriteKind kind = kindOf(editedId);

        for (final Map.Entry<String, FormInput> input: inputs.entrySet()) {

            input.getValue().visible(access.shown(input.getKey(), kind));

            if (access.markedRequired(input.getKey(), kind)) {

                input.getValue().markRequired();
            } else {

                input.getValue().unmarkRequired();
            }
        }
        final List<String> blocking = access.blocking(kind);
        noticeSpan.setText(VaadinText.of(UiValidationText.CREATE_RESTRICTED)
            + " "
            + blocking.stream().map(labelOf).collect(Collectors.joining(", ")));
        noticeSpan.setVisible(!blocking.isEmpty());
        save.setEnabled(blocking.isEmpty());
    }

    /**
     * Returns whether the submitted values may be written, telling the viewer
     * why not when they may not.
     *
     * @param  values   the submitted values.
     * @param  labelOf  reads a field's label from its name.
     * @param  editedId the identifier of the record being edited, or
     *                  {@code null} when the submission creates one.
     * @return          {@code true} when the submission may be handed on.
     */
    boolean admits(
        final Map<String, @Nullable String> values, final UnaryOperator<String> labelOf,
        final @Nullable String editedId) {

        final Optional<RestrictedFieldWrites.Refusal> refusal = access.refusal(values, kindOf(editedId));
        refusal.ifPresent(refused -> show(refused, labelOf));
        return refusal.isEmpty();
    }

    private static WriteKind kindOf(final @Nullable String editedId) {

        if (editedId == null) {

            return WriteKind.CREATE;
        }
        return WriteKind.REPLACE;
    }

    private static void show(final RestrictedFieldWrites.Refusal refusal, final UnaryOperator<String> labelOf) {

        final String sentence
            = labelOf.apply(refusal.field()) + ": " + VaadinText.of(ViewerFieldWrites.reasonOf(refusal));
        final Notification notification
            = Notification.show(sentence, REFUSAL_DURATION_MILLIS, Notification.Position.BOTTOM_START);
        notification.addThemeVariants(NotificationVariant.LUMO_ERROR);
    }
}
