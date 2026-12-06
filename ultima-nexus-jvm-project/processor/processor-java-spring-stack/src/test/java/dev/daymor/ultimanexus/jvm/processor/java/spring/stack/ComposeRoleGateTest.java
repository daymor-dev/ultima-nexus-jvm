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
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadataBuilder;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel.FrontendFieldModel;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityRoleMatrix;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.StoreFileConfigs;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests that a generated screen offers a write action only to a viewer entitled to it.
 *
 * <p>
 * <strong>These exist because of a shipped defect.</strong> An entity declaring
 * {@code @Secured(readRoles = "LISTENER", writeRoles = "ADMIN")} had the rule enforced by
 * the server, which answered 403, while the generated screen offered the create action to
 * everybody — so a newly registered account was shown a button whose only possible
 * outcome was a refusal. The declaration reached one surface and not the other.
 * </p>
 *
 * <p>
 * The wiring is asserted as well as the gate, because a gate the graph never passes a
 * viewer to is inert: the parameter defaults to unrestricted, every action reappears, and
 * the omission still compiles.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ComposeRoleGateTest {

    /** The entity package. */
    private static final String PACKAGE_NAME = "com.example.shop";

    /** The entity simple name. */
    private static final String ENTITY_NAME = "Company";

    /** The generated entity simple name. */
    private static final String ENTITY_CLASS = "CompanyEntity";

    /** The REST and frontend route. */
    private static final String PATH = "companies";

    /** The table name. */
    private static final String TABLE_NAME = "company";

    /** The discriminator column. */
    private static final String DISCRIMINATOR = "dtype";

    /** The no-inheritance marker. */
    private static final String INHERITANCE_NONE = "NONE";

    /** The id type. */
    private static final TypeName UUID_TYPE = ClassName.get("java.util", "UUID");

    /** The single rendered field. */
    private static final String NAME_FIELD = "name";

    /** The single rendered field's label. */
    private static final String NAME_LABEL = "Name";

    /** The runtime import every gated screen needs. */
    private static final String VIEWER_ROLES_IMPORT = "import dev.daymor.ultimanexus.kmp.frontend.ViewerRoles";

    /** The viewer parameter a gated screen declares. */
    private static final String VIEWER_PARAMETER = "viewer: ViewerRoles = ViewerRoles.unrestricted(),";

    /** The viewer argument the graph forwards. */
    private static final String VIEWER_ARGUMENT = "viewer = viewer,";

    @Test
    void shouldGateTheCreateActionOnTheEntitysWriteRoles() {

        final String generated = generator(securedMetadata()).generate();

        assertThat(generated).contains("if (viewer.canPerform(setOf(\"ADMIN\"))) {");
    }

    @Test
    void shouldGateTheDeleteActionOnTheEntitysDeleteRoles() {

        final String generated = generator(securedMetadata()).generate();

        assertThat(generated).contains("if (viewer.canPerform(setOf(\"OWNER\"))) {");
    }

    /**
     * An app declaring no security issues no roles, so gating on them would hide every
     * action from everybody — strictly worse than the defect this gate exists to fix.
     */
    @Test
    void shouldOfferEveryActionWhenTheEntityDeclaresNoSecurity() {

        final String generated = generator(metadata()).generate();

        assertThat(generated).contains("if (viewer.canPerform(emptySet())) {").doesNotContain("setOf(\"");
    }

    @Test
    void shouldTakeTheViewersRolesOnEveryScreenThatGatesAnAction() {

        final String generated = generator(securedMetadata()).generate();

        assertThat(generated).contains(VIEWER_ROLES_IMPORT).contains(VIEWER_PARAMETER);
    }

    /**
     * A gate the graph never passes a viewer to is inert: the screen's parameter defaults to
     * unrestricted, so every action reappears and the omission still compiles. That is exactly
     * why the wiring is asserted here rather than left to a consumer to discover.
     */
    @Test
    void shouldForwardTheViewersRolesFromTheGraphToEveryGatedScreen() {

        final String source = new ComposeNavigationGenerator(securedMetadata(), StoreFileConfigs.none()).generate();

        assertThat(source).contains(VIEWER_PARAMETER)
            .contains(VIEWER_ROLES_IMPORT)
            .containsSubsequence("CompanyListScreen(", VIEWER_ARGUMENT)
            .containsSubsequence("CompanyDetailScreen(", VIEWER_ARGUMENT);
    }

    /**
     * Builds a generator over the given entity.
     *
     * @param  metadata the entity to generate screens for.
     * @return          the generator.
     */
    private static ComposeScreenGenerator generator(final EntityMetadata metadata) {

        return new ComposeScreenGenerator(metadata, view(), StoreFileConfigs.none());
    }

    /**
     * Mirrors an entity declaring {@code @Secured(writeRoles = "ADMIN", deleteRoles = "OWNER")}.
     *
     * @return the metadata carrying a restricting role matrix.
     */
    private static EntityMetadata securedMetadata() {

        final SecurityConfig bare = SecurityConfig.bare();
        final SecurityConfig security
            = new SecurityConfig(true, new SecurityRoleMatrix(List.of("LISTENER"), List.of("ADMIN"), List.of("OWNER")),
                bare.preAuth(), bare.fieldAccess(), bare.csrfMode(), bare.cors(), bare.restrictedFields());
        final DtoContext defaults = DtoContext.DEFAULT;
        final DtoContext context = new DtoContext(defaults.dtoConfig(), defaults.naming(), security,
            defaults.observedConfig(), defaults.loggedConfig(), defaults.cachedConfig(), defaults.eventsConfig());
        return builder().dtoContext(context).build();
    }

    /**
     * The frontend surface the screens are rendered from.
     *
     * @return a single-field Compose view.
     */
    private static FrontendViewModel view() {

        return FrontendViewModel.of(PATH,
            List.of(FrontendFieldModel.of(NAME_FIELD, NAME_LABEL, ClassName.get(String.class), false, true, true)),
            false, Set.of(FrontendViewModel.COMPOSE), false);
    }

    /**
     * Metadata for an entity that declares no security at all.
     *
     * @return the unrestricted metadata.
     */
    private static EntityMetadata metadata() {

        return builder().build();
    }

    /**
     * A builder seeded with everything but the DTO context.
     *
     * @return the seeded builder.
     */
    private static EntityMetadataBuilder builder() {

        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY_NAME, ClassName.get(PACKAGE_NAME, ENTITY_NAME),
                ClassName.get(PACKAGE_NAME, ENTITY_CLASS))
            .idTypeInfo(UUID_TYPE, UUID_TYPE)
            .propertyCatalog(List.<PropertyDescriptor>of(), List.of())
            .api(CrudOperationSet.all(), PATH)
            .persistence(TABLE_NAME, SourceKind.RECORD, PersistenceFlags.NONE,
                new InheritanceInfo(INHERITANCE_NONE, DISCRIMINATOR, ""), PersistenceConfig.EMPTY);
    }
}
