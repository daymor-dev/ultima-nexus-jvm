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

package dev.daymor.ultimanexus.jvm.example.spring.frontend.filters;

import java.util.Map;
import java.util.Objects;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.client.RestTestClient;

import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Proves the generated htmx list filters its rows on the server, over HTTP against the running application.
 *
 * <p>
 * The list reads its selection from the query string and sends it as the bulletin's own {@code urgencyIn} and
 * {@code topicsIdIn} criteria, so each case asks for a filtered page and checks which of its own bulletins the page
 * holds — "any of" within a filter, "all of" across filters — and that the page says so: the count on the button,
 * a chip removing each chosen value, and a search box narrowing a long list of topics.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(PostgresContainerTestConfig.class)
@AutoConfigureRestTestClient
@TestPropertySource(properties = "ultima-nexus.security.filter-chain.enabled=false")
@ActiveProfiles("test")
class BulletinListFiltersFT {

    /** The generated htmx list. */
    private static final String LIST = "/ui/bulletins";

    /** The bulletins' REST collection. */
    private static final String BULLETINS = "/api/bulletins";

    /** The urgency every flash bulletin carries. */
    private static final String FLASH = "FLASH";

    /** The urgency every routine bulletin carries. */
    private static final String ROUTINE = "ROUTINE";

    /** The query parameter of the topic filter. */
    private static final String TOPICS = "?topics=";

    /** How many topics make the topic filter long enough for a search box. */
    private static final int MANY_TOPICS = 9;

    /** How much of a random identifier makes a name unique to one test. */
    private static final int SUFFIX_LENGTH = 8;

    /** The HTTP test client bound to the running server. */
    @Autowired
    private RestTestClient client;

    @Test
    void shouldListOnlyBulletinsOfChosenUrgency() {

        final String storm = unique("Storm warning");
        final String bins = unique("Bin day");
        bulletin(storm, FLASH);
        bulletin(bins, ROUTINE);

        final String page = html(LIST + "?urgency=FLASH");

        assertThat(page).contains(storm).doesNotContain(bins).contains("Filters (1)");
    }

    @Test
    void shouldListBulletinsWithAnyOfTheChosenTopics() {

        final UUID weather = topic(unique("Weather"));
        final UUID transport = topic(unique("Transport"));
        final String fog = unique("Fog on the coast");
        final String strike = unique("Rail strike");
        final String fair = unique("Village fair");
        link(bulletin(fog, ROUTINE), weather);
        link(bulletin(strike, ROUTINE), transport);
        bulletin(fair, ROUTINE);

        final String one = html(LIST + TOPICS + weather);
        final String either = html(LIST + TOPICS + weather + "&topics=" + transport);

        assertThat(one).contains(fog).doesNotContain(strike).doesNotContain(fair);
        assertThat(either).contains(fog).contains(strike).doesNotContain(fair).contains("Filters (2)");
    }

    @Test
    void shouldListOnlyBulletinsMatchingEveryFilter() {

        final UUID transport = topic(unique("Roads"));
        final String closure = unique("Bridge closed");
        final String roadworks = unique("Roadworks");
        link(bulletin(closure, FLASH), transport);
        link(bulletin(roadworks, ROUTINE), transport);

        final String page = html(LIST + "?urgency=FLASH&topics=" + transport);

        assertThat(page).contains(closure).doesNotContain(roadworks);
    }

    // What is filtering must stay visible and removable once the choices are closed: each chosen value is a chip
    // linking to the same list without it.
    @Test
    void shouldOfferChipRemovingEachChosenValueAndClearAll() {

        final String page = html(LIST + "?urgency=FLASH&urgency=ROUTINE");

        assertThat(page).contains("href=\"/ui/bulletins?urgency=ROUTINE\"")
            .contains("href=\"/ui/bulletins?urgency=FLASH\"")
            .contains("Clear all")
            .contains("A row is shown when it matches any of the values chosen in a filter");
    }

    @Test
    void shouldNarrowLongTopicListToWhatIsTyped() {

        final String needle = unique("Harbour");

        for (int index = 0; index < MANY_TOPICS; index++) {

            topic(unique("Topic " + index));
        }
        topic(needle);

        final String page = html(LIST + "?open=true&search-topics=" + needle.replace(' ', '+'));

        assertThat(page).contains("name=\"search-topics\"").contains(needle).doesNotContain(">Topic 0 ");
    }

    private String html(final String path) {

        return Objects.requireNonNull(client.get()
            .uri(path)
            .accept(MediaType.TEXT_HTML)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody(String.class)
            .returnResult()
            .getResponseBody());
    }

    private UUID bulletin(final String headline, final String urgency) {

        return created(BULLETINS, Map.of("headline", headline, "urgency", urgency));
    }

    private UUID topic(final String name) {

        return created("/api/topics", Map.of("name", name));
    }

    private void link(final UUID bulletin, final UUID topic) {

        client.put().uri(BULLETINS + "/" + bulletin + "/topics/" + topic).exchange().expectStatus().is2xxSuccessful();
    }

    private UUID created(final String path, final Map<String, String> body) {

        final Map<?,
            ?> created = Objects.requireNonNull(client.post()
                .uri(path)
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .exchange()
                .expectStatus()
                .isCreated()
                .expectBody(Map.class)
                .returnResult()
                .getResponseBody());

        return UUID.fromString(String.valueOf(created.get("id")));
    }

    // The bulletins share one database across the suite, so every name is made unique to this test.
    private static String unique(final String name) {

        return name + ' ' + UUID.randomUUID().toString().substring(0, SUFFIX_LENGTH);
    }
}
