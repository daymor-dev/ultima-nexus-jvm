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

import com.squareup.javapoet.ClassName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.InverseReads;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.QuerySurfaces;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipCodegen;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipKind;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipMapping;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipPersistence;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.SubResourceEndpoints;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.InputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies the controllers serving a read declared on the inverse side of an
 * association, and the notes reported when this side cannot serve one.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class InverseReadControllersTest {

    /** The package every fixture type lives in. */
    private static final String PACKAGE = "com.example";

    /** The endpoints every read-side scenario asks for. */
    private static final SubResourceEndpoints READS = new SubResourceEndpoints(true, true, false);

    /** The processor named on every generated type. */
    private static final String PROCESSOR = "proc";

    /** The parent collection's path. */
    private static final String ALBUMS_PATH = "/albums";

    /** The to-one field naming the album a track belongs to. */
    private static final String ALBUM_FIELD = "album";

    /** The child entity's simple name. */
    private static final String TRACK_NAME = "Track";

    /** The typed filter both endpoints of the related-row list bind. */
    private static final String FILTER_PARAMETER = "@ModelAttribute final TrackFilterRequest filter";

    /** The path parameter naming the album a track belongs to. */
    private static final String ALBUM_ID = "albumId";

    @Test
    void shouldServeTheParentsCollectionThroughTheChildsOwnPagedRead() {

        final String code = new ReactiveSubResourceControllerGenerator(track(OutputAdapterKind.R2DBC), toAlbum(),
            ALBUMS_PATH, PROCESSOR, READS).generate().toString();

        // The same paged envelope, total and response record GET /tracks answers with — not a bare list.
        assertThat(code).contains("@RequestMapping(\"/albums/{albumId}/tracks\")")
            .contains("service.findAllPage(filter, query)")
            .contains("FilterCriterion.of(\"album_id\", Operator.EQ, " + ALBUM_ID + ')')
            .contains("service.countMatching(filter)")
            .doesNotContain("@PostMapping");
    }

    @Test
    void shouldCreateUnderTheParentOnlyWhenSubResourceAskedForIt() {

        final String code = new ReactiveSubResourceControllerGenerator(track(OutputAdapterKind.R2DBC), toAlbum(),
            ALBUMS_PATH, PROCESSOR, new SubResourceEndpoints(false, false, true)).generate().toString();

        // The parent comes from the path, set on the mapped entity by id.
        assertThat(code).contains("@PostMapping(")
            .contains("consumes = MediaType.APPLICATION_JSON_VALUE")
            .contains(".album(AlbumEntity.builder().id(" + ALBUM_ID + ").build())")
            .contains("status(HttpStatus.CREATED)");
    }

    @Test
    void shouldCorrelateTheOwnersThroughTheJoinTableOnStoreWithoutJoins() {

        final String code = new InverseLinkControllerGenerator(track(OutputAdapterKind.R2DBC), toTags(),
            ClassName.get(PACKAGE, "TrackTagService"), PROCESSOR, READS).generate().toString();

        assertThat(code).contains("@RequestMapping(\"/tags/{tagId}/tracks\")")
            .contains("links.ownerIdsLinkedTo(tagId)")
            .as("the caller's own filter narrows the correlated owners instead of being dropped")
            .contains(FILTER_PARAMETER)
            .contains("filter.toFilterRequest().and(linkedTo(ids))")
            .contains("FilterCriterion.in(\"id\", Operator.IN, new ArrayList<>(ids))")
            .as("a target linked to nothing answers the empty page rather than IN ()")
            .contains("FilterCriterion.of(\"id\", Operator.IS_NULL)");
    }

    @Test
    void shouldWalkTheAssociationInItsOwnCriteriaOnJpa() {

        final String code
            = new InverseLinkControllerGenerator(track(OutputAdapterKind.JPA), toTags(), null, PROCESSOR, READS)
                .generate()
                .toString();

        assertThat(code).contains("FilterCriterion.of(\"tags.id\", Operator.EQ, tagId)")
            .contains(FILTER_PARAMETER)
            .contains("owners.findAllFiltered(filter.toFilterRequest().and(linkedTo(tagId)), query)")
            .contains("owners.countFiltered(filter.toFilterRequest().and(linkedTo(tagId)))")
            .doesNotContain("ownerIdsLinkedTo");
    }

    @Test
    void shouldNoteFindThisSideCannotServe() {

        final List<String> notes = new ArrayList<>();

        new UnservedReads(track(OutputAdapterKind.R2DBC), new QuerySurfaces(false, true), notes::add)
            .checkFind("Album.tracks", ALBUM_FIELD, true);

        assertThat(notes).singleElement()
            .satisfies(note -> assertThat(note).contains("Album.tracks declares FIND")
                .contains("@Queryable(filterable = true)"));
    }

    private static RelationshipDescriptor toAlbum() {

        return relationship(RelationshipDescriptor.Type.MANY_TO_ONE, "Album", ALBUM_FIELD);
    }

    private static RelationshipDescriptor toTags() {

        return relationship(RelationshipDescriptor.Type.MANY_TO_MANY, "Tag", "tags");
    }

    private static RelationshipDescriptor relationship(
        final RelationshipDescriptor.Type type, final String target, final String field) {

        return new RelationshipDescriptor(
            new RelationshipKind(type, ClassName.get(PACKAGE, target + "Entity"), ClassName.get(PACKAGE, target))
                .withInverseReads(new InverseReads("tracks", true, true)),
            new RelationshipMapping(false, "", field, false), new RelationshipPersistence(false, List.of(), "", false),
            RelationshipCodegen.NONE);
    }

    private static EntityMetadata track(final OutputAdapterKind store) {

        final ClassName uuid = ClassName.get("java.util", "UUID");
        final InputAdapterKind input;

        if (store == OutputAdapterKind.R2DBC) {

            input = InputAdapterKind.REACTIVE_REST;
        } else {

            input = InputAdapterKind.REST;
        }
        return EntityMetadata.builder()
            .naming(PACKAGE, TRACK_NAME, ClassName.get(PACKAGE, TRACK_NAME), ClassName.get(PACKAGE, "TrackEntity"))
            .idTypeInfo(uuid, uuid)
            .propertyCatalog(List.<PropertyDescriptor>of(), List.of())
            .api(CrudOperationSet.all(), "/tracks")
            .persistence("track", SourceKind.RECORD, PersistenceFlags.NONE, new InheritanceInfo("NONE", "dtype", ""),
                PersistenceConfig.EMPTY)
            .adapterPlan(new AdapterPlan(EnumSet.of(input), EnumSet.of(store)))
            .build();
    }
}
