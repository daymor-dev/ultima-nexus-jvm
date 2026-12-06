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

package dev.daymor.ultimanexus.jvm.example.spring.transport.export;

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
 * End-to-end functional test proving that {@code @OwnedBy} narrows the CSV download to the calling subject.
 *
 * <p>
 * Two callers hold the same role and differ only in subject, which is the one arrangement that separates an
 * enforced owner from a role check. Each case reads the file's content, never only its status: a download that
 * ignored the owner would answer {@code 200} to both callers and only the body can tell a narrowed file from a
 * leaking one. The owner's own download is asserted alongside the refusal to list the other subject's rows, because a
 * file that was empty for everyone would pass the negative case on its own.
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
class ReceiptExportOwnershipFT {

    /** The generated collection endpoint. */
    private static final String RECEIPTS = "/api/receipts";

    /** The generated CSV download endpoint. */
    private static final String EXPORT = RECEIPTS + "/export.csv";

    /** The role both callers hold, so only ownership can separate them. */
    private static final String USER = "USER";

    /** The first caller's subject. */
    private static final String ALICE = "export-alice";

    /** The second caller's subject. */
    private static final String BOB = "export-bob";

    /** The reference Alice files. */
    private static final String ALICE_RECEIPT = "ALICE-RECEIPT";

    /** The reference Bob files. */
    private static final String BOB_RECEIPT = "BOB-RECEIPT";

    /** The HTTP {@code Authorization} header name. */
    private static final String AUTHORIZATION = "Authorization";

    /** The bearer-token scheme prefix. */
    private static final String BEARER = "Bearer ";

    /** Drives the running application over HTTP. */
    @Autowired
    private RestTestClient client;

    /** Mints a bearer token for any subject and roles. */
    @Autowired
    private JwtTestFactory tokens;

    @Test
    void shouldDownloadOnlyTheCallersOwnReceipts() {

        file(ALICE, ALICE_RECEIPT);
        file(BOB, BOB_RECEIPT);

        assertThat(exportAs(ALICE)).contains(ALICE_RECEIPT).doesNotContain(BOB_RECEIPT);
        assertThat(exportAs(BOB)).contains(BOB_RECEIPT).doesNotContain(ALICE_RECEIPT);
    }

    @Test
    void shouldRefuseDownloadWithoutAuthentication() {

        client.get().uri(EXPORT).exchange().expectStatus().isUnauthorized();
    }

    private void file(final String subject, final String reference) {

        as(subject).post()
            .uri(RECEIPTS)
            .contentType(MediaType.APPLICATION_JSON)
            .body("{\"reference\":\"" + reference + "\"}")
            .exchange()
            .expectStatus()
            .is2xxSuccessful();
    }

    private String exportAs(final String subject) {

        final String body = as(subject).get()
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

    private RestTestClient as(final String subject) {

        return client.mutate().defaultHeader(AUTHORIZATION, BEARER + tokens.mintForSubject(subject, USER)).build();
    }
}
