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

import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.client.RestTestClient;

import dev.daymor.ultimanexus.jvm.example.spring.crud.customized.security.AuthenticatedFtTestConfig;
import dev.daymor.ultimanexus.jvm.example.spring.crud.customized.security.RoleSwitchingSecurityContextAccessor;
import dev.daymor.ultimanexus.jvm.example.spring.crud.customized.security.RoleSwitchingTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;

/**
 * Functional test pinning on-the-fly projection ({@code ?fields=})
 * authorisation against the {@link Payroll} entity, which carries
 * {@code @RestrictedField(roles = "ADMIN")} on its {@code taxId}
 * component and {@code @Queryable} on the type.
 *
 * <p>
 * The generated controller's {@code resolveFields} helper consults
 * the injected {@code RestrictedFieldRegistry} +
 * {@code SecurityContextAccessor} before dispatching the criteria
 * query, throwing {@code RestrictedFieldReadException} (HTTP 403)
 * when the request explicitly names a field the current principal
 * is not authorised to read. Mirrors the write-side
 * {@code RestrictedFieldWriteException} contract — explicit asks
 * for restricted data are auditable failures, not silent drops.
 * </p>
 *
 * <p>
 * Runs under the {@code test} profile with the framework's
 * {@code SecurityFilterChain} module excluded, so URL-layer
 * authorisation does not interfere. Principal-switching is driven
 * by {@link RoleSwitchingSecurityContextAccessor} (registered as a
 * {@code SecurityContextAccessor} bean via {@link
 * RoleSwitchingTestConfig}).
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@Import({
    PostgresContainerTestConfig.class, RoleSwitchingTestConfig.class, AuthenticatedFtTestConfig.class
})
@ActiveProfiles("test")
class PayrollOnTheFlyAuthFT {

    /** Role gating the {@code taxId} read. */
    private static final String ADMIN = "ADMIN";

    /** Role gating the {@code salary} write. */
    private static final String PAYROLL = "PAYROLL";

    /** HTTP base path for the generated Payroll controller. */
    private static final String PAYROLLS_PATH = "/api/payrolls";

    /** Single-resource on-the-fly path template. */
    private static final String PAYROLLS_BY_ID_FIELDS = PAYROLLS_PATH + "/{id}?fields={fields}";

    /** Collection on-the-fly path template. */
    private static final String PAYROLLS_FIELDS = PAYROLLS_PATH + "?fields={fields}";

    /**
     * Non-restricted employee-name field, reused as both the
     * request-body key and the {@code ?fields=} projection name.
     */
    private static final String NAME_KEY = "employeeName";

    /**
     * Read-restricted tax-id field, reused as both the request-body
     * key and the {@code ?fields=} projection name asked for by the
     * 403 path.
     */
    private static final String TAX_ID_KEY = "taxId";

    /** Request-body key for the write-restricted salary. */
    private static final String SALARY_KEY = "salary";

    /** Plain-text tax id used to assert masked vs unmasked output. */
    private static final String FULL_TAX_ID = "1234567890";

    /** Plain-text salary value present in every fixture. */
    private static final String FULL_SALARY = "60000.00";

    /** Sample employee name. */
    private static final String EMPLOYEE_NAME = "Ada Lovelace";

    /** JSON-path expression for the employee-name leaf in the on-the-fly row. */
    private static final String EMPLOYEE_NAME_JSON_PATH = "$." + NAME_KEY;

    /** JSON-path expression for the tax-id leaf in the on-the-fly row. */
    private static final String TAX_ID_JSON_PATH = "$." + TAX_ID_KEY;

    /** Pre-bound web client. */
    @Autowired
    private RestTestClient client;

    /** The role-switching accessor injected from the test config. */
    @Autowired
    private RoleSwitchingSecurityContextAccessor accessor;

    @AfterEach
    void resetRoles() {

        accessor.setRoles(Set.of());
    }

    @Test
    void shouldRejectFindByIdOnTheFlyWhenNonAdminAsksForRestrictedField() {

        accessor.setRoles(Set.of(ADMIN, PAYROLL));
        final String id = createPayroll();

        accessor.setRoles(Set.of(PAYROLL));
        client.get()
            .uri(PAYROLLS_BY_ID_FIELDS, id, NAME_KEY + "," + TAX_ID_KEY)
            .exchange()
            .expectStatus()
            .isForbidden();
    }

    @Test
    void shouldReturnFindByIdOnTheFlyWhenAdminAsksForRestrictedField() {

        accessor.setRoles(Set.of(ADMIN, PAYROLL));
        final String id = createPayroll();

        client.get()
            .uri(PAYROLLS_BY_ID_FIELDS, id, NAME_KEY + "," + TAX_ID_KEY)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(EMPLOYEE_NAME_JSON_PATH)
            .isEqualTo(EMPLOYEE_NAME)
            .jsonPath(TAX_ID_JSON_PATH)
            .isEqualTo(FULL_TAX_ID);
    }

    @Test
    void shouldReturnFindByIdOnTheFlyForNonAdminWhenOnlyUnrestrictedFieldRequested() {

        accessor.setRoles(Set.of(ADMIN, PAYROLL));
        final String id = createPayroll();

        accessor.setRoles(Set.of(PAYROLL));
        client.get()
            .uri(PAYROLLS_BY_ID_FIELDS, id, NAME_KEY)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(EMPLOYEE_NAME_JSON_PATH)
            .isEqualTo(EMPLOYEE_NAME);
    }

    @Test
    void shouldRejectFindAllOnTheFlyWhenNonAdminAsksForRestrictedField() {

        accessor.setRoles(Set.of(ADMIN, PAYROLL));
        createPayroll();

        accessor.setRoles(Set.of(PAYROLL));
        client.get().uri(PAYROLLS_FIELDS, NAME_KEY + "," + TAX_ID_KEY).exchange().expectStatus().isForbidden();
    }

    private String createPayroll() {

        final byte[] response = client.post()
            .uri(PAYROLLS_PATH)
            .contentType(MediaType.APPLICATION_JSON)
            .body(Map.of(NAME_KEY, EMPLOYEE_NAME, TAX_ID_KEY, FULL_TAX_ID, SALARY_KEY, FULL_SALARY))
            .exchange()
            .expectStatus()
            .isCreated()
            .expectBody()
            .returnResult()
            .getResponseBody();
        return idFrom(new String(response, StandardCharsets.UTF_8));
    }

    private static String idFrom(final String json) {

        final int keyIndex = json.indexOf("\"id\"");
        final int colon = json.indexOf(':', keyIndex);
        final int firstQuote = json.indexOf('"', colon);
        final int secondQuote = json.indexOf('"', firstQuote + 1);
        return json.substring(firstQuote + 1, secondQuote);
    }
}
