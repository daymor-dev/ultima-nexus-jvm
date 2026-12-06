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

package dev.daymor.ultimanexus.jvm.example.spring.crud.restrictedfield;

import javax.sql.DataSource;

import org.junit.jupiter.api.BeforeEach;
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
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.JwtTestFactory;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.SecuredFtTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Proves the CSV download of a payroll list honours the same field-level read
 * rules the list endpoint applies: {@code taxId} is written in full for
 * {@code ADMIN} and masked to its last four characters for any other caller,
 * {@code salary}, restricted only on write, is written for everyone, and an
 * unauthenticated caller is refused.
 *
 * <p>
 * Each case reads the file's content, never only its status: an export that
 * ignored {@code @RestrictedField} would answer {@code 200} to every caller
 * and only the body can tell a masked column from a leaked one.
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
class PayrollExportRestrictedFieldFT {

    /** The generated collection endpoint. */
    private static final String PAYROLLS = "/api/payrolls";

    /** The generated CSV download endpoint. */
    private static final String EXPORT = PAYROLLS + "/export.csv";

    /** The role that reads {@code taxId} in full. */
    private static final String ADMIN = "ADMIN";

    /** The role that writes {@code salary}. */
    private static final String PAYROLL = "PAYROLL";

    /** A role that is neither of the two above. */
    private static final String CLERK = "CLERK";

    /** The tax identifier {@link PayrollWrites#WITH_SALARY} stores. */
    private static final String TAX_ID = "123456789";

    /** What the last four characters leave of {@link #TAX_ID}. */
    private static final String MASKED_TAX_ID = "6789";

    /** The HTTP {@code Authorization} header name. */
    private static final String AUTHORIZATION = "Authorization";

    /** The bearer-token scheme prefix. */
    private static final String BEARER = "Bearer ";

    /** Drives the running application over HTTP. */
    @Autowired
    private RestTestClient client;

    /** Mints a bearer token for any subject and roles. */
    @Autowired
    private JwtTestFactory jwtTestFactory;

    /** The store the rows are seeded in. */
    @Autowired
    private DataSource dataSource;

    @BeforeEach
    void seedOnePayroll() {

        PayrollWrites.clear(dataSource);
        clientFor(PAYROLL).post()
            .uri(PAYROLLS)
            .contentType(MediaType.APPLICATION_JSON)
            .body(PayrollWrites.WITH_SALARY)
            .exchange()
            .expectStatus()
            .is2xxSuccessful();
    }

    @Test
    void shouldExportTaxIdInFullForAdmin() {

        final String csv = exportAs(ADMIN);

        assertThat(csv).contains(TAX_ID);
    }

    @Test
    void shouldExportTaxIdMaskedForOtherRoles() {

        final String csv = exportAs(CLERK);

        assertThat(csv).contains("Jane").contains(MASKED_TAX_ID).doesNotContain(TAX_ID);
    }

    @Test
    void shouldExportSalaryWhichOnlyWritesAreRestricted() {

        assertThat(exportAs(CLERK)).contains("50000");
    }

    @Test
    void shouldRefuseExportWithoutAuthentication() {

        client.get().uri(EXPORT).exchange().expectStatus().isUnauthorized();
    }

    private String exportAs(final String role) {

        final String body = clientFor(role).get()
            .uri(EXPORT)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody(String.class)
            .returnResult()
            .getResponseBody();

        assertThat(body).as("an export answers a document").isNotNull();

        return body;
    }

    private RestTestClient clientFor(final String role) {

        return client.mutate().defaultHeader(AUTHORIZATION, BEARER + jwtTestFactory.mintForRole(role)).build();
    }
}
