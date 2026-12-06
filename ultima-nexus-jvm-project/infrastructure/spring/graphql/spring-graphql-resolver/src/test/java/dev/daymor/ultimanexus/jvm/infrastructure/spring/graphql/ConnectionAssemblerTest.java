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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.graphql;

import java.util.Iterator;
import java.util.List;
import java.util.function.Function;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.graphql.Connection;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.CursorEncoder;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Page;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.PageRequest;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ConnectionAssembler}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ConnectionAssemblerTest {

    /** The total reported by a page that counted its rows. */
    private static final long TOTAL = 42L;

    /** How many rows the multi-row page carries. */
    private static final int ROW_COUNT = 3;

    /** Raised by the stub members the assembler never touches. */
    private static final String NOT_EXERCISED = "not exercised by the assembler";

    /** The assembler under test, encoding cursors as their keyset text. */
    private final ConnectionAssembler assembler = new ConnectionAssembler(new StubCursorEncoder());

    @Test
    void shouldReturnAnEmptyConnectionWhenThePageHasNoContent() {

        final Connection<String> connection = assembler.assemble(new StubPage(List.of(), false, false));

        assertThat(connection.edges()).isEmpty();
        assertThat(connection.pageInfo().startCursor()).isNull();
        assertThat(connection.pageInfo().endCursor()).isNull();
    }

    @Test
    void shouldAnchorTheCursorsAtTheEdgesWhenThePageHasContent() {

        final Connection<String> connection = assembler.assemble(new StubPage(List.of("a", "b", "c"), true, false));

        assertThat(connection.edges()).hasSize(ROW_COUNT);
        assertThat(connection.pageInfo().startCursor()).isEqualTo(connection.edges().getFirst().cursor());
        assertThat(connection.pageInfo().endCursor()).isEqualTo(connection.edges().getLast().cursor());
    }

    @Test
    void shouldReportBothDirectionsWhenThePageSaysSo() {

        final Connection<String> connection = assembler.assemble(new StubPage(List.of("a"), true, true));

        assertThat(connection.pageInfo().hasNextPage()).isTrue();
        assertThat(connection.pageInfo().hasPreviousPage()).isTrue();
    }

    @Test
    void shouldReportNoTotalWhenThePageDidNotCount() {

        final Connection<String> connection = assembler.assemble(new StubPage(List.of("a"), false, false));

        // Counting an arbitrarily filtered set costs a second query; a page that skipped it must say so rather
        // than report a number it never computed.
        assertThat(connection.totalCount()).isEqualTo(Connection.COUNT_NOT_COMPUTED);
    }

    @Test
    void shouldReportTheTotalWhenThePageCounted() {

        final Connection<String> connection = assembler.assemble(new CountingStubPage(List.of("a")));

        assertThat(connection.totalCount()).isEqualTo(TOTAL);
    }

    /** A cursor encoder rendering the keyset as readable text. */
    private static final class StubCursorEncoder implements CursorEncoder {

        @Override
        public String encode(final PageRequest.Cursor cursor) {

            return "cursor-" + cursor.elements();
        }

        @Override
        public PageRequest.Cursor decode(final String token) {

            throw new UnsupportedOperationException(NOT_EXERCISED);
        }
    }

    /** An offset page with no per-row cursor, reporting no totals. */
    private static class StubPage implements Page<String> {

        /** The rows this page carries. */
        private final List<String> rows;

        /** Whether a further page follows. */
        private final boolean next;

        /** Whether a page precedes this one. */
        private final boolean previous;

        StubPage(final List<String> content, final boolean next, final boolean previous) {

            this.rows = List.copyOf(content);
            this.next = next;
            this.previous = previous;
        }

        @Override
        public List<String> content() {

            return rows;
        }

        @Override
        public <R> Page<R> map(final Function<? super String, ? extends R> mapper) {

            throw new UnsupportedOperationException(NOT_EXERCISED);
        }

        @Override
        public boolean hasNext() {

            return next;
        }

        @Override
        public boolean hasPrevious() {

            return previous;
        }

        @Override
        public PageRequest pageRequest() {

            throw new UnsupportedOperationException(NOT_EXERCISED);
        }

        @Override
        public PageRequest nextPageRequest() {

            throw new UnsupportedOperationException(NOT_EXERCISED);
        }

        @Override
        public PageRequest previousPageRequest() {

            throw new UnsupportedOperationException(NOT_EXERCISED);
        }

        @Override
        public boolean hasTotals() {

            return false;
        }

        @Override
        public long totalElements() {

            throw new UnsupportedOperationException(NOT_EXERCISED);
        }

        @Override
        public long totalPages() {

            throw new UnsupportedOperationException(NOT_EXERCISED);
        }

        @Override
        public Iterator<String> iterator() {

            return rows.iterator();
        }
    }

    /** A page that counted its rows. */
    private static final class CountingStubPage extends StubPage {

        CountingStubPage(final List<String> content) {

            super(content, false, false);
        }

        @Override
        public boolean hasTotals() {

            return true;
        }

        @Override
        public long totalElements() {

            return TOTAL;
        }
    }
}
