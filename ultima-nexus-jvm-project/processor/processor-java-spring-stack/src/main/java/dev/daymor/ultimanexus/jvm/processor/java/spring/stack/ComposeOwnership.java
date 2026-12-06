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

package dev.daymor.ultimanexus.jvm.processor.java.spring.stack;

import java.util.Objects;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendOwnershipModel;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel.FrontendFieldModel;

/**
 * Renders what an entity's {@code @OwnedBy} declaration changes on the generated
 * multiplatform screens.
 *
 * <p>
 * The server narrows every write of an owned entity to the caller's own rows and to the
 * shared rows — rows with no owner — its shared roles cover, and it decides the owner of a
 * row itself: a caller without a shared role always stores a row as their own, and a
 * shared-role holder chooses between their own and a shared row. The screens follow the
 * same rule, so they neither offer Edit and Delete on a row whose only outcome is "not
 * found", nor ask anyone to type an owner the server would overrule.
 * </p>
 *
 * <p>
 * The rule compares a row's owner with the viewer's subject, which only holds when the
 * owner is a plain text property the server fills with the principal's name. An owner that
 * is a relationship, or is reached through one, stores the related row's identity instead;
 * the screens cannot tell the viewer's own rows from anyone else's there, so they keep the
 * role gate alone and offer no sharing choice, while still never showing the owner as an
 * input.
 * </p>
 *
 * <p>
 * The rule itself is {@link FrontendOwnershipModel}, the one the Vaadin and htmx views
 * follow too. On an entity whose shared rows are unreadable the server lets nobody write a
 * shared row, so the screens then offer no <em>Everyone</em> choice either — offering it
 * would store the row as the viewer's own.
 * </p>
 *
 * {@snippet :
 *
 * ComposeOwnership ownership = new ComposeOwnership(metadata, view);
 *
 * String gate = ownership.rowGate();
 * // " && current.selected?.let { viewer.canWriteOwned(it.owner, setOf("ADMIN")) } == true"
 * }
 *
 * @author Malcolm Rozé
 * @see    ComposeRoleGate
 * @since  0.9.0
 */
final class ComposeOwnership {

    /** The owner placeholder. */
    private static final String OWNER_KEY = "{owner}";

    /** The shared-roles placeholder. */
    private static final String SHARED_ROLES_KEY = "{sharedRoles}";

    /** The extra condition a detail write action carries on an owned entity. */
    private static final String ROW_GATE
        = " && current.selected?.let { viewer.canWriteOwned(it.{owner}, {sharedRoles}) } == true";

    /** The viewer an owned entity's form is handed, since the sharing choice depends on who is looking. */
    private static final String FORM_VIEWER_PARAMETER = "    viewer: ViewerRoles = ViewerRoles.unrestricted(),\n";

    /** Forwards the viewer to the form, for an owned entity. */
    private static final String FORM_VIEWER_ARGUMENT = "        viewer = viewer,\n";

    /** Hands the graph's viewer to the form, for an owned entity. */
    private static final String FORM_VIEWER_WIRING = "            viewer = viewer,\n";

    /** The chip the sharing choice is drawn with. */
    private static final String SHARING_IMPORT = "import androidx.compose.material3.FilterChip\n";

    /**
     * The choice between the viewer's own row and a shared one, offered only to a shared-role
     * holder: anyone else always stores their own row, which the server does without being asked.
     * An empty owner is what the request sends as "shared", so the choice writes the viewer's
     * subject or nothing. A new row starts as the viewer's own: sharing is the choice that discloses,
     * so it is the one a person makes, never the one they fall into by not looking.
     */
    private static final String SHARING_CHOICE
        = """
                      viewer.subject?.let { subject ->
                          if (viewer.canWriteShared({sharedRoles})) {
                              LaunchedEffect(id, subject) { if (id == null) state.edit{capitalized}(subject) }
                              Text(text = uiText(UiText.SHARING), style = MaterialTheme.typography.labelSmall)
                              Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                  FilterChip(
                                      selected = form.{owner}.isNotEmpty(),
                                      onClick = { state.edit{capitalized}(subject) },
                                      label = { Text(text = uiText(UiText.SHARING_PRIVATE)) },
                                      modifier = Modifier.pointerCursor(),
                                  )
                                  FilterChip(
                                      selected = form.{owner}.isEmpty(),
                                      onClick = { state.edit{capitalized}("") },
                                      label = { Text(text = uiText(UiText.SHARING_EVERYONE)) },
                                      modifier = Modifier.pointerCursor(),
                                  )
                              }
                          }
                      }
          """;

    /** The entity's resolved frontend view surface. */
    private final FrontendViewModel view;

    /** The ownership rule every generated UI follows, shared with the Vaadin and htmx views. */
    private final FrontendOwnershipModel rule;

    /**
     * Creates the ownership rendering for an entity's screens.
     *
     * @param metadata the entity the screens are generated for.
     * @param view     the entity's resolved frontend view surface.
     */
    ComposeOwnership(final EntityMetadata metadata, final FrontendViewModel view) {

        this.view = Objects.requireNonNull(view, "view");
        this.rule = FrontendOwnershipModel.of(Objects.requireNonNull(metadata, "metadata"));
    }

    /**
     * Whether the entity declares row ownership.
     *
     * @return {@code true} for an {@code @OwnedBy} entity.
     */
    boolean owned() {

        return rule.owned();
    }

    /**
     * Whether the field is the owner, which the form never offers as an input.
     *
     * @param  field the form field.
     * @return       {@code true} for the owning property of an owned entity.
     */
    boolean isOwnerField(final FrontendFieldModel field) {

        return rule.isOwnerField(field);
    }

    /**
     * The condition a detail screen's edit or delete action adds on an owned entity.
     *
     * @return the Kotlin condition suffix, empty when the owner cannot be compared with the
     *         viewer's subject.
     */
    String rowGate() {

        if (!tracksSubject()) {

            return "";
        }
        return substitute(ROW_GATE);
    }

    /**
     * The form's viewer parameter, declared for an owned entity and for one with
     * write-restricted fields.
     *
     * @param  metadata the entity the screens are generated for.
     * @return          the Kotlin parameter line, or empty.
     */
    static String formViewerParameter(final EntityMetadata metadata) {

        return GeneratedFragments.onlyIf(ComposeRestrictedWrites.formNeedsViewer(metadata), FORM_VIEWER_PARAMETER);
    }

    /**
     * Forwards the viewer from the write-once form to the generated one, for an owned entity
     * and for one with write-restricted fields.
     *
     * @param  metadata the entity the screens are generated for.
     * @return          the Kotlin argument line, or empty.
     */
    static String formViewerArgument(final EntityMetadata metadata) {

        return GeneratedFragments.onlyIf(ComposeRestrictedWrites.formNeedsViewer(metadata), FORM_VIEWER_ARGUMENT);
    }

    /**
     * Hands the graph's viewer to the form destination, for an owned entity and for one with
     * write-restricted fields.
     *
     * @param  metadata the entity the screens are generated for.
     * @return          the Kotlin argument line, or empty.
     */
    static String formViewerWiring(final EntityMetadata metadata) {

        return GeneratedFragments.onlyIf(ComposeRestrictedWrites.formNeedsViewer(metadata), FORM_VIEWER_WIRING);
    }

    /**
     * The import the sharing choice needs.
     *
     * @return the Kotlin import line, or empty when no choice is drawn.
     */
    String imports() {

        return GeneratedFragments.onlyIf(offersSharing(), SHARING_IMPORT);
    }

    /**
     * The sharing choice the form draws in place of the owner input.
     *
     * @return the Kotlin block, or empty when the entity offers no choice.
     */
    String sharingChoice() {

        if (!offersSharing()) {

            return "";
        }
        final String owner = ownerProperty();
        return substitute(SHARING_CHOICE).replace("{capitalized}",
            Character.toUpperCase(owner.charAt(0)) + owner.substring(1));
    }

    // The choice writes the viewer's subject, so it needs a subject-comparable owner, a role that may
    // write a shared row at all, and an owner the form state holds -- a read-only owner has no setter.
    private boolean offersSharing() {

        return tracksSubject() && !rule.sharedRoles().isEmpty() && ownerIsEditable();
    }

    private boolean ownerIsEditable() {

        for (final FrontendFieldModel field: view.editableFields()) {

            if (isOwnerField(field)) {

                return true;
            }
        }
        return false;
    }

    private boolean tracksSubject() {

        return rule.tracksSubject();
    }

    private String substitute(final String template) {

        return template.replace(OWNER_KEY, ownerProperty())
            .replace(SHARED_ROLES_KEY, ComposeRoleGate.literal(rule.sharedRoles()));
    }

    private String ownerProperty() {

        return rule.ownerField();
    }
}
