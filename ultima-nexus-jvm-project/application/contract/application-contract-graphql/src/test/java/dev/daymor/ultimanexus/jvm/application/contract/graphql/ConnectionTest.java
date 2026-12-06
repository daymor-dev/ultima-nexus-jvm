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

package dev.daymor.ultimanexus.jvm.application.contract.graphql;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link Connection} and {@link Edge}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ConnectionTest {

    /** The first item's cursor. */
    private static final String FIRST_CURSOR = "b3JkZXI6MQ";

    /** The second item's cursor. */
    private static final String SECOND_CURSOR = "b3JkZXI6Mg";

    @Test
    void shouldReportNoCountWhenBuiltWithoutOne() {

        final Connection<String> connection = Connection.of(List.of(new Edge<>("a", FIRST_CURSOR)), PageInfo.EMPTY);

        assertThat(connection.totalCount()).isEqualTo(Connection.COUNT_NOT_COMPUTED);
    }

    @Test
    void shouldExposeTheNodesInPageOrderWhenRead() {

        final Connection<String> connection
            = Connection.of(List.of(new Edge<>("a", FIRST_CURSOR), new Edge<>("b", SECOND_CURSOR)), PageInfo.EMPTY);

        final List<String> nodes = connection.nodes();

        assertThat(nodes).containsExactly("a", "b");
    }

    @Test
    void shouldNotReflectLaterCallerMutationWhenTheSourceListChanges() {

        final List<Edge<String>> source = new ArrayList<>();
        source.add(new Edge<>("a", FIRST_CURSOR));
        final Connection<String> connection = Connection.of(source, PageInfo.EMPTY);

        source.add(new Edge<>("b", SECOND_CURSOR));

        // A defensive copy, not a view: a page already answered must not change under the caller's feet.
        assertThat(connection.edges()).hasSize(1);
    }

    @Test
    void shouldBeEmptyWhenBuiltEmpty() {

        final Connection<String> connection = Connection.empty();

        assertThat(connection.edges()).isEmpty();
        assertThat(connection.pageInfo().hasNextPage()).isFalse();
        assertThat(connection.totalCount()).isZero();
    }

    @Test
    void shouldRejectTheEdgeWhenTheCursorIsMissing() {

        assertThatThrownBy(() -> new Edge<>("a", null)).isInstanceOf(NullPointerException.class);
    }
}
