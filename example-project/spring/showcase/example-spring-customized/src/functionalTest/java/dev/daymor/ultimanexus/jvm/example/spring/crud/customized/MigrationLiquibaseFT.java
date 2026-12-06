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

package dev.daymor.ultimanexus.jvm.example.spring.crud.customized;

import java.util.Map;

import javax.sql.DataSource;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.client.RestTestClient;

import dev.daymor.ultimanexus.jvm.example.spring.crud.customized.security.AuthenticatedFtTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.IsolatedPostgresContainerTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * End-to-end functional test proving the framework-generated Liquibase
 * changelog builds a usable schema.
 *
 * <p>
 * {@link SavedSearch} carries {@code @GenerateMigration(provider = LIQUIBASE)},
 * so the annotation processor renders its table as a Liquibase changeset
 * in {@code db.changelog-master.sql} rather than a Flyway script. The
 * application boots with Hibernate DDL off and Liquibase enabled, so the
 * {@code saved_search} table is created <em>only</em> by the generated
 * changelog. The {@code DATABASECHANGELOG} assertion confirms Liquibase
 * applied it, and the {@code /saved-searches} round-trip proves the
 * Liquibase-only schema accepts a real CRUD operation.
 * </p>
 *
 * <p>
 * This stays hand-written for the same reason as {@code MigrationFlywayFT}:
 * it is application-scoped, boots the whole application once under a
 * dedicated {@code migration-liquibase} profile this application authors,
 * and asserts an app-wide fact. It is not a per-entity generated mixin, and
 * this tier's application class is hand-written, so there is no generated
 * application-scoped anchor to host it.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@Import({
    IsolatedPostgresContainerTestConfig.class, AuthenticatedFtTestConfig.class
})
@ActiveProfiles("migration-liquibase")
class MigrationLiquibaseFT {

    /** HTTP base path for the generated saved-search controller. */
    private static final String SAVED_SEARCHS_PATH = "/api/saved-searches";

    /** Request-body key for the saved-search URL. */
    private static final String URL_KEY = "url";

    /** A sample saved-search URL. */
    private static final String SAVED_SEARCH_URL = "https://example.com";

    /** Created HTTP status code. */
    private static final int CREATED = 201;

    /** The web client bound to the running application. */
    @Autowired
    private RestTestClient client;

    /** Direct database access for the changelog assertion. */
    @Autowired
    private DataSource dataSource;

    @Test
    void shouldApplyGeneratedChangelogAndAcceptCrud() {

        final JdbcTemplate jdbc = new JdbcTemplate(dataSource);
        final Integer applied = jdbc.queryForObject("SELECT count(*) FROM databasechangelog", Integer.class);

        assertThat(applied).as("Liquibase applied the generated changelog").isNotNull().isPositive();

        client.post()
            .uri(SAVED_SEARCHS_PATH)
            .contentType(MediaType.APPLICATION_JSON)
            .body(Map.of(URL_KEY, SAVED_SEARCH_URL))
            .exchange()
            .expectStatus()
            .isEqualTo(CREATED);

        final Integer savedSearches = jdbc.queryForObject("SELECT count(*) FROM saved_search", Integer.class);
        assertThat(savedSearches).as("the savedSearch row persisted into the Liquibase-created table").isEqualTo(1);
    }

    @Test
    void shouldAddFieldGainedAfterCreationThroughChangesetOfItsOwn() {

        final JdbcTemplate jdbc = new JdbcTemplate(dataSource);

        final Integer alterations = jdbc.queryForObject(
            "SELECT count(*) FROM databasechangelog WHERE id LIKE 'alter_saved_search_%'", Integer.class);
        final String label = jdbc.queryForObject("SELECT is_nullable FROM information_schema.columns "
            + "WHERE table_name = 'saved_search' AND column_name = 'label'", String.class);

        assertThat(alterations).as("the locked saved_search table gained its new column through its own changeset")
            .isEqualTo(1);
        assertThat(label).as("the column added to the existing table is nullable").isEqualTo("YES");
    }
}
