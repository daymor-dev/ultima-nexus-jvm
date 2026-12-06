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

package dev.daymor.ultimanexus.jvm.example.spring.crud.client;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

import dev.daymor.ultimanexus.jvm.application.contract.client.ClientCodec;
import dev.daymor.ultimanexus.jvm.application.contract.client.ClientException;
import dev.daymor.ultimanexus.jvm.application.contract.client.ClientTransport;
import dev.daymor.ultimanexus.jvm.example.spring.crud.client.dto.MemoDto;
import dev.daymor.ultimanexus.jvm.example.spring.crud.client.persistence.MemoFilterRequest;
import dev.daymor.ultimanexus.jvm.example.spring.crud.client.persistence.client.MemoClient;
import dev.daymor.ultimanexus.jvm.infrastructure.client.rest.RestClientTransport;
import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.client.LocalServerRestClients;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.JwtTestFactory;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.SecuredFtTestConfig;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

/**
 * End-to-end functional test proving that {@code @OwnedBy} and {@code @RestrictedField} hold through the generated
 * typed client.
 *
 * <p>
 * Each case drives the generated {@code MemoClient} over a real HTTP transport carrying a bearer token, so what the
 * client sees is what the server's rules let that caller see. Two callers hold the same role and differ only in
 * subject, which separates an enforced owner from a role check; a third holds the {@code ADMIN} role that reads the
 * account number in full. Each case pairs the admitted call with the refused or masked one, because a refusal alone
 * also passes when nobody can reach anything.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import({
    PostgresContainerTestConfig.class, SecuredFtTestConfig.class
})
@ActiveProfiles("test")
class MemoClientOwnershipFT {

    /** The logical service name the generated client targets. */
    private static final String SERVICE = "memo";

    /** The header the framework's chain reads the bearer token from. */
    private static final String AUTHORIZATION = "Authorization";

    /** The text every memo is filed with. */
    private static final String TEXT = "Call the carrier";

    /** The bearer-token scheme prefix. */
    private static final String BEARER = "Bearer ";

    /** The role both owners hold, so only ownership separates them. */
    private static final String USER = "USER";

    /** The role that reads the account number in full. */
    private static final String ADMIN = "ADMIN";

    /** The first caller's subject. */
    private static final String ALICE = "client-alice";

    /** The second caller's subject. */
    private static final String BOB = "client-bob";

    /** The account number every memo is filed with. */
    private static final String ACCOUNT = "1234567890";

    /** The last four characters of {@link #ACCOUNT}. */
    private static final String LAST_FOUR = "7890";

    /** The status of a row that is not the caller's. */
    private static final int NOT_FOUND = 404;

    /** The port the application bound to. */
    @LocalServerPort
    private int port;

    /** The application's client codec. */
    @Autowired
    private ClientCodec codec;

    /** Mints the callers' bearer tokens. */
    @Autowired
    private JwtTestFactory tokens;

    @Test
    void shouldLetOnlyTheOwnerReadMemoThroughTheClient() {

        final UUID bobs = file(BOB);

        assertThat(client(BOB, USER).findById(bobs).text()).isEqualTo(TEXT);
        assertThat(catchThrowableOfType(ClientException.class, () -> client(ALICE, USER).findById(bobs)).status())
            .isEqualTo(NOT_FOUND);
    }

    @Test
    void shouldListOnlyTheCallersOwnMemosThroughTheClient() {

        final UUID alices = file(ALICE);
        final UUID bobs = file(BOB);

        final List<UUID> seen = client(ALICE, USER).findAll(new MemoFilterRequest(null), null, null, null)
            .content()
            .stream()
            .map(MemoDto::id)
            .toList();

        assertThat(seen).contains(alices).doesNotContain(bobs);
    }

    @Test
    void shouldLetOnlyTheOwnerDeleteMemoThroughTheClient() {

        final UUID bobs = file(BOB);

        assertThat(catchThrowableOfType(ClientException.class, () -> client(ALICE, USER).deleteById(bobs)).status())
            .isEqualTo(NOT_FOUND);
        // The owner still reads the row, so the refused delete left it in place.
        assertThat(client(BOB, USER).findById(bobs).text()).isEqualTo(TEXT);
    }

    @Test
    void shouldStoreTheAccountNumberUnmaskedWhenFiledThroughTheClient() {

        final UUID id = file(ALICE);

        assertThat(client(ALICE, USER, ADMIN).findById(id).accountNumber()).isEqualTo(ACCOUNT);
    }

    @Test
    void shouldStoreTheAccountNumberUnmaskedWhenUpdatedThroughTheClient() {

        final UUID id = file(ALICE);
        final String revised = "Call the carrier again";

        client(ALICE, USER).updateById(id, new MemoDto(id, revised, null, ACCOUNT));

        final MemoDto stored = client(ALICE, USER, ADMIN).findById(id);

        assertThat(stored.text()).isEqualTo(revised);
        assertThat(stored.accountNumber()).isEqualTo(ACCOUNT);
    }

    @Test
    void shouldMaskAccountNumberForCallerWithoutTheAdminRole() {

        final UUID id = file(ALICE);

        assertThat(client(ALICE, USER, ADMIN).findById(id).accountNumber()).isEqualTo(ACCOUNT);
        assertThat(client(ALICE, USER).findById(id).accountNumber()).endsWith(LAST_FOUR).isNotEqualTo(ACCOUNT);
    }

    private UUID file(final String subject) {

        return client(subject, USER).save(new MemoDto(null, TEXT, null, ACCOUNT)).id();
    }

    private MemoClient client(final String subject, final String... roles) {

        final ClientTransport transport = new RestClientTransport(
            LocalServerRestClients.builder()
                .defaultHeader(AUTHORIZATION, BEARER + tokens.mintForSubject(subject, roles)),
            codec, Map.of(SERVICE, baseUrl()));

        return new MemoClient(transport);
    }

    private String baseUrl() {

        return "http://localhost:" + port + "/api";
    }
}
