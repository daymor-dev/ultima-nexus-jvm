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

import static org.assertj.core.api.Assertions.assertThat;

/**
 * End-to-end functional test for the hand-written
 * {@link PerMethodDeprecationController}, proving the framework's
 * {@code DeprecationHeaderInterceptor} stamps the RFC 9745
 * {@code Deprecation}, RFC 8594 {@code Sunset} and RFC 8288
 * {@code Link} headers on a method annotated with
 * {@code @DeprecatedApi} — and leaves an un-annotated sibling
 * endpoint header-free.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@Import({
    PostgresContainerTestConfig.class, AuthenticatedFtTestConfig.class
})
@ActiveProfiles("test")
class PerMethodDeprecationFT {

    /** RFC 9745 deprecation response header name. */
    private static final String DEPRECATION_HEADER = "Deprecation";

    /** RFC 8594 sunset response header name. */
    private static final String SUNSET_HEADER = "Sunset";

    /** RFC 8288 link response header name. */
    private static final String LINK_HEADER = "Link";

    /** Expected RFC 9745 deprecation header value. */
    private static final String EXPECTED_DEPRECATION_VALUE = "@1780272000";

    /** Expected RFC 8594 sunset header value. */
    private static final String EXPECTED_SUNSET_VALUE = "Thu, 31 Dec 2026 00:00:00 GMT";

    /** Expected successor-version relation fragment of the link header. */
    private static final String SUCCESSOR_VERSION_REL = "rel=\"successor-version\"";

    /** The deprecated endpoint advertising the sunset window. */
    private static final String LEGACY_PATH = "/api/per-method-deprecation/legacy";

    /** The current, un-annotated sibling endpoint. */
    private static final String CURRENT_PATH = "/api/per-method-deprecation/current";

    /** Spring Boot's auto-configured rest client wired to the random server port. */
    @Autowired
    private RestTestClient client;

    @Test
    void shouldEmitWireLevelDeprecationHeadersOnPerMethodAnnotatedEndpoint() {

        client.get()
            .uri(LEGACY_PATH)
            .exchange()
            .expectStatus()
            .isOk()
            .expectHeader()
            .value(DEPRECATION_HEADER, value -> assertThat(value).isEqualTo(EXPECTED_DEPRECATION_VALUE))
            .expectHeader()
            .value(SUNSET_HEADER, value -> assertThat(value).isEqualTo(EXPECTED_SUNSET_VALUE))
            .expectHeader()
            .value(LINK_HEADER,
                value -> assertThat(value).contains("https://api.example.com/v2/per-method-deprecation/legacy")
                    .contains(SUCCESSOR_VERSION_REL));
    }

    @Test
    void shouldNotEmitDeprecationHeadersOnSiblingMethodWithoutAnnotation() {

        client.get()
            .uri(CURRENT_PATH)
            .exchange()
            .expectStatus()
            .isOk()
            .expectHeader()
            .doesNotExist(DEPRECATION_HEADER)
            .expectHeader()
            .doesNotExist(SUNSET_HEADER)
            .expectHeader()
            .doesNotExist(LINK_HEADER);
    }
}
