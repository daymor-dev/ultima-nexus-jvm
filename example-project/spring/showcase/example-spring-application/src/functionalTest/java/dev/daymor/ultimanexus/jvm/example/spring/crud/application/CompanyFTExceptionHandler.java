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

package dev.daymor.ultimanexus.jvm.example.spring.crud.application;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.client.RestTestClient;

import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.exception.ControllerExceptionHandler;
import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.client.HttpTestClient;
import dev.daymor.ultimanexus.jvm.test.functional.spring.client.HttpTestClients;
import dev.daymor.ultimanexus.jvm.test.functional.spring.exception.FTExceptionHandlerTest;

/**
 * End-to-end functional test verifying that the
 * {@link ControllerExceptionHandler} returns correct HTTP error
 * responses (e.g., 404 Not Found) when accessing non-existent
 * company resources through the full Spring Boot application
 * stack with a real PostgreSQL database via Testcontainers.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@Import(PostgresContainerTestConfig.class)
// The framework's filter chain is on by default and ends in anyRequest().authenticated().
// Nothing in this application is secured, so there is no rule for it to enforce and leaving it
// on would serve every endpoint behind a credential this test has none of.
@TestPropertySource(properties = "ultima-nexus.security.filter-chain.enabled=false")
@ActiveProfiles("test")
class CompanyFTExceptionHandler implements FTExceptionHandlerTest {

    /** The REST test client. */
    @Autowired
    private RestTestClient client;

    @Override
    public HttpTestClient getClient() {

        return HttpTestClients.of(client);
    }

    @Override
    public String getBasePath() {

        return "/api/companies";
    }

    @Override
    public String getNotFoundRequestPath() {

        return getBasePath() + "/00000000-0000-0000-0000-000000000000";
    }
}
