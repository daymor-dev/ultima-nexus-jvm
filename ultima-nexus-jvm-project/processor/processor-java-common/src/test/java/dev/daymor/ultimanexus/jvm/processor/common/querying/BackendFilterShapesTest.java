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

package dev.daymor.ultimanexus.jvm.processor.common.querying;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import com.squareup.javapoet.ClassName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import dev.daymor.ultimanexus.jvm.annotation.BulkDeliverySemantic;
import dev.daymor.ultimanexus.jvm.annotation.CrudOperation;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.InputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link BackendFilterShapes}, pinning which criteria each backend is offered.
 *
 * <p>
 * A criterion a backend cannot render is not harmless: it is documented, bound, and then answers a 500 naming a
 * column that does not exist. The relational stores resolve a path that starts at one of the entity's relationships
 * by looking the related rows up, and serve nothing that needs a join or a column naming rule.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class BackendFilterShapesTest {

    /** The UUID type every identifier here has. */
    private static final ClassName UUID_TYPE = ClassName.get("java.util", "UUID");

    /** The one operator every property here accepts. */
    private static final Set<String> EQUALS = Set.of("EQ");

    /** A property of the row itself. */
    private static final String TITLE = "title";

    /** A to-one relationship's identifier, held on the row as its foreign key. */
    private static final String ALBUM_ID = "album.id";

    /** A leaf reached through a to-one relationship, resolved by looking the related rows up. */
    private static final String ALBUM_TITLE = "album.title";

    /** An element of a many-to-many collection, which lives in a join table. */
    private static final String TAGS_ID = "tags.id";

    /** A leaf of the inverse side of a relationship. */
    private static final String COMMENTS_TEXT = "comments.text";

    /** A path into an embeddable, which needs a column naming rule. */
    private static final String ADDRESS_CITY = "address.city";

    /** The cardinality of a collection. */
    private static final String TAGS = "tags";

    /** The relationships of the entity. */
    private static final Set<String> RELATIONSHIPS = Set.of("album", TAGS, "comments");

    @ParameterizedTest
    @EnumSource(value = OutputAdapterKind.class, names = {
        "R2DBC", "JDBC", "JOOQ"
    })
    void shouldOfferRelationalStoreEveryPathStartingAtRelationship(final OutputAdapterKind store) {

        final QueryConfig servable = BackendFilterShapes.servableOn(surface(), plan(store), RELATIONSHIPS);

        assertThat(servable.properties()).extracting(QueryableProperty::dottedPath)
            .containsExactly(TITLE, ALBUM_ID, ALBUM_TITLE, TAGS_ID, COMMENTS_TEXT);
    }

    @Test
    void shouldOfferJpaEveryShape() {

        final QueryConfig servable
            = BackendFilterShapes.servableOn(surface(), plan(OutputAdapterKind.JPA), RELATIONSHIPS);

        assertThat(servable.properties()).extracting(QueryableProperty::dottedPath)
            .containsExactly(TITLE, ALBUM_ID, ALBUM_TITLE, TAGS_ID, COMMENTS_TEXT, ADDRESS_CITY, TAGS);
    }

    @Test
    void shouldOfferNoPathStartingAtNameNoServedRelationshipOwns() {

        final QueryConfig servable = BackendFilterShapes.rowLocalOnly(surface(), Set.of());

        assertThat(servable.properties()).extracting(QueryableProperty::dottedPath).containsExactly(TITLE);
    }

    private static QueryConfig surface() {

        final List<QueryableProperty> properties = List.of(
            new QueryableProperty(TITLE, ClassName.get(String.class), false, EQUALS),
            new QueryableProperty(ALBUM_ID, UUID_TYPE, true, EQUALS),
            new QueryableProperty(ALBUM_TITLE, ClassName.get(String.class), true, EQUALS),
            new QueryableProperty(TAGS_ID, UUID_TYPE, false, EQUALS, QueryableProperty.ShapeKind.COLLECTION_ELEMENT),
            new QueryableProperty(COMMENTS_TEXT, ClassName.get(String.class), false, EQUALS,
                QueryableProperty.ShapeKind.INVERSE_RELATION),
            new QueryableProperty(ADDRESS_CITY, ClassName.get(String.class), false, EQUALS,
                QueryableProperty.ShapeKind.COLLECTION_ELEMENT),
            new QueryableProperty(TAGS, ClassName.OBJECT, false, EQUALS,
                QueryableProperty.ShapeKind.COLLECTION_ATTRIBUTE));
        return new QueryConfig("com.example", "Track", properties, List.of(), List.of(), true, false, false, Set.of(),
            Set.of(), false, false, false);
    }

    private static AdapterPlan plan(final OutputAdapterKind store) {

        return new AdapterPlan(EnumSet.of(InputAdapterKind.REST), EnumSet.of(store),
            EnumSet.noneOf(CrudOperation.class), BulkDeliverySemantic.ATOMIC, null, null);
    }
}
