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

import java.util.List;
import java.util.Set;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.DtoContext;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel.FrontendFieldModel;
import dev.daymor.ultimanexus.jvm.processor.common.security.OwnershipConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityRoleMatrix;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.StoreFileConfigs;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests that the generated multiplatform screens follow an entity's {@code @OwnedBy} declaration.
 *
 * <p>
 * <strong>These exist because of a shipped defect.</strong> A tag declared
 * {@code @OwnedBy(value = "owner", sharedRoles = "ADMIN")}: the server narrowed every write to
 * the caller's own tags and, for an administrator, the shared ones, while the detail screen
 * offered Edit and Delete on a shared tag to every listener — whose only outcome was "not
 * found" — and the form asked for the owner as free text the server then overruled.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ComposeOwnershipTest {

    /** The entity package. */
    private static final String PACKAGE_NAME = "com.example.library";

    /** The entity simple name. */
    private static final String ENTITY_NAME = "Tag";

    /** The REST and frontend route. */
    private static final String PATH = "tags";

    /** The owning property. */
    private static final String OWNER = "owner";

    /** The labelled property every form keeps. */
    private static final String NAME = "name";

    /** The role allowed to write a shared row. */
    private static final String ADMIN = "ADMIN";

    /** The role allowed to write at all. */
    private static final String LISTENER = "LISTENER";

    /** The id type. */
    private static final TypeName UUID_TYPE = ClassName.get("java.util", "UUID");

    /** The text type of a subject-named owner. */
    private static final TypeName STRING_TYPE = ClassName.get(String.class);

    /** The owned-row gate a detail write action carries. */
    private static final String OWNED_GATE
        = "&& current.selected?.let { viewer.canWriteOwned(it.owner, setOf(\"ADMIN\")) } == true";

    /** A detail write action gated on both the write role and the row's owner. */
    private static final String GATED_WRITE = "if (viewer.canPerform(setOf(\"LISTENER\")) " + OWNED_GATE + ") {";

    /** The free-text owner input the form must never draw. */
    private static final String OWNER_INPUT = "onValueChange = { state.editOwner(it) }";

    /** The sharing choice's guard. */
    private static final String SHARING_GUARD = "if (viewer.canWriteShared(setOf(\"ADMIN\"))) {";

    /** The viewer parameter the owned form declares. */
    private static final String VIEWER_PARAMETER = "viewer: ViewerRoles = ViewerRoles.unrestricted(),";

    /** The viewer argument forwarded to the form. */
    private static final String VIEWER_ARGUMENT = "viewer = viewer,";

    /** The owned-row check, absent wherever the owner cannot be compared with the viewer. */
    private static final String CAN_WRITE_OWNED = "canWriteOwned";

    /** The shared-row check, present only behind a sharing choice. */
    private static final String CAN_WRITE_SHARED = "canWriteShared";

    /** The owned-row gate of an entity on which nobody may write a shared row. */
    private static final String NO_SHARED_WRITERS_GATE = "viewer.canWriteOwned(it.owner, emptySet())";

    /** The chip the sharing choice is drawn with. */
    private static final String FILTER_CHIP = "FilterChip";

    /** The call opening the scaffolded form in the graph. */
    private static final String FORM_CALL = "TagFormScreen(";

    @Test
    void shouldGateDetailWritesOnTheRowsOwnerWhenTheEntityIsOwned() {

        final String screens = screens(owned(List.of(ADMIN)));

        assertThat(screens).containsSubsequence(GATED_WRITE, "onEdit(id)", GATED_WRITE, "state.delete(id)");
    }

    @Test
    void shouldNeverDrawTheOwnerAsAnInputWhenTheEntityIsOwned() {

        final String screens = screens(owned(List.of(ADMIN)));

        assertThat(screens).doesNotContain(OWNER_INPUT).doesNotContain("value = form.owner,");
    }

    @Test
    void shouldOfferTheSharingChoiceOnlyBehindTheSharedRolesWhenTheEntityIsOwned() {

        final String screens = screens(owned(List.of(ADMIN)));

        assertThat(screens)
            .containsSubsequence("public fun DefaultTagFormScreen(", VIEWER_PARAMETER,
                "viewer.subject?.let { subject ->", SHARING_GUARD, "state.editOwner(subject)", "state.editOwner(\"\")")
            .contains("import androidx.compose.material3.FilterChip")
            .contains("uiText(UiText.SHARING_PRIVATE)")
            .contains("uiText(UiText.SHARING_EVERYONE)");
    }

    @Test
    void shouldStartNewRowAsTheViewersOwnWhenTheViewerMayShare() {

        final String screens = screens(owned(List.of(ADMIN)));

        assertThat(screens).containsSubsequence(SHARING_GUARD,
            "LaunchedEffect(id, subject) { if (id == null) state.editOwner(subject) }", "FilterChip(");
    }

    @Test
    void shouldOfferNoSharingChoiceWhenNoRoleMayWriteSharedRows() {

        final String screens = screens(owned(List.of()));

        assertThat(screens).doesNotContain(CAN_WRITE_SHARED)
            .doesNotContain(FILTER_CHIP)
            .doesNotContain(OWNER_INPUT)
            .contains(NO_SHARED_WRITERS_GATE);
    }

    // The server lets nobody write a shared row when shared rows are unreadable, so "Everyone" there
    // would be stored as the viewer's own row -- the screens must not offer it, whatever sharedRoles says.
    @Test
    void shouldOfferNoSharingChoiceWhenSharedRowsAreUnreadable() {

        final String screens = screens(metadata(PersistenceFlags.withOwnership(false, false, false,
            new OwnershipConfig(true, OWNER, List.of(ADMIN), false, "", ""))));

        assertThat(screens).doesNotContain(CAN_WRITE_SHARED)
            .doesNotContain(FILTER_CHIP)
            .doesNotContain(OWNER_INPUT)
            .contains(NO_SHARED_WRITERS_GATE);
    }

    @Test
    void shouldSendAnEmptyOwnerAsAbsentAndNeverValidateItWhenTheEntityIsOwned() {

        final EntityMetadata metadata = owned(List.of(ADMIN));

        final String formState = new ComposeFormStateGenerator(metadata, view()).generate();

        assertThat(formState).contains("public val ownerValue: String? get() = owner.ifBlank { null }")
            .doesNotContain("put(\"owner\"");
    }

    @Test
    void shouldHandTheViewerToTheFormWhenTheEntityIsOwned() {

        final EntityMetadata metadata = owned(List.of(ADMIN));

        final String scaffold = new ComposeScreenOwnerGenerator(metadata, StoreFileConfigs.none()).generate();
        final String graph = new ComposeNavigationGenerator(metadata, StoreFileConfigs.none()).generate();

        assertThat(scaffold).containsSubsequence("public fun TagFormScreen(", VIEWER_PARAMETER, "DefaultTagFormScreen(",
            VIEWER_ARGUMENT);
        assertThat(graph).containsSubsequence(FORM_CALL, VIEWER_ARGUMENT);
    }

    @Test
    void shouldLeaveAnUnownedEntitysScreensUnchanged() {

        final EntityMetadata metadata = unowned();

        final String screens = screens(metadata);
        final String graph = new ComposeNavigationGenerator(metadata, StoreFileConfigs.none()).generate();

        assertThat(screens).contains(OWNER_INPUT)
            .doesNotContain(CAN_WRITE_OWNED)
            .doesNotContain(CAN_WRITE_SHARED)
            .doesNotContain(FILTER_CHIP)
            .contains("if (viewer.canPerform(setOf(\"LISTENER\"))) {");
        assertThat(graph.substring(graph.indexOf(FORM_CALL))).doesNotContain(VIEWER_ARGUMENT);
    }

    /**
     * An owner reached through a relationship stores the related row's identity, which the viewer's
     * subject is not, so the screens cannot tell whose row it is: the role gate stays alone and no
     * sharing choice is offered, but the owner is still never an input.
     */
    @Test
    void shouldKeepTheRoleGateAloneWhenTheOwnerIsReachedThroughRelationship() {

        final EntityMetadata metadata = metadata(PersistenceFlags.withOwnership(false, false, false,
            new OwnershipConfig(true, "account.id", List.of(ADMIN), true, "", "")));

        final String screens = screens(metadata);

        assertThat(screens).doesNotContain(CAN_WRITE_OWNED).doesNotContain(CAN_WRITE_SHARED);
    }

    private static String screens(final EntityMetadata metadata) {

        return new ComposeScreenGenerator(metadata, view(), StoreFileConfigs.none()).generate();
    }

    private static EntityMetadata owned(final List<String> sharedRoles) {

        return metadata(PersistenceFlags.withOwnership(false, false, false,
            new OwnershipConfig(true, OWNER, sharedRoles, true, "", "")));
    }

    private static EntityMetadata unowned() {

        return metadata(PersistenceFlags.NONE);
    }

    private static EntityMetadata metadata(final PersistenceFlags flags) {

        final SecurityConfig bare = SecurityConfig.bare();
        final SecurityConfig security
            = new SecurityConfig(true, new SecurityRoleMatrix(List.of(LISTENER), List.of(LISTENER), List.of(LISTENER)),
                bare.preAuth(), bare.fieldAccess(), bare.csrfMode(), bare.cors(), bare.restrictedFields());
        final DtoContext defaults = DtoContext.DEFAULT;
        final DtoContext context = new DtoContext(defaults.dtoConfig(), defaults.naming(), security,
            defaults.observedConfig(), defaults.loggedConfig(), defaults.cachedConfig(), defaults.eventsConfig());
        final List<PropertyDescriptor> properties
            = List.of(new PropertyDescriptor(NAME, STRING_TYPE, List.of(), false, false, false, null),
                new PropertyDescriptor(OWNER, STRING_TYPE, List.of(), false, false, false, null));
        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY_NAME, ClassName.get(PACKAGE_NAME, ENTITY_NAME),
                ClassName.get(PACKAGE_NAME, ENTITY_NAME + "Entity"))
            .idTypeInfo(UUID_TYPE, UUID_TYPE)
            .propertyCatalog(properties, List.of())
            .api(CrudOperationSet.all(), PATH)
            .persistence("tag", SourceKind.RECORD, flags, new InheritanceInfo("NONE", "dtype", ""),
                PersistenceConfig.EMPTY)
            .dtoContext(context)
            .build();
    }

    private static FrontendViewModel view() {

        return FrontendViewModel.of(PATH,
            List.of(FrontendFieldModel.of(NAME, "Name", STRING_TYPE, false, true, true),
                FrontendFieldModel.of(OWNER, "Owner", STRING_TYPE, false, true, false)),
            false, Set.of(FrontendViewModel.COMPOSE), false);
    }
}
