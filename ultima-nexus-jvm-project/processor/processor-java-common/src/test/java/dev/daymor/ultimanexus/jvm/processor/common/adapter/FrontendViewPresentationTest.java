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

package dev.daymor.ultimanexus.jvm.processor.common.adapter;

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
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel.FieldPresentation;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel.FrontendFieldModel;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryConfig;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryableProperty;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

/**
 * Unit tests for how {@code @UiField} and {@code @ListView(filterable)} reach the frontend view model.
 *
 * <p>
 * Every renderer reads these from the model, so a member that does not arrive here is a declaration that does
 * nothing anywhere. The facet cases pair each filter with the parameter behind it: a list control that sends a
 * parameter the server does not bind says the list is filtered when it is not.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FrontendViewPresentationTest {

    /** The package the fixture entities live in. */
    private static final String PACKAGE_NAME = "com.example.music";

    /** The entity under test. */
    private static final String ENTITY_NAME = "Track";

    /** The to-one field. */
    private static final String ALBUM = "album";

    /** The field shown only with an album. */
    private static final String TRACK_NUMBER = "trackNumber";

    /** The to-many field. */
    private static final String TAGS = "tags";

    /** The enum field. */
    private static final String MOOD = "mood";

    /** A plain scalar, which no list filter can offer choices of. */
    private static final String TITLE = "title";

    /** The label naming the chosen album. */
    private static final String POSITION_LABEL = "Position in {0}";

    /** The declared label replacing the derived one. */
    private static final String FEEL = "Feel";

    /** The inverse field name on both targets, and the fixture's own route. */
    private static final String TRACKS = "tracks";

    /** The to-one target's type name. */
    private static final String ALBUM_TYPE = "Album";

    /** The suffix the generated entity type carries. */
    private static final String ENTITY_SUFFIX = "Entity";

    /** The one operator every facet filters with. */
    private static final Set<String> IN = Set.of("IN");

    /** The id type of every fixture entity. */
    private static final TypeName UUID_TYPE = ClassName.get("java.util", "UUID");

    // Only the form has one chosen album to name, so the list column and the detail row keep the plain label.
    @Test
    void shouldKeepLabelNamingTheChosenRowForTheFormAlone() {

        final FrontendFieldModel trackNumber = fieldNamed(viewOf(List.of()), TRACK_NUMBER);

        assertThat(trackNumber.label()).isEqualTo("Track Number");
        assertThat(trackNumber.presentation()).isEqualTo(new FieldPresentation(ALBUM, "", POSITION_LABEL));
    }

    @Test
    void shouldReplaceTheDerivedLabelWhenTheDeclaredOneNamesNoRow() {

        final FrontendFieldModel mood = fieldNamed(viewOf(List.of()), MOOD);

        assertThat(mood.label()).isEqualTo(FEEL);
    }

    @Test
    void shouldCarryTheRelatedPropertyEachRowIsLabelledBy() {

        assertThat(fieldNamed(viewOf(List.of()), ALBUM).presentation().optionLabel()).isEqualTo(TITLE);
    }

    @Test
    void shouldLeaveFieldWithoutUiFieldUnchanged() {

        final FrontendFieldModel title = fieldNamed(viewOf(List.of()), TITLE);

        assertThat(title.label()).isEqualTo("Title");
        assertThat(title.presentation()).isEqualTo(FieldPresentation.NONE);
    }

    @Test
    void shouldOfferEachFilterThroughTheParameterTheBackendServes() {

        final ListFacets.Resolution resolution = ListFacets.resolve(viewOf(List.of(TAGS, ALBUM, MOOD)), surface());

        assertThat(resolution.problems()).isEmpty();
        assertThat(resolution.facets())
            .extracting(facet -> facet.field().name(), ListFacet::kind, ListFacet::parameter, ListFacet::valueType)
            .containsExactly(tuple(TAGS, ListFacet.Kind.TO_MANY, "tagsIdIn", UUID_TYPE),
                tuple(ALBUM, ListFacet.Kind.TO_ONE, "albumIdIn", UUID_TYPE),
                tuple(MOOD, ListFacet.Kind.ENUM, "moodIn", moodType()));
    }

    // Without @Filter(traversable = true) the collection has no element filter, so a chip for it would narrow nothing.
    @Test
    void shouldReportFilterWhoseParameterTheEntityDoesNotServe() {

        final ListFacets.Resolution resolution = ListFacets.resolve(viewOf(List.of(TAGS)), QueryConfig.disabled());

        assertThat(resolution.facets()).isEmpty();
        assertThat(resolution.problems()).singleElement()
            .asString()
            .contains("tags.id")
            .contains("@Filter(traversable = true)");
    }

    @Test
    void shouldReportFilterOnFieldWithNoChoiceOfValues() {

        final ListFacets.Resolution resolution = ListFacets.resolve(viewOf(List.of(TITLE)), surface());

        assertThat(resolution.problems()).singleElement().asString().contains("neither an enum nor a relationship");
    }

    private static QueryConfig surface() {

        final List<QueryableProperty> properties = List.of(
            new QueryableProperty(TAGS + ".id", UUID_TYPE, false, IN, QueryableProperty.ShapeKind.COLLECTION_ELEMENT),
            new QueryableProperty(ALBUM + ".id", UUID_TYPE, true, IN),
            new QueryableProperty(MOOD, moodType(), true, IN),
            new QueryableProperty(TITLE, ClassName.get(String.class), false, Set.of("EQ")));
        return new QueryConfig(PACKAGE_NAME, ENTITY_NAME, properties, List.of(), List.of(), true, false, false,
            Set.of(), Set.of(), false, false, false);
    }

    private static ClassName moodType() {

        return ClassName.get(PACKAGE_NAME, "Mood");
    }

    private static FrontendViewModel viewOf(final List<String> filterable) {

        final FrontendDirective directive
            = FrontendDirective.of(TRACKS, FrontendDirective.CLIENT_ACCESS, List.of("COMPOSE"), false, false)
                .withShape(FrontendViewShape.of(List.of(), List.of(), filterable, 0, List.of()))
                .withFields(Map.of(TRACK_NUMBER, new UiFieldDeclaration(POSITION_LABEL, ALBUM, ""), ALBUM,
                    new UiFieldDeclaration("", "", TITLE), MOOD, new UiFieldDeclaration(FEEL, "", "")));
        final AdapterPlan plan = new AdapterPlan(EnumSet.of(InputAdapterKind.REST), EnumSet.of(OutputAdapterKind.JPA),
            EnumSet.noneOf(CrudOperation.class), BulkDeliverySemantic.ATOMIC, null, null, null, null, null, directive,
            null, null, null);
        final EntityMetadata metadata = EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY_NAME, ClassName.get(PACKAGE_NAME, ENTITY_NAME),
                ClassName.get(PACKAGE_NAME, ENTITY_NAME + ENTITY_SUFFIX))
            .idTypeInfo(UUID_TYPE, UUID_TYPE)
            .propertyCatalog(
                List.of(titleProperty(), albumProperty(), trackNumberProperty(), tagsProperty(), moodProperty()),
                List.of())
            .adapterPlan(plan)
            .build();

        return FrontendViewModel.of(metadata, Set.of());
    }

    private static FrontendFieldModel fieldNamed(final FrontendViewModel view, final String name) {

        return view.fields().stream().filter(field -> field.name().equals(name)).findFirst().orElseThrow();
    }

    private static PropertyDescriptor titleProperty() {

        return new PropertyDescriptor(TITLE, ClassName.get(String.class), List.of(), false, false, false, null);
    }

    private static PropertyDescriptor albumProperty() {

        return new PropertyDescriptor(ALBUM, ClassName.get(PACKAGE_NAME, ALBUM_TYPE), List.of(), false, false, false,
            RelationshipDescriptor.simple(RelationshipDescriptor.Type.MANY_TO_ONE,
                ClassName.get(PACKAGE_NAME, ALBUM_TYPE + ENTITY_SUFFIX), ClassName.get(PACKAGE_NAME, ALBUM_TYPE),
                TRACKS));
    }

    private static PropertyDescriptor trackNumberProperty() {

        return new PropertyDescriptor(TRACK_NUMBER, ClassName.get(Integer.class), List.of(), false, false, false, null);
    }

    private static PropertyDescriptor tagsProperty() {

        return new PropertyDescriptor(TAGS,
            ParameterizedTypeName.get(ClassName.get(Set.class), ClassName.get(PACKAGE_NAME, "Tag")), List.of(), false,
            false, false, RelationshipDescriptor.simple(RelationshipDescriptor.Type.MANY_TO_MANY,
                ClassName.get(PACKAGE_NAME, "Tag" + ENTITY_SUFFIX), ClassName.get(PACKAGE_NAME, "Tag"), TRACKS));
    }

    private static PropertyDescriptor moodProperty() {

        return new PropertyDescriptor(MOOD, moodType(), List.of(), true, false, false, null);
    }
}
