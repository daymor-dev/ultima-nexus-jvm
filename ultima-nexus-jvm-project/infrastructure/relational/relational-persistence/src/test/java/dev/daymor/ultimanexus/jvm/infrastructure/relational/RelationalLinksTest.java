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

package dev.daymor.ultimanexus.jvm.infrastructure.relational;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

/**
 * Unit tests for {@link RelationalLinks} and {@link ChildLinks}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class RelationalLinksTest {

    /** The join table of the tests. */
    private static final RelationalLinks JOIN = new RelationalLinks("track_tag", "track_id", "tag_id");

    /** The child table of the tests. */
    private static final ChildLinks CHILDREN = new ChildLinks("track", "id", "album_id");

    @Test
    void shouldDeleteEveryLinkOfTheOwnerOnly() {

        assertThat(JOIN.deleteSql()).isEqualTo("DELETE FROM \"track_tag\" WHERE \"track_id\" = :ownerId");
    }

    @Test
    void shouldInsertOneLinkIdempotently() {

        assertThat(JOIN.insertSql()).isEqualTo(
            "INSERT INTO \"track_tag\" (\"track_id\", \"tag_id\") VALUES (:ownerId, :targetId) ON CONFLICT DO NOTHING");
    }

    @Test
    void shouldQuoteAnIdentifierSoItCannotEndTheNameEarly() {

        final RelationalLinks hostile = new RelationalLinks("a\"b", "c", "d");

        assertThat(hostile.deleteSql()).startsWith("DELETE FROM \"a\"\"b\" WHERE");
    }

    @Test
    void shouldDetachEveryChildOfTheOwnerWhenTheCollectionIsEmpty() {

        assertThat(CHILDREN.detachAllSql())
            .isEqualTo("UPDATE \"track\" SET \"album_id\" = NULL WHERE \"album_id\" = :ownerId");
    }

    @Test
    void shouldDetachOnlyTheOwnersChildrenThatAreNotKept() {

        assertThat(CHILDREN.detachOthersSql()).isEqualTo(
            "UPDATE \"track\" SET \"album_id\" = NULL WHERE \"album_id\" = :ownerId AND \"id\" NOT IN (:targetIds)");
    }

    @Test
    void shouldAttachTheGivenChildrenToTheOwner() {

        assertThat(CHILDREN.attachSql())
            .isEqualTo("UPDATE \"track\" SET \"album_id\" = :ownerId WHERE \"id\" IN (:targetIds)");
    }

    @Test
    void shouldRefuseMissingNames() {

        assertThatNullPointerException().isThrownBy(() -> new RelationalLinks("t", null, "c"));
        assertThatNullPointerException().isThrownBy(() -> new ChildLinks("t", "id", null));
    }
}
