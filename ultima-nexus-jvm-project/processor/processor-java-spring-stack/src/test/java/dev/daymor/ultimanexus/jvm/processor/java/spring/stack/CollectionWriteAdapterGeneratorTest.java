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

import com.squareup.javapoet.JavaFile;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the collection writes {@link JdbcOutputAdapterGenerator} and {@link R2dbcOutputAdapterGenerator}
 * emit: a many-to-many's join table, and on R2DBC a patchable one-to-many's foreign keys, rewritten from the ids of
 * the collection a write carries.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class CollectionWriteAdapterGeneratorTest {

    /** The stored description of the playlist-track join table. */
    private static final String JOIN_TABLE = "new RelationalLinks(\"playlist_track\", \"playlist_id\", \"track_id\")";

    /** The field holding the stored description of the join table. */
    private static final String JOIN_FIELD = "private static final RelationalLinks TRACKS_LINKS = " + JOIN_TABLE;

    /** The method writing the collections of a stored owner. */
    private static final String WRITE_METHOD = "writeCollections";

    /** The write of the join table in the adapter's save, after the row is stored. */
    private static final String SAVE_WRITES = "writeCollections(newId, model);";

    /** The existence lookup of a member through the (possibly confined) template. */
    private static final String MEMBER_LOOKUP = "!template.existsById(related.getId(), TrackEntity.class)";

    /** The refusal of a member of a jOOQ collection that is not the caller's. */
    private static final String JOOQ_MEMBER_REFUSED
        = "throw new InvalidInputException(\"Track \" + related.id() + \" does not exist\");";

    /** The refusal of a member that is not the caller's. */
    private static final String MEMBER_REFUSED
        = "throw new InvalidInputException(\"Track \" + related.getId() + \" does not exist\");";

    @Test
    void shouldRewriteTheJoinTableAfterTheRowIsStoredOnJdbc() {

        final String code = jdbc(CollectionAdapterFixtures.playlist(OutputAdapterKind.JDBC,
            RelationshipDescriptor.Type.MANY_TO_MANY, false, false, false));

        assertThat(code).contains(JOIN_FIELD)
            .contains("this.relationRows = new JdbcRelationRows(jdbcOperations);")
            .contains("private void writeCollections(final UUID id, final PlaylistEntity model)")
            .contains("if (model.getTracks() != null)")
            .contains("relationRows.replaceLinks(TRACKS_LINKS, id, tracksIds);");
        assertThat(code).contains(SAVE_WRITES).contains("writeCollections(id, model);");
        assertThat(code.indexOf(SAVE_WRITES)).as("the collection is written after the row is stored")
            .isGreaterThan(code.indexOf("template.insert(entity)"));
    }

    @Test
    void shouldRefuseMemberOutsideTheCallersRowsBeforeWritingOnJdbc() {

        final String code = jdbc(CollectionAdapterFixtures.playlist(OutputAdapterKind.JDBC,
            RelationshipDescriptor.Type.MANY_TO_MANY, false, true, false));

        assertThat(code).as("the lookup runs through the tenant-confined template")
            .contains("this.template = this.tenancy.confine(aggregateTemplate);")
            .contains(MEMBER_LOOKUP)
            .contains(MEMBER_REFUSED);
        assertThat(code.indexOf(MEMBER_LOOKUP)).as("every member is checked before the links are replaced")
            .isLessThan(code.indexOf("relationRows.replaceLinks("));
    }

    @Test
    void shouldReadTheCollectionOffTheDomainModelWhenItIsDistinctOnJdbc() {

        final String code = jdbc(CollectionAdapterFixtures.playlist(OutputAdapterKind.JDBC,
            RelationshipDescriptor.Type.MANY_TO_MANY, false, false, true));

        assertThat(code).contains("private void writeCollections(final UUID id, final Playlist model)")
            .contains("if (model.tracks() != null)")
            .contains("for (final Track related: tracks)")
            .contains("!template.existsById(related.id(), TrackEntity.class)");
    }

    @Test
    void shouldWriteCollectionsOnlyWhenTheReplacementTookEffectOnJdbc() {

        final String code = jdbc(CollectionAdapterFixtures.playlist(OutputAdapterKind.JDBC,
            RelationshipDescriptor.Type.MANY_TO_MANY, false, false, false));

        assertThat(code).as("a refused conditional write leaves the links as they were")
            .contains("replaced.ifPresent(stored -> writeCollections(id, model));");
    }

    @Test
    void shouldLeaveEntityWithoutCollectionUntouchedOnJdbc() {

        final String code
            = new JdbcOutputAdapterGenerator(SoftDeleteAdapterFixtures.hardDeleting(OutputAdapterKind.JDBC),
                CollectionAdapterFixtures.PROCESSOR_NAME, true, true, true, BulkConfig.disabled()).generate()
                .get(1)
                .toString();

        assertThat(code).doesNotContain(WRITE_METHOD).doesNotContain("JdbcRelationRows");
    }

    @Test
    void shouldRewriteTheJoinTableAsPartOfTheWriteChainOnR2dbc() {

        final String code = r2dbc(CollectionAdapterFixtures.playlist(OutputAdapterKind.R2DBC,
            RelationshipDescriptor.Type.MANY_TO_MANY, false, false, false));

        assertThat(code).contains(JOIN_FIELD)
            .contains("this.relationRows = new R2dbcRelationRows(template.getDatabaseClient());")
            .contains("private Mono<Void> writeCollections(final UUID id, final PlaylistEntity model)")
            .contains(".flatMap(stored -> writeCollections(withId.getId(), withId).thenReturn(stored))")
            .contains(".flatMap(stored -> writeCollections(id, withId).thenReturn(stored))")
            .contains(".flatMap(stored -> writeCollections(id, model).thenReturn(stored))");
        assertThat(code).as("every member must exist before the membership is rewritten")
            .contains("template.exists(Query.query(Criteria.where(\"id\").is(memberId)), TrackEntity.class)")
            .contains("Mono.error(() -> new InvalidInputException(\"Track \" + memberId + \" does not exist\"))")
            .contains("relationRows.replaceLinks(TRACKS_LINKS, id, tracksIds)");
    }

    @Test
    void shouldReparentChildrenOfPatchableOneToManyOnR2dbc() {

        final String code = r2dbc(CollectionAdapterFixtures.playlist(OutputAdapterKind.R2DBC,
            RelationshipDescriptor.Type.ONE_TO_MANY, true, false, false));

        assertThat(code)
            .contains("private static final ChildLinks TRACKS_LINKS = new ChildLinks(\"track\", \"id\", "
                + "\"playlist_id\")")
            .contains("relationRows.replaceChildren(TRACKS_LINKS, id, tracksIds)");
    }

    @Test
    void shouldNotWriteOneToManyThatIsNotPatchableOnR2dbc() {

        final String code = r2dbc(CollectionAdapterFixtures.playlist(OutputAdapterKind.R2DBC,
            RelationshipDescriptor.Type.ONE_TO_MANY, false, false, false));

        assertThat(code).doesNotContain(WRITE_METHOD).doesNotContain("R2dbcRelationRows");
    }

    @Test
    void shouldRewriteTheJoinTableOnEveryWriteOnJooq() {

        final String code = jooq(CollectionAdapterFixtures.playlist(OutputAdapterKind.JOOQ,
            RelationshipDescriptor.Type.MANY_TO_MANY, false, false, true));

        assertThat(code).contains("dsl.deleteFrom(Tables.PLAYLIST_TRACK).where(Tables.PLAYLIST_TRACK.PLAYLIST_ID.eq(")
            .contains("dsl.insertInto(Tables.PLAYLIST_TRACK).set(Tables.PLAYLIST_TRACK.PLAYLIST_ID, ");
    }

    @Test
    void shouldRefuseMemberThatNamesNoRowAsClientErrorOnJooq() {

        final String code = jooq(CollectionAdapterFixtures.playlist(OutputAdapterKind.JOOQ,
            RelationshipDescriptor.Type.MANY_TO_MANY, false, false, true));

        assertThat(code).as("a missing member is refused before the link is written, never as a constraint conflict")
            .contains("if (!dsl.fetchExists(Tables.TRACK, Tables.TRACK.ID.eq(related.id()))) {")
            .doesNotContain("related != null")
            .contains(JOOQ_MEMBER_REFUSED);
        assertThat(code.indexOf("fetchExists(Tables.TRACK"))
            .isLessThan(code.indexOf("dsl.insertInto(Tables.PLAYLIST_TRACK)"));
    }

    @Test
    void shouldReparentChildrenOfPatchableOneToManyOnJooq() {

        final String code = jooq(CollectionAdapterFixtures.playlist(OutputAdapterKind.JOOQ,
            RelationshipDescriptor.Type.ONE_TO_MANY, true, true, true));

        assertThat(code).as("the owner's other children are detached, the supplied ones attached")
            .contains("dsl.update(Tables.TRACK).setNull(Tables.TRACK.PLAYLIST_ID)"
                + ".where(Tables.TRACK.PLAYLIST_ID.eq(newId)).and(Tables.TRACK.ID.notIn(tracksIds)).execute();")
            .contains("dsl.update(Tables.TRACK).set(Tables.TRACK.PLAYLIST_ID, newId)"
                + ".where(Tables.TRACK.ID.in(tracksIds)).execute();")
            .contains("tracksIds.add(related.id());");
        assertThat(code).as("a member of another tenant is refused as a client error of the body")
            .contains(JOOQ_MEMBER_REFUSED);
    }

    @Test
    void shouldNotWriteOneToManyThatIsNotPatchableOnJooq() {

        final String code = jooq(CollectionAdapterFixtures.playlist(OutputAdapterKind.JOOQ,
            RelationshipDescriptor.Type.ONE_TO_MANY, false, false, true));

        assertThat(code).doesNotContain("dsl.update(Tables.TRACK)");
    }

    private static String jooq(final EntityMetadata metadata) {

        return new JooqOutputAdapterGenerator(metadata, CollectionAdapterFixtures.PROCESSOR_NAME, true, true, true,
            BulkConfig.disabled(), "com.example.jooq").generate()
            .stream()
            .map(JavaFile::toString)
            .reduce("", String::concat);
    }

    private static String jdbc(final EntityMetadata metadata) {

        return new JdbcOutputAdapterGenerator(metadata, CollectionAdapterFixtures.PROCESSOR_NAME, true, true, true,
            BulkConfig.disabled()).generate().get(1).toString();
    }

    private static String r2dbc(final EntityMetadata metadata) {

        return new R2dbcOutputAdapterGenerator(metadata, CollectionAdapterFixtures.PROCESSOR_NAME, true, true, true)
            .generate()
            .get(1)
            .toString();
    }
}
