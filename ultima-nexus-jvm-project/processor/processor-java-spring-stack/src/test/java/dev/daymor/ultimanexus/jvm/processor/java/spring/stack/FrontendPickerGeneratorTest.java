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
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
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
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendDirective;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.InputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.UiFieldDeclaration;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests that the generated Vaadin form and htmx controller let the viewer choose a to-one relationship: the form
 * offers the related rows, submits the chosen row's identifier, and the write assembly turns it back into the row
 * through an accessor that reads only what the related entity's service or client lets the caller read.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FrontendPickerGeneratorTest {

    /** The entity package. */
    private static final String PACKAGE_NAME = "com.example.desk";

    /** The relationship's field name. */
    private static final String TEAM_FIELD = "team";

    /** The method reference a form reads the relationship's choices through, closing the field declaration. */
    private static final String TEAM_OPTIONS = "pickers::teamOptions)";

    /** The start of the form field declaring a picker the entity does not require. */
    private static final String OPTIONAL_PICKER = "picker(\"team\", \"Team\", true, false, TicketEntity::getTeam";

    /** The suffix of a generated entity type. */
    private static final String ENTITY_SUFFIX = "Entity";

    /** The entity's REST path. */
    private static final String REST_PATH = "tickets";

    /** The entity simple name. */
    private static final String ENTITY_NAME = "Ticket";

    /** The related entity's simple name. */
    private static final String TEAM = "Team";

    /** The service-bound data access. */
    private static final String SERVICE = "SERVICE";

    /** The client-bound data access. */
    private static final String CLIENT = "CLIENT";

    /** The Vaadin form view. */
    private static final String FORM_VIEW = "TicketFormView";

    /** The htmx controller. */
    private static final String CONTROLLER = "TicketHtmxController";

    /** The data accessor the list and the form read rows through. */
    private static final String DATA_ACCESSOR = "TicketFrontendDataAccessor";

    /** The generated accessor. */
    private static final String ACCESSOR = "TicketFrontendPickerAccessor";

    /** The identifier type. */
    private static final ClassName UUID_TYPE = ClassName.get(UUID.class);

    @Test
    void shouldOfferVaadinFormPickerAndAssembleRowFromAccessor() {

        final String form = generated(SERVICE, FORM_VIEW).toString();

        assertThat(form).contains("final TicketFrontendPickerAccessor pickers")
            .contains("FrontendFormField.<TicketEntity>picker(\"team\", \"Team\", true, true, TicketEntity::getTeam, "
                + TEAM_OPTIONS)
            .contains(".team(pickers.team(values.get(\"team\")))")
            .contains("assemble(values, pickers)")
            .contains("assembleForUpdate(id, values, pickers)");
    }

    @Test
    void shouldOfferHtmxFormPickerAndAcceptNoChoice() {

        final String controller = generated(SERVICE, CONTROLLER).toString();

        assertThat(controller).contains("private final TicketFrontendPickerAccessor pickers;")
            .contains(
                "HtmxField.<TicketEntity>picker(\"team\", \"Team\", true, true, TicketEntity::getTeam, " + TEAM_OPTIONS)
            .contains(".team(pickers.team(team))");
        final ParameterSpec team = controllerCreate().parameters.stream()
            .filter(parameter -> TEAM_FIELD.equals(parameter.name))
            .findFirst()
            .orElseThrow();
        assertThat(team.annotations).extracting(AnnotationSpec::toString)
            .contains("@org.springframework.web.bind.annotation.RequestParam(value = \"team\", required = false)",
                "@" + ProcessorClassNames.NULLABLE.canonicalName());
    }

    @Test
    void shouldReadTheChoicesThroughTheRelatedServiceLabelledByTheNamedProperty() {

        final String accessor = generated(SERVICE, ACCESSOR).toString();

        assertThat(accessor).contains("private final TeamService teamRows;")
            .contains("public TicketFrontendPickerAccessor(final TeamService teamRows)")
            .contains("FrontendOptions.of(teamRows.findAll(), \"name\")")
            .contains("public TeamEntity team(@Nullable final String id)")
            .contains("FrontendPicker.required(FrontendPicker.chosen(teamRows.findAll(), id, \"team\"), \"team\")");
    }

    @Test
    void shouldReadTheChoicesThroughTheRelatedClientWhenTheViewsAreClientBound() {

        final String accessor = generated(CLIENT, ACCESSOR).toString();

        assertThat(accessor).contains("public TicketFrontendPickerAccessor(final ClientTransport transport)")
            .contains("this.teamRows = new TeamClient(transport)")
            .contains("FrontendOptions.of(teamRows.findAll(TeamFilterRequest.empty(), null, null, null).content(), "
                + "\"name\")")
            .contains("FrontendPicker.required(FrontendPicker.referenceTo(Team.class, "
                + "teamRows.findAll(TeamFilterRequest.empty(), null, null, null).content(), id, \"team\"), \"team\")");
    }

    @Test
    void shouldGenerateNoAccessorForEntityWithoutRelationshipToChoose() {

        final List<JavaFile> files = generate(SERVICE, false);

        assertThat(files).extracting(file -> file.typeSpec.name).doesNotContain(ACCESSOR);
        assertThat(
            files.stream().filter(file -> FORM_VIEW.equals(file.typeSpec.name)).findFirst().orElseThrow().toString())
            .doesNotContain("pickers");
    }

    // A row is rendered after the service returned it, so the related row it shows has to come with it: left lazy,
    // reading its label fails outside the transaction that read the page.
    @Test
    void shouldFetchTheRelatedRowsWithTheListedRows() {

        final String accessor = generated(SERVICE, DATA_ACCESSOR).toString();

        assertThat(accessor).contains("delegate.findAll(FilterRequest.empty(), new FindAllQuery<>(")
            .contains("FetchPlan.of(\"team\")");
    }

    @Test
    void shouldListAnEntityWithoutRelationshipsWithTheServicesPlainRead() {

        final String accessor = generate(SERVICE, false).stream()
            .filter(file -> DATA_ACCESSOR.equals(file.typeSpec.name))
            .findFirst()
            .orElseThrow()
            .toString();

        assertThat(accessor).contains("return delegate.findAll();").doesNotContain("FetchPlan");
    }

    @Test
    void shouldAcceptNoChoiceForNullableRelationship() {

        final String accessor = sourceOf(generate(SERVICE, true, true), ACCESSOR);

        assertThat(accessor).contains("@Nullable\n    public TeamEntity team(@Nullable final String id)")
            .contains("return FrontendPicker.chosen(teamRows.findAll(), id, \"team\")")
            .doesNotContain("FrontendPicker.required");
    }

    @Test
    void shouldNotAskForChoiceOnEitherFormWhenTheRelationshipIsNullable() {

        final List<JavaFile> files = generate(SERVICE, true, true);

        assertThat(sourceOf(files, FORM_VIEW)).contains(OPTIONAL_PICKER);
        assertThat(sourceOf(files, CONTROLLER)).contains(OPTIONAL_PICKER);
    }

    private static String sourceOf(final List<JavaFile> files, final String simpleName) {

        return files.stream()
            .filter(file -> file.typeSpec.name.equals(simpleName))
            .findFirst()
            .orElseThrow()
            .toString();
    }

    private static MethodSpec controllerCreate() {

        return generated(SERVICE, CONTROLLER).typeSpec.methodSpecs.stream()
            .filter(method -> "create".equals(method.name))
            .findFirst()
            .orElseThrow();
    }

    private static JavaFile generated(final String dataAccess, final String simpleName) {

        return generate(dataAccess, true).stream()
            .filter(file -> file.typeSpec.name.equals(simpleName))
            .findFirst()
            .orElseThrow(() -> new AssertionError("no generated " + simpleName));
    }

    private static List<JavaFile> generate(final String dataAccess, final boolean withTeam) {

        return generate(dataAccess, withTeam, false);
    }

    private static List<JavaFile> generate(final String dataAccess, final boolean withTeam, final boolean nullable) {

        final EntityMetadata metadata = metadata(dataAccess, withTeam, nullable);
        final List<JavaFile> sink = new ArrayList<>();
        new FrontendViewGenerator(metadata, "proc.Name", metadata.adapterPlan().frontendDirective(), Set.of())
            .appendTo(sink);
        return sink;
    }

    private static EntityMetadata metadata(final String dataAccess, final boolean withTeam, final boolean nullable) {

        final FrontendDirective directive
            = FrontendDirective.of("", dataAccess, List.of("vaadin", "htmx"), false, false)
                .withFields(Map.of(TEAM_FIELD, new UiFieldDeclaration("", "", "name")));
        final AdapterPlan adapterPlan = new AdapterPlan(Set.of(InputAdapterKind.REST), Set.of(OutputAdapterKind.JPA),
            EnumSet.noneOf(CrudOperation.class), BulkDeliverySemantic.ATOMIC, null, null, null, null, null, directive);
        final List<PropertyDescriptor> properties = new ArrayList<>();
        properties
            .add(new PropertyDescriptor("title", ClassName.get(String.class), List.of(), false, false, false, null));

        if (withTeam) {

            final List<AnnotationSpec> annotations = new ArrayList<>();

            if (nullable) {

                annotations.add(AnnotationSpec.builder(ProcessorClassNames.NULLABLE).build());
            }
            properties.add(new PropertyDescriptor(TEAM_FIELD, ClassName.get(PACKAGE_NAME, TEAM), annotations, false,
                false, false, RelationshipDescriptor.simple(RelationshipDescriptor.Type.MANY_TO_ONE,
                    ClassName.get(PACKAGE_NAME, TEAM + ENTITY_SUFFIX), ClassName.get(PACKAGE_NAME, TEAM), REST_PATH)));
        }
        final TypeName id = UUID_TYPE;

        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY_NAME, ClassName.get(PACKAGE_NAME, ENTITY_NAME),
                ClassName.get(PACKAGE_NAME, ENTITY_NAME + ENTITY_SUFFIX))
            .idTypeInfo(id, id)
            .propertyCatalog(properties, List.of())
            .api(CrudOperationSet.all(), REST_PATH)
            .persistence("ticket", SourceKind.RECORD, PersistenceFlags.NONE, new InheritanceInfo("NONE", "dtype", ""),
                PersistenceConfig.EMPTY)
            .adapterPlan(adapterPlan)
            .build();
    }
}
