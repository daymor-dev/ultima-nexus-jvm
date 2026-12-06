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
 * {@code @Secured(fieldAccess = true)} + {@code @RestrictedField}
 * surface on the {@link EmployeeSalary} entity in the default
 * {@code SPLIT} DTO mode.
 *
 * <p>
 * Sibling to {@code PayrollRestrictedFieldFT} (which exercises the
 * same matrix in {@code SINGLE} mode). Together the two suites
 * prove the serializer-side {@code @RestrictedField} wiring composes
 * uniformly across both DTO modes — the underlying Jackson modifier
 * runs against the generated response / request record regardless
 * of whether it is the single shared DTO or one of the split
 * request / response pair.
 * </p>
 *
 * <p>
 * Coverage in this suite:
 * </p>
 * <ul>
 * <li>{@code bankAccount} masking under {@link
 * dev.daymor.ultimanexus.jvm.annotation.MaskStrategy#LAST_FOUR} for
 * principals lacking the {@code FINANCE} role on read.</li>
 * <li>{@code basePay} write rejection (HTTP 403) for principals
 * lacking the {@code PAYROLL} role.</li>
 * <li>{@code performanceRating} read-restricted field omitted from
 * the response body via the default {@code EXCLUDE} mask for
 * principals lacking the {@code MANAGER} role.</li>
 * </ul>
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
class EmployeeSalarySecurityFT {

    /** Role allowed to create + update + delete salaries. */
    private static final String ADMIN = "ADMIN";

    /** Role allowed to write {@code basePay}. */
    private static final String PAYROLL = "PAYROLL";

    /** Role allowed to read {@code bankAccount} unmasked. */
    private static final String FINANCE = "FINANCE";

    /** Role allowed to read {@code performanceRating}. */
    private static final String MANAGER = "MANAGER";

    /** HTTP base path for the generated controller. */
    private static final String SALARIES_PATH = "/api/employee-salaries";

    /** Single-resource path template. */
    private static final String SALARIES_BY_ID = SALARIES_PATH + "/{id}";

    /** Request-body key for the non-restricted employee name. */
    private static final String NAME_KEY = "employeeName";

    /** Request-body key for the write-restricted base pay. */
    private static final String BASE_PAY_KEY = "basePay";

    /** Request-body key for the read-masked bank account. */
    private static final String BANK_ACCOUNT_KEY = "bankAccount";

    /** Request-body key for the read-restricted performance rating. */
    private static final String PERFORMANCE_RATING_KEY = "performanceRating";

    /** Tail length of the {@code LAST_FOUR} mask. */
    private static final int LAST_FOUR_TAIL = 4;

    /** Plain-text bank account value present in every fixture. */
    private static final String FULL_BANK_ACCOUNT = "1234567890";

    /** Plain-text base pay value present in every fixture. */
    private static final String FULL_BASE_PAY = "80000.00";

    /** Performance rating value present in every fixture. */
    private static final String FULL_RATING = "Exceeds expectations";

    /** Sample employee name. */
    private static final String EMPLOYEE_NAME = "Ada Lovelace";

    /** JSON-path expression for the bank account in the response. */
    private static final String BANK_ACCOUNT_FIELD = "$." + BANK_ACCOUNT_KEY;

    /** JSON-path expression for the performance rating in the response. */
    private static final String PERFORMANCE_RATING_FIELD = "$." + PERFORMANCE_RATING_KEY;

    /** JSON-path expression for the base pay in the response. */
    private static final String BASE_PAY_FIELD = "$." + BASE_PAY_KEY;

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
    void shouldUnmaskBankAccountForFinance() {

        accessor.setRoles(Set.of(ADMIN, PAYROLL));
        final String id = createSalary();

        accessor.setRoles(Set.of(FINANCE));
        client.get()
            .uri(SALARIES_BY_ID, id)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(BANK_ACCOUNT_FIELD)
            .isEqualTo(FULL_BANK_ACCOUNT);
    }

    @Test
    void shouldMaskBankAccountForNonFinance() {

        accessor.setRoles(Set.of(ADMIN, PAYROLL));
        final String id = createSalary();

        accessor.setRoles(Set.of(MANAGER));
        client.get()
            .uri(SALARIES_BY_ID, id)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(BANK_ACCOUNT_FIELD)
            .isEqualTo("***" + FULL_BANK_ACCOUNT.substring(FULL_BANK_ACCOUNT.length() - LAST_FOUR_TAIL));
    }

    @Test
    void shouldOmitPerformanceRatingForNonManager() {

        accessor.setRoles(Set.of(ADMIN, PAYROLL));
        final String id = createSalary();

        accessor.setRoles(Set.of(FINANCE));
        client.get()
            .uri(SALARIES_BY_ID, id)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(PERFORMANCE_RATING_FIELD)
            .doesNotExist();
    }

    @Test
    void shouldIncludePerformanceRatingForManager() {

        accessor.setRoles(Set.of(ADMIN, PAYROLL));
        final String id = createSalary();

        accessor.setRoles(Set.of(MANAGER));
        client.get()
            .uri(SALARIES_BY_ID, id)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(PERFORMANCE_RATING_FIELD)
            .isEqualTo(FULL_RATING);
    }

    @Test
    void shouldExposeBasePayToAnyAuthenticatedReader() {

        accessor.setRoles(Set.of(ADMIN, PAYROLL));
        final String id = createSalary();

        accessor.setRoles(Set.of(MANAGER));
        client.get()
            .uri(SALARIES_BY_ID, id)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(BASE_PAY_FIELD)
            .exists();
    }

    @Test
    void shouldRejectBasePayWriteFromNonPayroll() {

        accessor.setRoles(Set.of(ADMIN));
        client.post()
            .uri(SALARIES_PATH)
            .contentType(MediaType.APPLICATION_JSON)
            .body(Map.of(NAME_KEY, EMPLOYEE_NAME, BASE_PAY_KEY, FULL_BASE_PAY, BANK_ACCOUNT_KEY, FULL_BANK_ACCOUNT,
                PERFORMANCE_RATING_KEY, FULL_RATING))
            .exchange()
            .expectStatus()
            .isForbidden();
    }

    @Test
    void shouldAcceptBasePayWriteFromPayroll() {

        accessor.setRoles(Set.of(ADMIN, PAYROLL));
        client.post()
            .uri(SALARIES_PATH)
            .contentType(MediaType.APPLICATION_JSON)
            .body(Map.of(NAME_KEY, EMPLOYEE_NAME, BASE_PAY_KEY, FULL_BASE_PAY, BANK_ACCOUNT_KEY, FULL_BANK_ACCOUNT,
                PERFORMANCE_RATING_KEY, FULL_RATING))
            .exchange()
            .expectStatus()
            .isCreated();
    }

    private String createSalary() {

        final byte[] response = client.post()
            .uri(SALARIES_PATH)
            .contentType(MediaType.APPLICATION_JSON)
            .body(Map.of(NAME_KEY, EMPLOYEE_NAME, BASE_PAY_KEY, FULL_BASE_PAY, BANK_ACCOUNT_KEY, FULL_BANK_ACCOUNT,
                PERFORMANCE_RATING_KEY, FULL_RATING))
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
