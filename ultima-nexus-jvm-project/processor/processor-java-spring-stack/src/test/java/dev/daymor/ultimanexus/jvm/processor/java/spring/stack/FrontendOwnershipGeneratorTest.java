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

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.TypeName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.BulkDeliverySemantic;
import dev.daymor.ultimanexus.jvm.annotation.CrudOperation;
import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendDirective;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.InputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.security.OwnershipConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests that the generated Vaadin views and htmx controller follow an entity's
 * {@code @OwnedBy} declaration.
 *
 * <p>
 * <strong>These exist because of a documented gap.</strong> Both renderers offered
 * Edit and Delete on every row — the server answered "not found" for rows outside
 * the caller's write scope — and rendered the owner as a free-text input the
 * server overruled. Simply dropping the input would have been worse: an update
 * carries the whole row, and an absent owner means "shared" to a shared-role
 * holder, so saving their own row would have published it.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FrontendOwnershipGeneratorTest {

    /** The entity package. */
    private static final String PACKAGE_NAME = "com.example.memo";

    /** The entity simple name. */
    private static final String ENTITY_NAME = "Memo";

    /** The owning property. */
    private static final String OWNER = "owner";

    /** The ordinary text property. */
    private static final String TEXT = "text";

    /** The shared-write role. */
    private static final String ADMIN = "ADMIN";

    /** The processor name stamped on the output. */
    private static final String PROCESSOR = "proc.Name";

    /** The text type. */
    private static final TypeName STRING_TYPE = ClassName.get(String.class);

    /** The identifier type. */
    private static final TypeName UUID_TYPE = ClassName.get("java.util", "UUID");

    /** The service-bound data access. */
    private static final String SERVICE = "SERVICE";

    /** The rule constant every owned view declares. */
    private static final String RULE = "new UiOwnership(Set.of(\"ADMIN\"), true)";

    /** The injected viewer source. */
    private static final String VIEWER_SOURCE = "UiViewerSource viewers";

    /** The viewer resolved once per rendering. */
    private static final String VIEWER_RESOLVED = "final UiViewer viewer = viewers.currentViewer()";

    /** A form input for the owner, which must never be rendered. */
    private static final String OWNER_INPUT = "(\"owner\", \"Owner\"";

    /** The htmx request parameter a free-text owner arrived through. */
    private static final String OWNER_PARAMETER = "@RequestParam(\"owner\")";

    /** The Vaadin list view. */
    private static final String LIST_VIEW = "MemoListView";

    /** The Vaadin form view. */
    private static final String FORM_VIEW = "MemoFormView";

    /** The htmx controller. */
    private static final String CONTROLLER = "MemoHtmxController";

    @Test
    void shouldGateVaadinRowsOnTheOwner() {

        final String list = generated(owned(SERVICE), LIST_VIEW);

        assertThat(list).contains(VIEWER_SOURCE)
            .contains(RULE)
            .contains(VIEWER_RESOLVED)
            .contains("enableRowGate(row -> OWNERSHIP.canWrite(viewer, row.getOwner()))");
    }

    @Test
    void shouldNeverRenderTheOwnerAsVaadinInputButCarryItThroughWrites() {

        final String form = generated(owned(SERVICE), FORM_VIEW);

        assertThat(form).doesNotContain(OWNER_INPUT)
            .contains("enableOwnership(viewers.currentViewer(), OWNERSHIP, \"owner\", ")
            .contains(".owner(values.get(\"owner\"))");
    }

    @Test
    void shouldGateHtmxRowsOnTheOwner() {

        final String controller = generated(owned(SERVICE), CONTROLLER);

        assertThat(controller).contains(VIEWER_SOURCE)
            .contains(RULE)
            .contains(VIEWER_RESOLVED)
            .contains("row -> OWNERSHIP.canWrite(viewer, row.getOwner())");
    }

    @Test
    void shouldDecideTheHtmxOwnerFromTheChoiceAndTheStoredRowRatherThanTheRequest() {

        final String controller = generated(owned(SERVICE), CONTROLLER);

        assertThat(controller).doesNotContain(OWNER_PARAMETER)
            .contains("@RequestParam(value = HtmxOwnership.SHARING_PARAM, required = false)")
            .contains("OWNERSHIP.ownerToSubmit(viewers.currentViewer(), UiSharing.fromParameter(sharingChoice), null)")
            .contains("stored = accessor.findById(id)")
            .contains("stored == null ? null : stored.getOwner()")
            .contains(".owner(decidedOwner)");
    }

    @Test
    void shouldOfferTheHtmxSharingChoiceStartingWhereTheRowIs() {

        final String controller = generated(owned(SERVICE), CONTROLLER);

        assertThat(controller).contains("HtmxOwnership.newRowSharing(OWNERSHIP, viewers.currentViewer())")
            .contains("HtmxOwnership.storedRowSharing(OWNERSHIP, viewers.currentViewer(), "
                + "existing == null ? null : existing.getOwner())");
    }

    @Test
    void shouldCarryTheOwnerThroughTheTypedClientToo() {

        final String controller = generated(owned("CLIENT"), CONTROLLER);

        assertThat(controller).contains("row -> OWNERSHIP.canWrite(viewer, row.owner())")
            .contains("stored == null ? null : stored.owner()")
            .contains("decidedOwner)")
            .doesNotContain(OWNER_PARAMETER);
    }

    @Test
    void shouldLeaveAnUnownedEntitysViewsAsTheyWere() {

        final EntityMetadata metadata = metadata(PersistenceFlags.NONE, SERVICE);

        assertThat(generated(metadata, CONTROLLER)).doesNotContain("OWNERSHIP").contains(OWNER_PARAMETER);
        assertThat(generated(metadata, FORM_VIEW)).doesNotContain("enableOwnership").contains(OWNER_INPUT);
        assertThat(generated(metadata, LIST_VIEW)).doesNotContain(VIEWER_SOURCE);
    }

    private static String generated(final EntityMetadata metadata, final String simpleName) {

        final FrontendDirective directive = metadata.adapterPlan().frontendDirective();
        final List<JavaFile> sink = new ArrayList<>();
        new FrontendViewGenerator(metadata, PROCESSOR, directive, Set.of()).appendTo(sink);

        return sink.stream()
            .filter(file -> file.typeSpec.name.equals(simpleName))
            .findFirst()
            .orElseThrow(() -> new AssertionError("no generated " + simpleName))
            .toString();
    }

    private static EntityMetadata owned(final String dataAccess) {

        return metadata(PersistenceFlags.withOwnership(false, false, false,
            new OwnershipConfig(true, OWNER, List.of(ADMIN), true, "", "")), dataAccess);
    }

    private static EntityMetadata metadata(final PersistenceFlags flags, final String dataAccess) {

        final FrontendDirective directive
            = FrontendDirective.of("", dataAccess, List.of("vaadin", "htmx"), false, false);
        final AdapterPlan adapterPlan = new AdapterPlan(Set.of(InputAdapterKind.REST), Set.of(OutputAdapterKind.JPA),
            EnumSet.noneOf(CrudOperation.class), BulkDeliverySemantic.ATOMIC, null, null, null, null, null, directive);
        final List<PropertyDescriptor> properties
            = List.of(new PropertyDescriptor(TEXT, STRING_TYPE, List.of(), false, false, false, null),
                new PropertyDescriptor(OWNER, STRING_TYPE, List.of(), false, false, false, null));

        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY_NAME, ClassName.get(PACKAGE_NAME, ENTITY_NAME),
                ClassName.get(PACKAGE_NAME, ENTITY_NAME + "Entity"))
            .idTypeInfo(UUID_TYPE, UUID_TYPE)
            .propertyCatalog(properties, List.of())
            .api(CrudOperationSet.all(), "memos")
            .persistence("memo", SourceKind.RECORD, flags, new InheritanceInfo("NONE", "dtype", ""),
                PersistenceConfig.EMPTY)
            .adapterPlan(adapterPlan)
            .build();
    }
}
