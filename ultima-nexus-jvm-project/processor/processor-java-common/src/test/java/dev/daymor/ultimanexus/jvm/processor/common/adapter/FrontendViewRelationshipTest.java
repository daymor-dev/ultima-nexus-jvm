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
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel.FrontendFieldModel;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for how a declared relationship reaches the frontend view model.
 *
 * <p>
 * A relationship used to be dropped outright, which is why no generated form could offer one: the
 * field never entered the view model, so nothing downstream could render it. These tests pin the
 * field arriving, and arriving with the control its cardinality implies.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FrontendViewRelationshipTest {

    /** The package the fixture entities live in. */
    private static final String PACKAGE_NAME = "com.example.music";

    /** The entity under test. */
    private static final String ENTITY_NAME = "Track";

    /** The to-one target. */
    private static final String ALBUM = "Album";

    /** The to-many target. */
    private static final String TAG = "Tag";

    /** The to-one field's name. */
    private static final String ALBUM_FIELD = "album";

    /** The to-many field's name. */
    private static final String TAGS_FIELD = "tags";

    /** A plain scalar, so the tests can tell a link from a value. */
    private static final String TITLE_FIELD = "title";

    /** The suffix the generated entity type carries. */
    private static final String ENTITY_SUFFIX = "Entity";

    /** The inverse field name on both targets, and the fixture's own route. */
    private static final String TRACKS = "tracks";

    /** The renderer the fixture selects. */
    private static final String COMPOSE_RENDERER = "COMPOSE";

    /** The id type of the fixture entity. */
    private static final TypeName UUID_TYPE = ClassName.get("java.util", "UUID");

    private static PropertyDescriptor scalar() {

        return new PropertyDescriptor(TITLE_FIELD, ClassName.get(String.class), List.of(), false, false, false, null);
    }

    private static PropertyDescriptor toOne() {

        return new PropertyDescriptor(ALBUM_FIELD, ClassName.get(PACKAGE_NAME, ALBUM), List.of(), false, false, false,
            RelationshipDescriptor.simple(RelationshipDescriptor.Type.MANY_TO_ONE,
                ClassName.get(PACKAGE_NAME, ALBUM + ENTITY_SUFFIX), ClassName.get(PACKAGE_NAME, ALBUM), TRACKS));
    }

    private static PropertyDescriptor toMany() {

        final TypeName collection
            = ParameterizedTypeName.get(ClassName.get(Set.class), ClassName.get(PACKAGE_NAME, TAG));

        return new PropertyDescriptor(TAGS_FIELD, collection, List.of(), false, false, false,
            RelationshipDescriptor.simple(RelationshipDescriptor.Type.MANY_TO_MANY,
                ClassName.get(PACKAGE_NAME, TAG + ENTITY_SUFFIX), ClassName.get(PACKAGE_NAME, TAG), TRACKS));
    }

    private static AdapterPlan frontendPlan() {

        return new AdapterPlan(EnumSet.of(InputAdapterKind.REST), EnumSet.of(OutputAdapterKind.JPA),
            EnumSet.noneOf(CrudOperation.class), BulkDeliverySemantic.ATOMIC, null, null, null, null, null,
            FrontendDirective.of(TRACKS, FrontendDirective.CLIENT_ACCESS, List.of(COMPOSE_RENDERER), false, false),
            null, null, null);
    }

    private static FrontendViewModel viewOf(final List<PropertyDescriptor> properties) {

        final EntityMetadata metadata = EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY_NAME, ClassName.get(PACKAGE_NAME, ENTITY_NAME),
                ClassName.get(PACKAGE_NAME, ENTITY_NAME + ENTITY_SUFFIX))
            .idTypeInfo(UUID_TYPE, UUID_TYPE)
            .propertyCatalog(properties, List.of())
            .adapterPlan(frontendPlan())
            .build();

        return FrontendViewModel.of(metadata, Set.of());
    }

    private static FrontendFieldModel fieldNamed(final FrontendViewModel view, final String name) {

        return view.fields().stream().filter(field -> field.name().equals(name)).findFirst().orElseThrow();
    }

    // The regression this whole change exists for: the field used to be absent entirely.
    @Test
    void shouldCarryEveryDeclaredRelationshipIntoTheViewModel() {

        final FrontendViewModel view = viewOf(List.of(scalar(), toOne(), toMany()));

        assertThat(view.fields()).extracting(FrontendFieldModel::name)
            .as("a relationship dropped here can never reach a form, whatever the form generator does")
            .contains(TITLE_FIELD, ALBUM_FIELD, TAGS_FIELD);
    }

    @Test
    void shouldOfferOnePickerForEachRelationshipToOneRecord() {

        final FieldLink link = fieldNamed(viewOf(List.of(toOne())), ALBUM_FIELD).link();

        assertThat(link.toOne()).isTrue();
        assertThat(link.toMany()).isFalse();
        assertThat(link.target()).isEqualTo(ALBUM);
    }

    @Test
    void shouldOfferChipsForEachRelationshipToManyRecords() {

        final FieldLink link = fieldNamed(viewOf(List.of(toMany())), TAGS_FIELD).link();

        assertThat(link.toMany()).isTrue();
        assertThat(link.toOne()).isFalse();
        assertThat(link.target()).isEqualTo(TAG);
    }

    // The target names the CLIENT the control loads its options from, so it has to come from the
    // relationship's own target type. Deriving it from the field name would send `album` looking for
    // an "album" entity and `tags` for a "tags" one, neither of which exists.
    @Test
    void shouldNameTheTargetsPathFromTheTargetTypeRatherThanTheFieldName() {

        final FrontendViewModel view = viewOf(List.of(toOne(), toMany()));

        assertThat(fieldNamed(view, ALBUM_FIELD).link().plural()).isEqualTo("albums");
        assertThat(fieldNamed(view, TAGS_FIELD).link().plural()).isEqualTo(TAGS_FIELD);
    }

    // The request body carries no collection component at all, so a form field for a to-many had nothing
    // to submit to. What shipped was worse than useless: the form held it as a String while its accessor
    // claimed to return Set<Tag>, which does not compile -- it broke the whole client build.
    @Test
    void shouldKeepCollectionLinksOutOfTheEditableFields() {

        final FrontendViewModel view = viewOf(List.of(scalar(), toOne(), toMany()));

        assertThat(view.editableFields()).extracting(FrontendFieldModel::name)
            .as("a to-many is written through the link endpoint, not through the request body")
            .contains(TITLE_FIELD, ALBUM_FIELD)
            .doesNotContain(TAGS_FIELD);
    }

    // Excluded from the form is not excluded from the model: a detail view still shows which tags a
    // track carries. Collapsing the two would delete the chips rather than move where they are written.
    @Test
    void shouldStillDisplayCollectionLinksItCannotEdit() {

        final FrontendViewModel view = viewOf(List.of(toMany()));

        assertThat(fieldNamed(view, TAGS_FIELD).editable()).isFalse();
        assertThat(view.fields()).extracting(FrontendFieldModel::name).contains(TAGS_FIELD);
    }

    @Test
    void shouldLeaveEveryPlainValueUnlinked() {

        final FieldLink link = fieldNamed(viewOf(List.of(scalar())), TITLE_FIELD).link();

        assertThat(link.toOne()).isFalse();
        assertThat(link.toMany()).isFalse();
        assertThat(link).isEqualTo(FieldLink.NONE);
    }
}
