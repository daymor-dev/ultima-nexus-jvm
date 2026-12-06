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

import java.util.Arrays;
import java.util.List;
import java.util.Map;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.ui.UiOwnership;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiSharing;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiViewer;

/**
 * Builds the <em>Just me / Everyone</em> choice an owned entity's htmx form offers
 * a shared-role holder in place of the owner input.
 *
 * <p>
 * The owner is never a form field: the choice is posted as a {@value #SHARING_PARAM}
 * parameter naming a {@link UiSharing} constant, and the generated controller turns
 * it into the owner through {@link UiOwnership#ownerToSubmit}, reading the stored
 * owner from the row itself on an update. Nothing the browser sends can name an
 * owner, so nothing it sends can move a row into somebody else's scope — and the
 * server still refuses one that tried.
 * </p>
 *
 * {@snippet :
 *
 * model.addAllAttributes(HtmxOwnership.newRowSharing(OWNERSHIP, viewers.currentViewer()));
 * }
 *
 * @author Malcolm Rozé
 * @see    UiOwnership
 * @since  0.9.0
 */
public final class HtmxOwnership {

    /**
     * The request parameter carrying the chosen {@link UiSharing} constant — also the
     * model key the form template reads the offered choices under, since the template
     * names its radio inputs after it.
     */
    public static final String SHARING_PARAM = "sharing";

    private HtmxOwnership() {

        // Not instantiable
    }

    /**
     * The form-model entries for the sharing choice on a form creating a row.
     *
     * {@snippet :
     *
     * model.addAllAttributes(HtmxOwnership.newRowSharing(OWNERSHIP, viewers.currentViewer()));
     * }
     *
     * @param  ownership the entity's ownership rule.
     * @param  viewer    who is looking at the form.
     * @return           the choice's model entries, starting on <em>Just me</em>; empty
     *                   when the viewer is not offered one.
     */
    public static Map<String, Object> newRowSharing(final UiOwnership ownership, final UiViewer viewer) {

        return sharingModel(ownership, viewer, ownership.newRowSharing());
    }

    /**
     * The form-model entries for the sharing choice on a form editing a stored row.
     *
     * {@snippet :
     *
     * model.addAllAttributes(HtmxOwnership.storedRowSharing(OWNERSHIP, viewers.currentViewer(), existing.getOwner()));
     * }
     *
     * @param  ownership   the entity's ownership rule.
     * @param  viewer      who is looking at the form.
     * @param  storedOwner the owner the edited row carries, {@code null} when shared.
     * @return             the choice's model entries, starting where the row is; empty
     *                     when the viewer is not offered one.
     */
    public static Map<String, Object> storedRowSharing(
        final UiOwnership ownership, final UiViewer viewer, final @Nullable Object storedOwner) {

        return sharingModel(ownership, viewer, ownership.storedRowSharing(storedOwner));
    }

    private static
        Map<String, Object> sharingModel(final UiOwnership ownership, final UiViewer viewer, final UiSharing selected) {

        if (!ownership.offersSharing(viewer)) {

            return Map.of();
        }
        final List<Map<String, Object>> options
            = Arrays.stream(UiSharing.values()).map(choice -> option(choice, selected)).toList();

        return Map.of(SHARING_PARAM, options);
    }

    private static Map<String, Object> option(final UiSharing choice, final UiSharing selected) {

        return Map.of("value", choice.name(), "messageKey", choice.label().messageKey(), "selected",
            choice == selected);
    }
}
