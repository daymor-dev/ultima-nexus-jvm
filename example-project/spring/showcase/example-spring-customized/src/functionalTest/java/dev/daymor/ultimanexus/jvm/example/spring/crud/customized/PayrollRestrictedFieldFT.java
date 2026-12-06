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
 * End-to-end functional test pinning the framework's
 * {@code @RestrictedField} serializer-side wiring on a
 * {@code @Secured(fieldAccess = true)} entity.
 *
 * <p>
 * Switches the active principal's role set between scenarios via
 * {@link RoleSwitchingSecurityContextAccessor} (registered as a
 * {@code @Primary} bean on the functional-test classpath) and
 * exercises the Jackson serializer / deserializer modifiers
 * end-to-end through the generated {@code PayrollController}.
 * </p>
 *
 * <p>
 * Anonymous-request rejection (HTTP 401) is intentionally
 * <em>not</em> covered here — that path requires opting in to the
 * framework's {@code SecurityFilterChain} module and configuring
 * an authentication mechanism (JWT, basic, session) in the
 * application; that wiring is exercised separately by
 * {@code PayrollAnonymousAuthFT}. This test pins the per-field
 * gate independently of the application-wide auth boundary.
 * </p>
 *
 * <p>
 * The write-side guard is exercised on the {@code save} input
 * path for both the authorised happy path (HTTP 201) and the
 * unauthorised rejection path (HTTP 403). The latter relies on
 * the framework's Jackson value-deserializer wrapper, which
 * intercepts restricted record components on the
 * {@code PropertyBasedCreator} path and throws before the
 * canonical constructor runs.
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
class PayrollRestrictedFieldFT {

    /** Role gating the {@code taxId} read. */
    private static final String ADMIN = "ADMIN";

    /** Role gating the {@code salary} write. */
    private static final String PAYROLL = "PAYROLL";

    /** HTTP base path for the generated controller. */
    private static final String PAYROLLS_PATH = "/api/payrolls";

    /** Single-resource path template. */
    private static final String PAYROLLS_BY_ID = PAYROLLS_PATH + "/{id}";

    /** Request-body key for the non-restricted employee name. */
    private static final String NAME_KEY = "employeeName";

    /** Request-body key for the read-restricted tax id. */
    private static final String TAX_ID_KEY = "taxId";

    /** Request-body key for the write-restricted salary. */
    private static final String SALARY_KEY = "salary";

    /** Plain-text tax id used to assert masked vs unmasked output. */
    private static final String FULL_TAX_ID = "1234567890";

    /** Tail length of the {@code LAST_FOUR} mask. */
    private static final int LAST_FOUR_TAIL = 4;

    /** Plain-text salary value present in every fixture. */
    private static final String FULL_SALARY = "60000.00";

    /** Sample employee name. */
    private static final String EMPLOYEE_NAME = "Ada Lovelace";

    /** JSON-path expression for the tax id in the wrapped body. */
    private static final String TAX_ID_FIELD = "$." + TAX_ID_KEY;

    /** The injected web client. */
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
    void shouldUnmaskTaxIdForAdmin() {

        accessor.setRoles(Set.of(ADMIN, PAYROLL));
        final String id = createPayroll();

        accessor.setRoles(Set.of(ADMIN));
        client.get()
            .uri(PAYROLLS_BY_ID, id)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(TAX_ID_FIELD)
            .isEqualTo(FULL_TAX_ID);
    }

    @Test
    void shouldMaskTaxIdForNonAdmin() {

        accessor.setRoles(Set.of(ADMIN, PAYROLL));
        final String id = createPayroll();

        accessor.setRoles(Set.of(PAYROLL));
        client.get()
            .uri(PAYROLLS_BY_ID, id)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(TAX_ID_FIELD)
            .isEqualTo("***" + FULL_TAX_ID.substring(FULL_TAX_ID.length() - LAST_FOUR_TAIL));
    }

    @Test
    void shouldAcceptSalaryWriteFromPayroll() {

        accessor.setRoles(Set.of(ADMIN, PAYROLL));
        client.post()
            .uri(PAYROLLS_PATH)
            .contentType(MediaType.APPLICATION_JSON)
            .body(Map.of(NAME_KEY, EMPLOYEE_NAME, TAX_ID_KEY, FULL_TAX_ID, SALARY_KEY, FULL_SALARY))
            .exchange()
            .expectStatus()
            .isCreated();
    }

    @Test
    void shouldRejectSalaryWriteFromNonPayroll() {

        accessor.setRoles(Set.of(ADMIN));
        client.post()
            .uri(PAYROLLS_PATH)
            .contentType(MediaType.APPLICATION_JSON)
            .body(Map.of(NAME_KEY, EMPLOYEE_NAME, TAX_ID_KEY, FULL_TAX_ID, SALARY_KEY, FULL_SALARY))
            .exchange()
            .expectStatus()
            .isForbidden();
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
