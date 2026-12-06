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

import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.BulkDeliverySemantic;
import dev.daymor.ultimanexus.jvm.annotation.CrudOperation;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendDirective;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewShape;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.InputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.UiFieldDeclaration;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryConfig;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryableProperty;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceProperty;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link FrontendViewShapeValidator}'s checks on {@code @UiField}, list filters and the web forms'
 * relationships.
 *
 * <p>
 * Each check stops a declaration that would otherwise generate something that compiles and misbehaves — a field
 * hidden behind a relationship the form can never choose, a filter chip that narrows nothing — or that fails inside
 * generated code the author never wrote.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FrontendViewShapeValidatorTest {

    /** The package of the fixture entity. */
    private static final String PACKAGE_NAME = "com.example.music";

    /** The fixture entity. */
    private static final String ENTITY_NAME = "Track";

    /** The to-one field. */
    private static final String ALBUM = "album";

    /** A plain scalar field. */
    private static final String TITLE = "title";

    /** The to-one target's type name. */
    private static final String ALBUM_TYPE = "Album";

    /** The suffix the generated entity type carries. */
    private static final String ENTITY_SUFFIX = "Entity";

    /** The fixture's route, and the inverse field on its target. */
    private static final String TRACKS = "tracks";

    /** The {@code @UiField} member naming the relationship a field is shown with. */
    private static final String SHOWN_WITH = "shownWith";

    /** The {@code @UiField} member naming the related property a row is labelled by. */
    private static final String OPTION_LABEL = "optionLabel";

    /** The field shown with the album. */
    private static final String TRACK_NUMBER = "trackNumber";

    /** A field wrongly shown with a scalar. */
    private static final String SUBTITLE = "subtitle";

    /** The to-many field. */
    private static final String TAGS = "tags";

    /** The related entity's naming property. */
    private static final String NAME = "name";

    /** The renderer whose form picks a related row from a list. */
    private static final String COMPOSE = "compose";

    /** The renderer whose form chooses a related row from the entity's own client. */
    private static final String HTMX = "htmx";

    /** The type of a text property. */
    private static final String STRING = "java.lang.String";

    /** The id type of the fixture entity. */
    private static final TypeName UUID_TYPE = ClassName.get("java.util", "UUID");

    @Test
    void shouldAcceptFieldShownWithToOneRelationship() {

        final FakeSourceEnvironment environment = environment();

        validate(List.of(albumProperty(), scalar(TRACK_NUMBER)), Map.of(TRACK_NUMBER, uiField(SHOWN_WITH, ALBUM)),
            COMPOSE, List.of(), environment);

        assertThat(environment.recorded().errors()).isEmpty();
    }

    @Test
    void shouldRefuseFieldShownWithFieldThatIsNotToOneRelationship() {

        final FakeSourceEnvironment environment = environment();

        validate(List.of(scalar(TITLE), scalar(SUBTITLE)), Map.of(SUBTITLE, uiField(SHOWN_WITH, TITLE)), COMPOSE,
            List.of(), environment);

        assertThat(environment.recorded().errors()).singleElement()
            .asString()
            .contains("Track.subtitle")
            .contains("not a to-one relationship");
    }

    @Test
    void shouldRefuseChosenRowPlaceholderWithoutShownWith() {

        final FakeSourceEnvironment environment = environment();

        validate(List.of(scalar(TITLE)), Map.of(TITLE, uiField("label", "Title of {0}")), COMPOSE, List.of(),
            environment);

        assertThat(environment.recorded().errors()).singleElement().asString().contains("{0}");
    }

    @Test
    void shouldRefuseOptionLabelOnFieldThatIsNotRelationship() {

        final FakeSourceEnvironment environment = environment();

        validate(List.of(scalar(TITLE)), Map.of(TITLE, uiField(OPTION_LABEL, NAME)), COMPOSE, List.of(), environment);

        assertThat(environment.recorded().errors()).singleElement().asString().contains(OPTION_LABEL);
    }

    // The web forms choose the related row from the rows the related entity's client reads: with no client the
    // generated form would not compile.
    @Test
    void shouldRefuseEditableRelationshipOnWebFormWhoseRelatedEntityCannotBeRead() {

        final FakeSourceEnvironment environment = albumEnvironment(false);

        validate(List.of(albumProperty()), Map.of(), "vaadin", List.of(), environment);

        assertThat(environment.recorded().errors()).singleElement()
            .asString()
            .contains("\"album\"")
            .contains("@GenerateClient to Album")
            .contains("@DtoField(readOnly = true)");
    }

    @Test
    void shouldAcceptEditableRelationshipOnWebFormWhoseRelatedEntityCanBeRead() {

        final FakeSourceEnvironment environment = albumEnvironment(true);

        validate(List.of(albumProperty()), Map.of(ALBUM, uiField(OPTION_LABEL, TITLE)), HTMX, List.of(), environment);

        assertThat(environment.recorded().errors()).isEmpty();
    }

    @Test
    void shouldRefuseRelationshipLabelThatTheRelatedEntityDoesNotDeclareOnWebForm() {

        final FakeSourceEnvironment environment = albumEnvironment(true);

        validate(List.of(albumProperty()), Map.of(ALBUM, uiField(OPTION_LABEL, NAME)), HTMX, List.of(), environment);

        assertThat(environment.recorded().errors()).singleElement()
            .asString()
            .contains("\"" + NAME + "\"")
            .contains("Album does not declare");
    }

    @Test
    void shouldLeaveEditableRelationshipOnComposeFormToTheComposePicker() {

        final FakeSourceEnvironment environment = environment();

        validate(List.of(albumProperty()), Map.of(), COMPOSE, List.of(), environment);

        assertThat(environment.recorded().errors()).isEmpty();
    }

    @Test
    void shouldReportListFilterWhoseParameterTheEntityDoesNotServe() {

        final FakeSourceEnvironment environment = environment();

        validate(List.of(albumProperty()), Map.of(), COMPOSE, List.of(ALBUM), environment);

        assertThat(environment.recorded().errors()).singleElement()
            .asString()
            .contains("album.id")
            .contains("Add @Filter to album");
    }

    // A web list reads a relationship's choices through the related entity's client here, and labels them with a
    // property of it: an entity generating no client, or lacking the property, would fail at the first rendered list.
    @Test
    void shouldRefuseWebFilterWhoseRelatedEntityCannotBeReadOrLabelled() {

        final FakeSourceEnvironment environment = FakeSourceEnvironment.builder()
            .withType(FakeSourceType.of(PACKAGE_NAME + '.' + ENTITY_NAME, SourceShape.RECORD, List.of(), List.of()))
            .withType(FakeSourceType.withProperties(PACKAGE_NAME + ".Tag", SourceShape.RECORD,
                List.of(FakeSourceProperty.of(NAME, STRING)), List.of()))
            .build();
        final QueryConfig servable = new QueryConfig(PACKAGE_NAME, ENTITY_NAME,
            List.of(new QueryableProperty(TAGS + ".id", UUID_TYPE, false, Set.of("IN"),
                QueryableProperty.ShapeKind.COLLECTION_ELEMENT)),
            List.of(), List.of(), true, false, false, Set.of(), Set.of(), false, false, false);

        validate(List.of(tagsProperty()), Map.of(TAGS, uiField(OPTION_LABEL, TITLE)), HTMX, List.of(TAGS), servable,
            environment);

        assertThat(environment.recorded().errors()).hasSize(2)
            .anySatisfy(error -> assertThat(error).contains("@GenerateClient to Tag"))
            .anySatisfy(error -> assertThat(error).contains("\"" + TITLE + "\"").contains("Tag does not declare"));
    }

    private static void validate(
        final List<PropertyDescriptor> properties, final Map<String, UiFieldDeclaration> declarations,
        final String renderer, final List<String> filterable, final FakeSourceEnvironment environment) {

        validate(properties, declarations, renderer, filterable, QueryConfig.disabled(), environment);
    }

    private static void validate(
        final List<PropertyDescriptor> properties, final Map<String, UiFieldDeclaration> declarations,
        final String renderer, final List<String> filterable, final QueryConfig servable,
        final FakeSourceEnvironment environment) {

        final FrontendDirective directive
            = FrontendDirective.of(TRACKS, FrontendDirective.CLIENT_ACCESS, List.of(renderer), false, false)
                .withShape(FrontendViewShape.of(List.of(), List.of(), filterable, 0, List.of()))
                .withFields(declarations);
        final AdapterPlan plan = new AdapterPlan(EnumSet.of(InputAdapterKind.REST), EnumSet.of(OutputAdapterKind.JPA),
            EnumSet.noneOf(CrudOperation.class), BulkDeliverySemantic.ATOMIC, null, null, null, null, null, directive,
            null, null, null);
        final EntityMetadata metadata = EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY_NAME, ClassName.get(PACKAGE_NAME, ENTITY_NAME),
                ClassName.get(PACKAGE_NAME, ENTITY_NAME + ENTITY_SUFFIX))
            .idTypeInfo(UUID_TYPE, UUID_TYPE)
            .propertyCatalog(properties, List.of())
            .adapterPlan(plan)
            .build();

        FrontendViewShapeValidator.validate(metadata, FrontendViewModel.of(metadata, Set.of()), servable, environment);
    }

    // The related entity as the fixture's client-bound views see it: with or without a typed client to read it through.
    private static FakeSourceEnvironment albumEnvironment(final boolean generatesClient) {

        final FakeSourceType album = FakeSourceType.withProperties(PACKAGE_NAME + '.' + ALBUM_TYPE, SourceShape.RECORD,
            List.of(FakeSourceProperty.of(TITLE, STRING)), List.of());

        return FakeSourceEnvironment.builder()
            .withType(FakeSourceType.of(PACKAGE_NAME + '.' + ENTITY_NAME, SourceShape.RECORD, List.of(), List.of()))
            .withType(withClientIf(album.withAnnotation(FakeSourceAnnotation.of("lombok.Builder")), generatesClient))
            .build();
    }

    private static FakeSourceType withClientIf(final FakeSourceType type, final boolean generatesClient) {

        if (generatesClient) {

            return type.withAnnotation(FakeSourceAnnotation.of("dev.daymor.ultimanexus.jvm.annotation.GenerateClient"));
        }
        return type;
    }

    private static FakeSourceEnvironment environment() {

        return FakeSourceEnvironment.builder()
            .withType(FakeSourceType.of(PACKAGE_NAME + '.' + ENTITY_NAME, SourceShape.RECORD, List.of(), List.of()))
            .build();
    }

    private static UiFieldDeclaration uiField(final String member, final String value) {

        return switch (member) {

            case SHOWN_WITH -> new UiFieldDeclaration("", value, "");
            case OPTION_LABEL -> new UiFieldDeclaration("", "", value);
            default -> new UiFieldDeclaration(value, "", "");
        };
    }

    private static PropertyDescriptor scalar(final String name) {

        return new PropertyDescriptor(name, ClassName.get(Integer.class), List.of(), false, false, false, null);
    }

    private static PropertyDescriptor tagsProperty() {

        return new PropertyDescriptor(TAGS,
            ParameterizedTypeName.get(ClassName.get(Set.class), ClassName.get(PACKAGE_NAME, "Tag")), List.of(), false,
            false, false, RelationshipDescriptor.simple(RelationshipDescriptor.Type.MANY_TO_MANY,
                ClassName.get(PACKAGE_NAME, "TagEntity"), ClassName.get(PACKAGE_NAME, "Tag"), TRACKS));
    }

    private static PropertyDescriptor albumProperty() {

        return new PropertyDescriptor(ALBUM, ClassName.get(PACKAGE_NAME, ALBUM_TYPE), List.of(), false, false, false,
            RelationshipDescriptor.simple(RelationshipDescriptor.Type.MANY_TO_ONE,
                ClassName.get(PACKAGE_NAME, ALBUM_TYPE + ENTITY_SUFFIX), ClassName.get(PACKAGE_NAME, ALBUM_TYPE),
                TRACKS));
    }
}
