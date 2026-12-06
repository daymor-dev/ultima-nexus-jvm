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

package dev.daymor.ultimanexus.jvm.infrastructure.jooq;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import org.jooq.Condition;
import org.jooq.DSLContext;
import org.jooq.Field;
import org.jooq.Record1;
import org.jooq.Result;
import org.jooq.SQLDialect;
import org.jooq.Table;
import org.jooq.impl.DSL;
import org.jooq.tools.jdbc.MockConnection;
import org.jooq.tools.jdbc.MockDataProvider;
import org.jooq.tools.jdbc.MockResult;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.Operator;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterCriterion;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link JooqOwnedRows}, rendering each condition to SQL so
 * the owner predicate is asserted by the statement it produces — including
 * where its parentheses fall, which a substring of the column name cannot
 * show.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class JooqOwnedRowsTest {

    /** The owner column of the table under test. */
    private static final String OWNER_COLUMN = "owner";

    /** A non-executing jOOQ context used only to render conditions to SQL. */
    private static final DSLContext DSL_CONTEXT = DSL.using(SQLDialect.POSTGRES);

    /** An owned table, parsed from DDL so its fields resolve by name. */
    private static final Table<?> NOTE
        = DSL_CONTEXT.meta("create table note (id uuid, title varchar, owner varchar, shared boolean)")
            .getTables()
            .get(0);

    /** A two-party table, parsed from DDL so its fields resolve by name. */
    private static final Table<?> SHARE
        = DSL_CONTEXT.meta("create table share (id uuid, inviter varchar, invitee varchar)").getTables().get(0);

    /** The inviter column. */
    private static final String INVITER = "inviter";

    /** The invitee column. */
    private static final String INVITEE = "invitee";

    /** The subject the scopes are resolved for. */
    private static final String ALICE = "alice";

    /** The filtered column of the widening filter. */
    private static final String TITLE = "title";

    /** The rendered predicate selecting the subject's own rows. */
    private static final String OWN_ROWS = "note.owner = 'alice'";

    @Test
    void shouldMatchOnlyTheSubjectsRowsWhenSharedRowsAreExcluded() {

        assertThat(rendered(JooqOwnedRows.scoped(owner(), OwnershipScope.ownedOnly(ALICE)))).isEqualTo(OWN_ROWS);
    }

    @Test
    void shouldAdmitSharedRowsAlongsideTheSubjectsOwnWhenTheyAreReadable() {

        assertThat(rendered(JooqOwnedRows.scoped(owner(), OwnershipScope.ownedAndShared(ALICE))))
            .isEqualTo("(note.owner = 'alice' or note.owner is null)");
    }

    @Test
    void shouldAdmitOnlySharedRowsWhenNoSubjectIsBound() {

        assertThat(rendered(JooqOwnedRows.scoped(owner(), OwnershipScope.sharedOnly())))
            .isEqualTo("note.owner is null");
    }

    @Test
    void shouldMatchNoRowWhenTheScopeIsClosed() {

        assertThat(rendered(JooqOwnedRows.scoped(owner(), OwnershipScope.closed())))
            .isEqualTo(rendered(DSL.falseCondition()));
    }

    @Test
    void shouldDropTheSharedRowsFromTheWritableScopeOfReaderWithoutSharedWrite() {

        assertThat(rendered(JooqOwnedRows.scoped(owner(), OwnershipScope.ownedAndShared(ALICE).writable())))
            .isEqualTo(OWN_ROWS);
    }

    // The composition the query executor performs: were the owner condition joined into the caller's
    // disjunction rather than around it, every row matching the first term would come back whoever owned it.
    @Test
    void shouldKeepTheOwnerConditionOutsideTheCallersDisjunction() {

        final FilterRequest widened = FilterRequest.of(
            List.of(FilterCriterion.of(TITLE, Operator.EQ, "mine"), FilterCriterion.of(TITLE, Operator.EQ, "theirs")),
            true);

        final Condition composed = DSL.and(JooqConditionFactory.toCondition(NOTE, widened),
            JooqOwnedRows.scoped(owner(), OwnershipScope.ownedAndShared(ALICE)));

        assertThat(rendered(composed)).contains(
            "(note.title = 'mine' or note.title = 'theirs') and (note.owner = 'alice' or note.owner is null)");
    }

    @Test
    void shouldAdmitPublishedRowsAlongsideTheSubjectsOwnWhenTheScopeReadsThem() {

        assertThat(
            rendered(JooqOwnedRows.scoped(owner(), published(), OwnershipScope.ownedOnly(ALICE).withPublished())))
            .isEqualTo("(note.owner = 'alice' or note.shared = true)");
    }

    @Test
    void shouldNotReadPublishedRowsThroughTheWritableScope() {

        assertThat(rendered(
            JooqOwnedRows.scoped(owner(), published(), OwnershipScope.ownedOnly(ALICE).withPublished().writable())))
            .isEqualTo(OWN_ROWS);
    }

    @Test
    void shouldIgnoreThePublishedFlagWhenTheScopeDoesNotReadIt() {

        assertThat(rendered(JooqOwnedRows.scoped(owner(), published(), OwnershipScope.ownedOnly(ALICE))))
            .isEqualTo(OWN_ROWS);
    }

    @Test
    void shouldFindReferencedRowOnlyInsideReadScopeOfItsOwnTable() {

        final List<String> statements = new ArrayList<>();
        final List<Object> bindings = new ArrayList<>();
        final DSLContext dsl = executing(true, statements, bindings);
        final UUID id = UUID.randomUUID();

        final boolean readable = JooqOwnedRows.rowInScope(dsl, NOTE, NOTE.field("id", UUID.class), id,
            JooqOwnedRows.scoped(owner(), OwnershipScope.ownedOnly(ALICE)));

        assertThat(readable).isTrue();
        assertThat(statements).singleElement().asString().contains(OWNER_COLUMN).contains("id");
        assertThat(bindings).contains(id, ALICE);
    }

    @Test
    void shouldNotFindReferencedRowWhenLookupReturnsNone() {

        final DSLContext dsl = executing(false, new ArrayList<>(), new ArrayList<>());

        final boolean readable = JooqOwnedRows.rowInScope(dsl, NOTE, NOTE.field("id", UUID.class), UUID.randomUUID(),
            JooqOwnedRows.scoped(owner(), OwnershipScope.ownedOnly(ALICE)));

        assertThat(readable).isFalse();
    }

    @Test
    void shouldReadTheIdsOfTheRowsTheConditionMatches() {

        final List<String> statements = new ArrayList<>();
        final UUID first = UUID.randomUUID();
        final UUID second = UUID.randomUUID();
        final Field<UUID> id = NOTE.field("id", UUID.class);
        final MockDataProvider provider = context -> {

            statements.add(context.sql());
            final DSLContext create = DSL.using(SQLDialect.POSTGRES);
            final Result<Record1<UUID>> result = create.newResult(id);

            result.add(create.newRecord(id).value1(first));
            result.add(create.newRecord(id).value1(second));
            return new MockResult[] {
                new MockResult(2, result)
            };
        };
        final DSLContext dsl = DSL.using(new MockConnection(provider), SQLDialect.POSTGRES);

        final List<UUID> ids
            = JooqOwnedRows.ids(dsl, NOTE, id, JooqOwnedRows.scoped(owner(), OwnershipScope.ownedOnly(ALICE)));

        assertThat(ids).containsExactly(first, second);
        assertThat(statements).singleElement().asString().contains("select").contains("from note").contains("where");
    }

    private static
        DSLContext executing(final boolean found, final List<String> statements, final List<Object> bindings) {

        final MockDataProvider provider = context -> {

            statements.add(context.sql());
            bindings.addAll(Arrays.asList(context.bindings()));
            final DSLContext create = DSL.using(SQLDialect.POSTGRES);
            final Field<Boolean> exists = DSL.field("exists", Boolean.class);
            final Result<Record1<Boolean>> result = create.newResult(exists);

            result.add(create.newRecord(exists).value1(found));
            return new MockResult[] {
                new MockResult(1, result)
            };
        };
        return DSL.using(new MockConnection(provider), SQLDialect.POSTGRES);
    }

    private static Field<Boolean> published() {

        return NOTE.field("shared", Boolean.class);
    }

    private static Field<?> owner() {

        return NOTE.field(OWNER_COLUMN);
    }

    private static String rendered(final Condition condition) {

        return DSL_CONTEXT.renderInlined(condition);
    }

    @Test
    void shouldReachTheRowsNamingTheSubjectAsSecondSubject() {

        final Condition condition = JooqOwnedRows.scoped(SHARE.field(INVITER), null, SHARE.field(INVITEE),
            SHARE.field("id"), OwnershipScope.ownedOnly(ALICE).withParty());

        assertThat(DSL_CONTEXT.renderInlined(condition))
            .isEqualTo("(share.inviter = 'alice' or share.invitee = 'alice')");
    }

    @Test
    void shouldLeaveOwnerRowsOutOfScopeNarrowedToTheSecondSubject() {

        final Condition condition = JooqOwnedRows.scoped(SHARE.field(INVITER), null, SHARE.field(INVITEE),
            SHARE.field("id"), OwnershipScope.ownedOnly(ALICE).withParty().partyOnly());

        assertThat(DSL_CONTEXT.renderInlined(condition)).isEqualTo("share.invitee = 'alice'");
    }

    @Test
    void shouldReachTheRowsOtherSubjectsGrantedTheSubject() {

        final UUID granted = UUID.fromString("00000000-0000-0000-0000-000000000001");
        final Condition condition = JooqOwnedRows.scoped(SHARE.field(INVITER), null, null, SHARE.field("id"),
            OwnershipScope.ownedOnly(ALICE).withGranted(List.of(granted)));

        assertThat(DSL_CONTEXT.renderInlined(condition)).contains("share.inviter = 'alice'")
            .contains("share.id in (")
            .contains(granted.toString());
    }

    @Test
    void shouldReachNothingForScopeWithNoGrantsAndNoOwner() {

        final Condition condition = JooqOwnedRows.scoped(SHARE.field(INVITER), null, SHARE.field(INVITEE),
            SHARE.field("id"), OwnershipScope.closed());

        assertThat(DSL_CONTEXT.renderInlined(condition)).isEqualTo("false");
    }
}
