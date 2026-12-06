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

import dev.daymor.ultimanexus.jvm.example.spring.crud.customized.security.AuthenticatedFtTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;

/**
 * End-to-end functional test proving the framework's documented
 * OpenAPI precedence model: operator-supplied
 * {@code ultima-nexus.openapi.*} properties win over values
 * carried by the build-time {@code @ApiInfo} annotation.
 *
 * <p>
 * The annotation example application sets
 * {@code @ApiInfo(title = "Ultima Nexus Annotation Example API",
 * version = "0.7.0", ...)} on its container class. This test
 * boots the same app with overriding properties and asserts the
 * served spec carries the operator values.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
    "ultima-nexus.openapi.info.title=Operator-Overridden Title", "ultima-nexus.openapi.info.version=99.99.99",
    "ultima-nexus.openapi.info.contact.email=ops-override@example.com",
    "ultima-nexus.openapi.servers[0]=https://ops.override.example"
})
@AutoConfigureRestTestClient
@Import({
    PostgresContainerTestConfig.class, AuthenticatedFtTestConfig.class
})
@ActiveProfiles("test")
class OpenApiPropertyOverrideFT {

    /** Springdoc default URI serving the OpenAPI document as JSON. */
    private static final String API_DOCS_URI = "/v3/api-docs";

    /** Title set via runtime property — expected to win over the annotation's title. */
    private static final String OVERRIDE_TITLE = "Operator-Overridden Title";

    /** Version set via runtime property — expected to win over the annotation's version. */
    private static final String OVERRIDE_VERSION = "99.99.99";

    /** Contact email set via runtime property — expected to win over the annotation's email. */
    private static final String OVERRIDE_EMAIL = "ops-override@example.com";

    /** Server URL set via runtime property — expected to replace the annotation's server list. */
    private static final String OVERRIDE_SERVER = "https://ops.override.example";

    /** Spring Boot's auto-configured rest client wired to the random server port. */
    @Autowired
    private RestTestClient client;

    @Test
    void shouldHonourRuntimePropertyOverridesOverAnnotationDefaults() {

        client.get()
            .uri(API_DOCS_URI)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath("$.info.title")
            .isEqualTo(OVERRIDE_TITLE)
            .jsonPath("$.info.version")
            .isEqualTo(OVERRIDE_VERSION)
            .jsonPath("$.info.contact.email")
            .isEqualTo(OVERRIDE_EMAIL)
            .jsonPath("$.servers[0].url")
            .isEqualTo(OVERRIDE_SERVER);
    }
}
