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

import java.io.Serializable;
import java.util.Collections;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;

import org.jspecify.annotations.Nullable;

/**
 * What an entity's row ownership changes on a rendered screen.
 *
 * <p>
 * The server narrows every write of an owned entity to the caller's own rows and
 * to the shared rows its shared roles cover, and it decides the owner of a row
 * itself: a caller without a shared role always stores a row as their own, and a
 * shared-role holder chooses between their own and a shared row. A screen follows
 * the same rule, so it neither offers Edit and Delete on a row whose only outcome
 * is "not found", nor asks anyone to type an owner the server would overrule.
 * </p>
 *
 * <p>
 * The rule compares a row's owner with the viewer's subject, which only holds when
 * the owner is plain text the server fills with the principal's name
 * ({@code tracksSubject}). Any other owner — an identifier, a relationship — keeps
 * every row's actions and offers no sharing choice, while still never showing the
 * owner as an input: the owner the row already carries is submitted unchanged.
 * </p>
 *
 * <p>
 * The owner a form submits never drops the stored one. An update carries the whole
 * row, and an absent owner means "shared" to a shared-role holder — so a screen
 * that simply left the owner out would publish the holder's own row to everybody
 * the moment they saved it.
 * </p>
 *
 * {@snippet :
 *
 * UiOwnership ownership = new UiOwnership(Set.of("ADMIN"), true);
 *
 * boolean offered = ownership.canWrite(viewer, note.owner());
 *
 * String owner = ownership.ownerToSubmit(viewer, UiSharing.PRIVATE, stored.owner());
 * }
 *
 * @param  sharedRoles   the roles that may write a shared row — empty when the
 *                       entity keeps no readable shared rows, since nobody can
 *                       write a row nobody may read.
 * @param  tracksSubject whether the owner is the principal's name, so a row's
 *                       owner can be compared with the viewer.
 * @author               Malcolm Rozé
 * @see                  UiViewer
 * @since                0.9.0
 */
public record UiOwnership(Set<String> sharedRoles, boolean tracksSubject) implements Serializable {

    /**
     * Canonical constructor copying the shared roles into a stable, immutable order.
     *
     * @param sharedRoles   the roles that may write a shared row.
     * @param tracksSubject whether the owner is the principal's name.
     */
    public UiOwnership {

        sharedRoles = Collections.unmodifiableSet(new TreeSet<>(sharedRoles));
    }

    /**
     * Whether a row's Edit and Delete are offered to the viewer.
     *
     * {@snippet :
     *
     * if (ownership.canWrite(viewer, row.owner())) {
     *
     *     actions.add(edit);
     * }
     * }
     *
     * @param  viewer the viewer.
     * @param  owner  the owner the row carries, {@code null} for a shared row.
     * @return        whether the row's write actions should be offered.
     */
    public boolean canWrite(final UiViewer viewer, final @Nullable Object owner) {

        return !tracksSubject || viewer.canWriteOwned(Objects.toString(owner, null), sharedRoles);
    }

    /**
     * Whether the form offers the viewer the <em>Just me / Everyone</em> choice.
     *
     * <p>
     * Only a shared-role holder whose subject is known gets it: anyone else always
     * stores their own row, which the server does without being asked.
     * </p>
     *
     * {@snippet :
     *
     * if (ownership.offersSharing(viewer)) {
     *
     *     form.add(sharingChoice);
     * }
     * }
     *
     * @param  viewer the viewer.
     * @return        whether to render the choice.
     */
    public boolean offersSharing(final UiViewer viewer) {

        return tracksSubject && viewer.subject() != null && viewer.canWriteShared(sharedRoles);
    }

    /**
     * The choice a form creating a row starts on.
     *
     * <p>
     * A new row starts as the viewer's own: sharing is the choice that discloses, so
     * it is the one a person makes, never the one they fall into by not looking.
     * </p>
     *
     * {@snippet :
     *
     * UiSharing initial = ownership.newRowSharing();
     * }
     *
     * @return {@link UiSharing#PRIVATE}.
     */
    public UiSharing newRowSharing() {

        return UiSharing.PRIVATE;
    }

    /**
     * The choice a form editing a stored row starts on: where the row already is.
     *
     * {@snippet :
     *
     * UiSharing initial = ownership.storedRowSharing(existing.owner());
     * }
     *
     * @param  storedOwner the owner the edited row carries, {@code null} when shared.
     * @return             {@link UiSharing#EVERYONE} for a shared row, {@link UiSharing#PRIVATE} otherwise.
     */
    public UiSharing storedRowSharing(final @Nullable Object storedOwner) {

        if (storedOwner == null) {

            return UiSharing.EVERYONE;
        }
        return UiSharing.PRIVATE;
    }

    /**
     * The owner a form submits for the row it saves.
     *
     * <p>
     * A shared-role holder's choice decides: their own subject, or no owner for a
     * shared row. Everyone else submits the owner the row already carries — none on
     * a create, so the server stamps the viewer as the owner, and the stored one on
     * an update, so saving never moves the row.
     * </p>
     *
     * {@snippet :
     *
     * String owner = ownership.ownerToSubmit(viewer, UiSharing.fromParameter(sharing), stored.owner());
     * }
     *
     * @param  viewer      the viewer.
     * @param  choice      the submitted sharing choice; ignored unless the choice is
     *                     offered to this viewer.
     * @param  storedOwner the owner the saved row carries, {@code null} when shared or
     *                     when creating.
     * @return             the owner to submit, {@code null} for none.
     */
    public @Nullable
        String ownerToSubmit(final UiViewer viewer, final UiSharing choice, final @Nullable Object storedOwner) {

        if (!offersSharing(viewer)) {

            return Objects.toString(storedOwner, null);
        }

        if (choice == UiSharing.EVERYONE) {

            return null;
        }
        return viewer.subject();
    }
}
