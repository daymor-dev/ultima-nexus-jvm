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

package dev.daymor.ultimanexus.jvm.example.spring.crud.tenancy;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.sql.Statement;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import javax.sql.DataSource;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.client.RestTestClient;

import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Proves that the uniques of a row-level {@code @TenantScoped} entity hold within each tenant, in the schema Hibernate
 * creates itself.
 *
 * <p>
 * The test profile lets Hibernate create the schema from the generated mapping. Two tenants may each issue the same
 * voucher code and label, one tenant cannot issue it twice, and the business-key lookup answers the current tenant's
 * voucher and nobody else's. The unique keys Hibernate creates are the ones the generated migration creates, so an
 * application that migrates with Flyway and one that lets Hibernate create the schema enforce the same thing.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@Import(PostgresContainerTestConfig.class)
@TestPropertySource(properties = "ultima-nexus.security.filter-chain.enabled=false")
@ActiveProfiles("test")
class VoucherTenantFT {

    /** The generated voucher collection endpoint. */
    private static final String VOUCHERS = "/api/vouchers";

    /** The generated business-key lookup under the collection. */
    private static final String BY_CODE = VOUCHERS + "/by-business-key/";

    /** A tenant that issued no voucher. */
    private static final String INITECH = "initech";

    /** The table both schemas hold. */
    private static final String TABLE = "voucher";

    /** The schema the generated migration is applied to, beside the one Hibernate created. */
    private static final String MIGRATED_SCHEMA = "voucher_migrated";

    /** The unique keys of a table, each as its columns in key order. */
    private static final String UNIQUE_KEYS
        = """
          select string_agg(a.attname, ',' order by k.ord)
          from pg_index i
          cross join lateral unnest(i.indkey) with ordinality as k(attnum, ord)
          join pg_attribute a on a.attrelid = i.indrelid and a.attnum = k.attnum
          where i.indrelid = cast(? as regclass) and i.indisunique and not i.indisprimary
          group by i.indexrelid
          order by 1
          """;

    /** The JSON object a created voucher answers. */
    private static final ParameterizedTypeReference<Map<String, Object>> JSON_OBJECT
        = new ParameterizedTypeReference<>() {};

    /** Drives the running application over HTTP. */
    @Autowired
    private RestTestClient client;

    /** Reads the schema Hibernate created. */
    @Autowired
    private DataSource dataSource;

    @Test
    void shouldIssueTheSameCodeAndLabelInEveryTenant() {

        // Arrange
        final String code = uniqueCode();

        // Act
        final String acme = create(BookingRows.ACME, code);
        final String globex = create(BookingRows.GLOBEX, code);

        // Assert
        assertThat(acme).isNotEqualTo(globex);
    }

    @Test
    void shouldRefuseTheSameCodeTwiceInOneTenant() {

        // Arrange
        final String code = uniqueCode();
        create(BookingRows.ACME, code);

        // Act and Assert
        post(BookingRows.ACME, code).expectStatus().isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void shouldFindTheCodeOnlyInItsOwnTenant() {

        // Arrange
        final String code = uniqueCode();
        final String acme = create(BookingRows.ACME, code);
        final String globex = create(BookingRows.GLOBEX, code);

        // Act and Assert
        assertThat(findIdByCode(BookingRows.ACME, code)).isEqualTo(acme);
        assertThat(findIdByCode(BookingRows.GLOBEX, code)).isEqualTo(globex);
        client.get()
            .uri(BY_CODE + code)
            .header(BookingRows.TENANT_HEADER, INITECH)
            .exchange()
            .expectStatus()
            .isNotFound();
    }

    @Test
    void shouldCreateTheUniqueKeysOfTheGeneratedMigration() throws IOException {

        // Arrange
        final JdbcTemplate jdbc = new JdbcTemplate(dataSource);
        final String migration = migrationCreating(TABLE);
        jdbc.execute((ConnectionCallback<Void>) connection -> {

            try (Statement statement = connection.createStatement()) {

                statement.execute("drop schema if exists " + MIGRATED_SCHEMA + " cascade");
                statement.execute("create schema " + MIGRATED_SCHEMA);
                statement.execute("set search_path to " + MIGRATED_SCHEMA);
                statement.execute(migration);
                statement.execute("set search_path to default");
            }
            return null;
        });

        // Act
        final List<String> created = jdbc.queryForList(UNIQUE_KEYS, String.class, "public." + TABLE);
        final List<String> migrated = jdbc.queryForList(UNIQUE_KEYS, String.class, MIGRATED_SCHEMA + '.' + TABLE);

        // Assert
        assertThat(created).containsExactly("tenant_id,code", "tenant_id,label").isEqualTo(migrated);
    }

    private static String uniqueCode() {

        return "WELCOME-" + UUID.randomUUID();
    }

    private static String migrationCreating(final String table) throws IOException {

        final Resource[] scripts = new PathMatchingResourcePatternResolver()
            .getResources("classpath*:META-INF/db/migration/V*__create_" + table + ".sql");
        assertThat(scripts).as("the generated migration creates the %s table", table).hasSize(1);
        return scripts[0].getContentAsString(StandardCharsets.UTF_8);
    }

    private String create(final String tenant, final String code) {

        final Map<String,
            Object> created = post(tenant, code).expectStatus()
                .is2xxSuccessful()
                .expectBody(JSON_OBJECT)
                .returnResult()
                .getResponseBody();
        assertThat(created).as("a created voucher answers its own representation").isNotNull();
        return String.valueOf(created.get("id"));
    }

    private RestTestClient.ResponseSpec post(final String tenant, final String code) {

        return client.post()
            .uri(VOUCHERS)
            .header(BookingRows.TENANT_HEADER, tenant)
            .contentType(MediaType.APPLICATION_JSON)
            .body(Map.of("code", code, "label", "Label of " + code))
            .exchange();
    }

    private String findIdByCode(final String tenant, final String code) {

        final Map<String,
            Object> found = client.get()
                .uri(BY_CODE + code)
                .header(BookingRows.TENANT_HEADER, tenant)
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody(JSON_OBJECT)
                .returnResult()
                .getResponseBody();
        assertThat(found).as("a found voucher answers its representation").isNotNull();
        return String.valueOf(found.get("id"));
    }
}
