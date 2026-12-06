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
 * End-to-end functional test proving the framework-generated Flyway
 * migrations build a usable schema.
 *
 * <p>
 * The application boots under a profile with Hibernate DDL turned off
 * ({@code ultima-nexus.persistence.schema-mode=none}) and Flyway enabled, so
 * the database schema is created <em>only</em> by the generated
 * {@code V00x__create_*.sql} scripts that the annotation processor
 * emitted from the annotated entities. A successful context start proves
 * every generated migration is valid, runnable DDL against a real
 * PostgreSQL; the {@code flyway_schema_history} assertion confirms the
 * migrations were applied; and the {@code /products} round-trip proves
 * the Flyway-only schema accepts a real CRUD operation.
 * </p>
 *
 * <p>
 * This stays hand-written: it is application-scoped — it boots the whole
 * application once under a dedicated {@code migration-flyway} profile
 * ({@code schema-mode=none}, Flyway on, Liquibase off) on a pristine
 * database of its own, and
 * asserts an app-wide fact (every generated migration forms a valid,
 * runnable schema). It cannot be a per-entity generated mixin on
 * {@code {Entity}FT} (which boots under the shared {@code test} profile,
 * where Flyway and Liquibase migrate one database together), and this
 * tier's application class is
 * hand-written, so there is no generated application-scoped anchor to host
 * it — the same reason {@code OpenApiSpecFT} is hand-written here.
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
@ActiveProfiles("migration-flyway")
class MigrationFlywayFT {

    /** HTTP base path for the generated product controller. */
    private static final String PRODUCTS_PATH = "/api/products";

    /** Request-body key for the product name. */
    private static final String NAME_KEY = "name";

    /** Request-body key for the product price. */
    private static final String PRICE_KEY = "price";

    /** A product name long enough to satisfy the price invariant. */
    private static final String PRODUCT_NAME = "Parcel";

    /** A product price that clears the name-length domain invariant. */
    private static final double PRODUCT_PRICE = 19.99;

    /** Created HTTP status code. */
    private static final int CREATED = 201;

    /** The web client bound to the running application. */
    @Autowired
    private RestTestClient client;

    /** Direct database access for the schema-history assertion. */
    @Autowired
    private DataSource dataSource;

    @Test
    void shouldApplyGeneratedMigrationsAndAcceptCrud() {

        final JdbcTemplate jdbc = new JdbcTemplate(dataSource);
        final Integer applied
            = jdbc.queryForObject("SELECT count(*) FROM flyway_schema_history WHERE success = true", Integer.class);

        assertThat(applied).as("Flyway applied the generated migrations").isNotNull().isPositive();

        client.post()
            .uri(PRODUCTS_PATH)
            .contentType(MediaType.APPLICATION_JSON)
            .body(Map.of(NAME_KEY, PRODUCT_NAME, PRICE_KEY, PRODUCT_PRICE))
            .exchange()
            .expectStatus()
            .isEqualTo(CREATED);

        final Integer products = jdbc.queryForObject("SELECT count(*) FROM product", Integer.class);
        assertThat(products).as("the product row persisted into the Flyway-created table").isEqualTo(1);
    }

    @Test
    void shouldAddFieldGainedAfterCreationThroughScriptOfItsOwn() {

        final JdbcTemplate jdbc = new JdbcTemplate(dataSource);

        final Integer alterations = jdbc.queryForObject(
            "SELECT count(*) FROM flyway_schema_history WHERE description = 'alter crate' AND success = true",
            Integer.class);
        final String sealNumber = jdbc.queryForObject("SELECT is_nullable FROM information_schema.columns "
            + "WHERE table_name = 'crate' AND column_name = 'seal_number'", String.class);

        assertThat(alterations).as("the locked crate table gained its new column through V0xx__alter_crate.sql")
            .isEqualTo(1);
        assertThat(sealNumber).as("the column added to the existing table is nullable").isEqualTo("YES");
    }
}
