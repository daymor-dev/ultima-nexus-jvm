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

package dev.daymor.ultimanexus.jvm.example.spring.workflow.featureflag;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.client.RestTestClient;

import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * End-to-end functional test proving a closed flag actually closes the
 * generated REST surface.
 *
 * <p>
 * The whole point of the feature is that switching a flag off in
 * configuration removes a capability from a running application, so this
 * boots the app with {@code new-checkout} off and asserts the gated
 * {@code Order} endpoints report {@code 404} while the ungated
 * {@code Invoice} endpoints keep answering. Asserting both halves is
 * what makes the {@code 404} attributable to the gate rather than to a
 * context that failed to wire — the failure mode a green CRUD suite
 * would otherwise hide.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@Import(PostgresContainerTestConfig.class)
@AutoConfigureRestTestClient
// The framework's filter chain is on by default and ends in anyRequest().authenticated().
// Nothing in this application is secured, so there is no rule for it to enforce and leaving it
// on would serve every endpoint behind a credential this test has none of.
@TestPropertySource(properties = {
    "ultima-nexus.feature-flags.flags.new-checkout.enabled=false", "ultima-nexus.security.filter-chain.enabled=false"
})
class OrderFeatureFlagFT {

    /** The base path the gated entity is exposed at. */
    private static final String GATED_PATH = "/api/orders";

    /** The base path the ungated entity is exposed at. */
    private static final String OPEN_PATH = "/api/invoices";

    /** The status a closed capability answers with. */
    private static final int NOT_FOUND = 404;

    /** The status an open capability answers with. */
    private static final int OK = 200;

    /** The HTTP test client bound to the running server. */
    @Autowired
    private RestTestClient client;

    @Test
    void shouldReportNotFoundOnTheGatedSurfaceWhenTheFlagIsOff() {

        assertThat(statusOf(GATED_PATH)).isEqualTo(NOT_FOUND);
    }

    @Test
    void shouldKeepServingTheUngatedSurfaceWhileAnotherFlagIsOff() {

        assertThat(statusOf(OPEN_PATH)).isEqualTo(OK);
    }

    private int statusOf(final String path) {

        return client.get().uri(path).exchange().returnResult(String.class).getStatus().value();
    }
}
