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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test.functional;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.InverseReads;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipCodegen;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipKind;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipMapping;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipPersistence;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.querying.PropertyOperatorCategoriser;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryConfig;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryableProperty;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.ControllerSurfaceFlags;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.SpringTestClassNames;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies that the inverse-link listing suite follows the owner's page shape
 * instead of requiring the plain one.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class SubResourceAccessMethodsInverseLinkTest {

    /** The package the probe entities live in. */
    private static final String PACKAGE = "com.example";

    /** The owner's simple name. */
    private static final String SIMPLE_NAME = "Book";

    /** The generated FT's simple name. */
    private static final String FT_NAME = "BookFT";

    /** The owner's title field. */
    private static final String TITLE = "title";

    /** The link target's source type. */
    private static final ClassName GENRE = ClassName.get(PACKAGE, "Genre");

    /** The inverse side's collection of owners. */
    private static final String BOOKS = "books";

    @Test
    @DisplayName("Should list the owners of a HAL entity without a page-total hook")
    void shouldMixInListingWithoutTotalHookWhenOwnerIsHypermedia() {

        // Arrange
        final TypeSpec.Builder test = TypeSpec.classBuilder(FT_NAME);
        final ControllerSurfaceFlags flags = flags(true, false);

        // Act
        SubResourceAccessMethods.addInverseLink(test, metadata(), flags, queryConfig());

        // Assert
        assertThat(SubResourceAccessMethods.interfaces(metadata(), flags, queryConfig()))
            .contains(SpringTestClassNames.FT_INVERSE_LINK_LIST_TEST);
        assertThat(test.build().methodSpecs).extracting(method -> method.name)
            .doesNotContain(FtOverrideMethods.STORED_COUNT_PATH_HOOK);
    }

    @Test
    @DisplayName("Should leave the listing out when the owner answers a cursor page")
    void shouldOmitListingWhenOwnerPagesByCursor() {

        // Arrange
        final ControllerSurfaceFlags flags = flags(false, true);

        // Act
        final List<ClassName> suites = SubResourceAccessMethods.interfaces(metadata(), flags, queryConfig());

        // Assert
        assertThat(suites).doesNotContain(SpringTestClassNames.FT_INVERSE_LINK_LIST_TEST);
    }

    private static QueryConfig queryConfig() {

        return QueryConfig.of(PACKAGE, SIMPLE_NAME, List.of(
            new QueryableProperty(TITLE, ClassName.get(String.class), false, Set.of(PropertyOperatorCategoriser.EQ))));
    }

    private static EntityMetadata metadata() {

        final TypeName idType = TypeName.get(UUID.class);
        final ClassName book = ClassName.get(PACKAGE, SIMPLE_NAME);
        final RelationshipDescriptor genres = new RelationshipDescriptor(
            new RelationshipKind(RelationshipDescriptor.Type.MANY_TO_MANY, ClassName.get(PACKAGE, "GenreEntity"), GENRE)
                .withInverseReads(new InverseReads(BOOKS, true, true)),
            new RelationshipMapping(false, "", BOOKS, false), new RelationshipPersistence(false, List.of(), "", true),
            new RelationshipCodegen(true, true, false, true, false, false, false));

        return EntityMetadata.builder()
            .naming(PACKAGE, SIMPLE_NAME, book, book)
            .idTypeInfo(idType, idType)
            .propertyCatalog(List.of(
                new PropertyDescriptor(TITLE, ClassName.get(String.class), List.of(), false, false, false, null),
                new PropertyDescriptor("genres", GENRE, List.of(), false, false, false, genres)), List.of())
            .api(CrudOperationSet.all(), "/books")
            .persistence("book", SourceKind.RECORD, PersistenceFlags.NONE, InheritanceInfo.NONE,
                PersistenceConfig.EMPTY)
            .build();
    }

    private static ControllerSurfaceFlags flags(final boolean hateoas, final boolean cursor) {

        return new ControllerSurfaceFlags(new ControllerSurfaceFlags.Reads(true, false, true, cursor),
            new ControllerSurfaceFlags.Queries(true, true, false, false, true),
            new ControllerSurfaceFlags.Writes(true, false, false, false, false), ControllerSurfaceFlags.Bulk.NONE,
            ControllerSurfaceFlags.Contract.NONE,
            new ControllerSurfaceFlags.Behaviour(false, false, hateoas, false, false),
            ControllerSurfaceFlags.Classpath.NONE);
    }
}
