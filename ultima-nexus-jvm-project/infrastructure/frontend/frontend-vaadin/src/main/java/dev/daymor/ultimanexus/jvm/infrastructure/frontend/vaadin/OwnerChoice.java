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

import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;

import com.vaadin.flow.component.radiobutton.RadioButtonGroup;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.ui.UiOwnership;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiSharing;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiText;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiViewer;

/**
 * Decides the owner an owned entity's Vaadin form submits, in place of an owner input.
 *
 * <p>
 * The form never shows the owner. A shared-role holder gets the <em>Just me /
 * Everyone</em> choice; everyone else gets nothing, and the form submits the owner
 * the edited row already carries — so saving never moves a row, and a create leaves
 * the owner for the server to stamp. The row's stored owner is kept here, on the
 * server side of the view, rather than round-tripped through a browser field.
 * </p>
 *
 * @param  <M> the entity model type
 * @author     Malcolm Rozé
 * @see        UiOwnership
 * @since      0.9.0
 */
final class OwnerChoice<M> {

    /** The stable DOM id of the sharing choice. */
    static final String SHARING_ID = "un-sharing";

    /** The entity's ownership rule. */
    private final UiOwnership ownership;

    /** Who is filling in the form, resolved while the view was built. */
    private final UiViewer viewer;

    /** The name the write assembly reads the owner under. */
    private final String ownerField;

    /** Reads the owner a row carries. */
    private final Function<M, @Nullable Object> ownerOf;

    /** Whether the viewer is offered the choice at all. */
    private final boolean offered;

    /** The choice, shown only when {@link #offered}; a Vaadin component is serializable. */
    private final RadioButtonGroup<UiSharing> choice = sharingChoice();

    /** The owner the edited row carries; empty when shared or creating. */
    private Optional<Object> storedOwner = Optional.empty();

    /**
     * Creates the owner decision for one form.
     *
     * @param ownership  the entity's ownership rule
     * @param viewer     who is filling in the form
     * @param ownerField the name the write assembly reads the owner under
     * @param ownerOf    reads the owner a row carries
     */
    OwnerChoice(
        final UiOwnership ownership, final UiViewer viewer, final String ownerField,
        final Function<M, @Nullable Object> ownerOf) {

        this.ownership = ownership;
        this.viewer = viewer;
        this.ownerField = ownerField;
        this.ownerOf = ownerOf;
        this.offered = ownership.offersSharing(viewer);
    }

    private static RadioButtonGroup<UiSharing> sharingChoice() {

        final RadioButtonGroup<UiSharing> group = new RadioButtonGroup<>(VaadinText.of(UiText.SHARING));
        group.setId(SHARING_ID);
        group.setItems(UiSharing.values());
        group.setItemLabelGenerator(sharing -> VaadinText.of(sharing.label()));
        group.setValue(UiSharing.PRIVATE);

        return group;
    }

    /**
     * The choice the form shows, when the viewer is offered one.
     *
     * @return the choice component, or empty to show nothing.
     */
    Optional<RadioButtonGroup<UiSharing>> component() {

        if (!offered) {

            return Optional.empty();
        }
        return Optional.of(choice);
    }

    /**
     * Prepares the decision for a form creating a row: no stored owner, and the choice on
     * <em>Just me</em>.
     */
    void loadNew() {

        storedOwner = Optional.empty();
        choice.setValue(ownership.newRowSharing());
    }

    /**
     * Records the row the form now edits, and starts the choice where the row is.
     *
     * @param model the edited row
     */
    void loadStored(final M model) {

        storedOwner = Optional.ofNullable(ownerOf.apply(model));
        choice.setValue(ownership.storedRowSharing(storedOwner.orElse(null)));
    }

    /**
     * Adds the owner the form submits to the entered values.
     *
     * @param values the entered values, keyed by field name
     */
    void contribute(final Map<String, @Nullable String> values) {

        final UiSharing chosen = Objects.requireNonNullElse(choice.getValue(), UiSharing.PRIVATE);
        values.put(ownerField, ownership.ownerToSubmit(viewer, chosen, storedOwner.orElse(null)));
    }
}
