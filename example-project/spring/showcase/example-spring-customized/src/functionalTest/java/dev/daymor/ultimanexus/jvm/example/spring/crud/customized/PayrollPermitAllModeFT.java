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

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.client.RestTestClient;

import dev.daymor.ultimanexus.jvm.application.contract.security.RestrictedFieldRegistry;
import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * End-to-end functional test pinning {@code ultima-nexus.security.filter-chain.mode=permit-all}.
 *
 * <p>
 * Activates the {@code permit-all} profile, which switches the framework's chain to permit-all and method
 * security off, with no raw {@code spring.autoconfigure.exclude}. An anonymous request that the
 * {@code secured} profile rejects with 401 (see {@code PayrollAnonymousAuthFT}) then reaches the controller and
 * finds nothing, and the data-layer security beans are still wired.
 * </p>
 *
 * <p>
 * Hand-written for the same reason as {@code PayrollAnonymousAuthFT}: it boots the whole application under a
 * dedicated profile and asserts an application-wide fact.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@Import(PostgresContainerTestConfig.class)
@ActiveProfiles("permit-all")
class PayrollPermitAllModeFT {

    /** HTTP base path for the generated controller. */
    private static final String PAYROLLS_PATH = "/api/payrolls";

    /** The injected web client. */
    @Autowired
    private RestTestClient client;

    /** The data-layer registry that must stay on whatever the HTTP switches say. */
    @Autowired
    private RestrictedFieldRegistry restrictedFieldRegistry;

    @Test
    void shouldServeAnAnonymousRequestInPermitAllMode() {

        client.get()
            .uri(PAYROLLS_PATH + "/00000000-0000-0000-0000-000000000000")
            .exchange()
            .expectStatus()
            .isNotFound();
    }

    @Test
    void shouldKeepTheRestrictedFieldRegistryInPermitAllMode() {

        assertThat(restrictedFieldRegistry).isNotNull();
    }
}
