/*
 * Copyright (C) 2026 daymor.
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

package dev.daymor.ultimanexus.jvm.example.spring.frontend.multiplatform;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.client.RestTestClient;

import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.JwtTestFactory;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.SecuredFtTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Proves the server half of the generated multiplatform client's {@code aggregate}: the request it sends is the one
 * the server binds, and each row comes back under the keys the client reads it by.
 *
 * <p>
 * The client sends one {@code aggregate} parameter per projection and one {@code groupBy} per field, and reads a row
 * by the group-by field name and by each projection's key - {@code count} for the row count, {@code <field>_<function>}
 * otherwise. These cases pin that contract on the generated endpoint, and that a field outside the allowlists is
 * refused rather than computed.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@Import({
    PostgresContainerTestConfig.class, SecuredFtTestConfig.class
})
@TestPropertySource(properties = "ultima-nexus.security.filter-chain.enabled=true")
@ActiveProfiles("test")
class PlayEventAggregateFT {

    /** The roles that may read and write. */
    private static final String[] AGENT_ROLES = {
        "REPORTER", "AGENT"
    };

    /** The play events endpoint. */
    private static final String PLAY_EVENTS = "/api/play-events";

    /** The aggregate endpoint of the play events. */
    private static final String PLAY_AGGREGATE = PLAY_EVENTS + "/aggregate";

    /** The earliest play time of the fixtures, in epoch milliseconds. */
    private static final long EARLIER = 1_750_000_000_000L;

    /** The latest play time of the fixtures, in epoch milliseconds. */
    private static final long LATER = 1_760_000_000_000L;

    /** The key of a play event's track, and the group-by field. */
    private static final String TRACK = "track";

    /** The key of a play event's play time. */
    private static final String PLAYED_AT = "playedAt";

    /** The query parameter carrying a projection. */
    private static final String AGGREGATE_PARAMETER = "aggregate";

    /** The query parameter carrying a group-by field. */
    private static final String GROUP_BY = "groupBy";

    /** Types the aggregate answer: one name-to-value map per row. */
    private static final ParameterizedTypeReference<List<Map<String, Object>>> ROWS
        = new ParameterizedTypeReference<>() {

        };

    /** Drives the running application over HTTP. */
    @Autowired
    private RestTestClient client;

    /** Mints a bearer token for any subject and roles. */
    @Autowired
    private JwtTestFactory jwtTestFactory;

    @Test
    void shouldAnswerOneRowPerTrackKeyedTheWayTheClientReadsIt() {

        final String track = uniqueTrack();
        play(track, EARLIER);
        play(track, LATER);

        final List<Map<String, Object>> rows = aggregate("count()", "playedAt.max()");

        assertThat(rows).filteredOn(row -> track.equals(row.get(TRACK))).singleElement().satisfies(row -> {

            assertThat(((Number) row.get("count")).longValue()).isEqualTo(2L);
            assertThat(((Number) row.get("playedAt_max")).longValue()).isEqualTo(LATER);
        });
    }

    @Test
    void shouldAnswerAnAliasedProjectionUnderItsAlias() {

        final String track = uniqueTrack();
        play(track, EARLIER);

        assertThat(aggregate("plays:count()")).filteredOn(row -> track.equals(row.get(TRACK)))
            .singleElement()
            .satisfies(row -> assertThat(((Number) row.get("plays")).longValue()).isEqualTo(1L));
    }

    @Test
    void shouldRefuseFieldOutsideTheAllowlist() {

        agent().get()
            .uri(builder -> builder.path(PLAY_AGGREGATE).queryParam(AGGREGATE_PARAMETER, "track.sum()").build())
            .exchange()
            .expectStatus()
            .isBadRequest();
    }

    private List<Map<String, Object>> aggregate(final Object... projections) {

        final List<Map<String, Object>> rows = agent().get()
            .uri(builder -> builder.path(PLAY_AGGREGATE)
                .queryParam(AGGREGATE_PARAMETER, projections)
                .queryParam(GROUP_BY, TRACK)
                .build())
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody(ROWS)
            .returnResult()
            .getResponseBody();

        assertThat(rows).isNotNull();
        return rows;
    }

    private void play(final String track, final long playedAt) {

        agent().post()
            .uri(PLAY_EVENTS)
            .contentType(MediaType.APPLICATION_JSON)
            .body(Map.of(TRACK, track, PLAYED_AT, playedAt))
            .exchange()
            .expectStatus()
            .is2xxSuccessful();
    }

    private static String uniqueTrack() {

        return "track-" + UUID.randomUUID();
    }

    private RestTestClient agent() {

        return client.mutate()
            .defaultHeader("Authorization", "Bearer " + jwtTestFactory.mintForRoles(AGENT_ROLES))
            .build();
    }
}
