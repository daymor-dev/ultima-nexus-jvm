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
import dev.daymor.ultimanexus.jvm.example.spring.crud.client.persistence.client.MemoClient;
import dev.daymor.ultimanexus.jvm.infrastructure.client.rest.RestClientTransport;
import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.client.LocalServerRestClients;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.JwtTestFactory;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.SecuredFtTestConfig;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

/**
 * Proves a masked read-model is never written back over the stored account number.
 *
 * <p>
 * A caller without {@code ADMIN} reads the account number masked to its last four characters. Saving that read-model
 * again would store the mask in place of the number, so a create, a replace and a patch carrying the mask are refused
 * with {@code 400} and the stored number is left as it was. The same caller may write a different value, and a caller
 * who reads the number in full may write whatever it reads.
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
class MemoMaskedWriteFT {

    /** The logical service name the generated client targets. */
    private static final String SERVICE = "memo";

    /** The header the framework's chain reads the bearer token from. */
    private static final String AUTHORIZATION = "Authorization";

    /** The bearer-token scheme prefix. */
    private static final String BEARER = "Bearer ";

    /** The role both callers hold. */
    private static final String USER = "USER";

    /** The role that reads the account number in full. */
    private static final String ADMIN = "ADMIN";

    /** The caller whose memos these cases file. */
    private static final String ALICE = "masked-alice";

    /** The text every memo is filed with. */
    private static final String TEXT = "Call the carrier";

    /** The account number every memo is filed with. */
    private static final String ACCOUNT = "1234567890";

    /** What a caller without ADMIN reads of {@link #ACCOUNT}. */
    private static final String MASKED = "***7890";

    /** A different, real account number. */
    private static final String OTHER_ACCOUNT = "9876543210";

    /** The status of a refused body. */
    private static final int BAD_REQUEST = 400;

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
    void shouldRefuseToReplaceTheAccountNumberWithTheMaskTheCallerRead() {

        final UUID id = file();
        final MemoDto readModel = client(ALICE, USER).findById(id);

        assertThat(readModel.accountNumber()).isEqualTo(MASKED);
        assertThat(
            catchThrowableOfType(ClientException.class, () -> client(ALICE, USER).updateById(id, readModel)).status())
            .isEqualTo(BAD_REQUEST);
        assertThat(storedAccount(id)).isEqualTo(ACCOUNT);
    }

    @Test
    void shouldRefuseToPatchTheAccountNumberWithTheMaskTheCallerRead() {

        final UUID id = file();
        final MemoDto readModel = client(ALICE, USER).findById(id);

        assertThat(
            catchThrowableOfType(ClientException.class, () -> client(ALICE, USER).patchById(id, readModel)).status())
            .isEqualTo(BAD_REQUEST);
        assertThat(storedAccount(id)).isEqualTo(ACCOUNT);
    }

    @Test
    void shouldRefuseToCreateMemoCarryingTheMask() {

        final MemoDto masked = new MemoDto(null, TEXT, null, MASKED);

        assertThat(catchThrowableOfType(ClientException.class, () -> client(ALICE, USER).save(masked)).status())
            .isEqualTo(BAD_REQUEST);
    }

    @Test
    void shouldAcceptDifferentValueFromTheCallerWhoReadsTheMask() {

        final UUID id = file();

        client(ALICE, USER).updateById(id, new MemoDto(id, TEXT, null, OTHER_ACCOUNT));

        assertThat(storedAccount(id)).isEqualTo(OTHER_ACCOUNT);
    }

    @Test
    void shouldAcceptTheValueTheCallerReadsWhenItReadsTheNumberInFull() {

        final UUID id = file();
        final MemoDto readInFull = client(ALICE, USER, ADMIN).findById(id);

        client(ALICE, USER, ADMIN).updateById(id, readInFull);

        assertThat(readInFull.accountNumber()).isEqualTo(ACCOUNT);
        assertThat(storedAccount(id)).isEqualTo(ACCOUNT);
    }

    private UUID file() {

        return client(ALICE, USER).save(new MemoDto(null, TEXT, null, ACCOUNT)).id();
    }

    private String storedAccount(final UUID id) {

        return client(ALICE, USER, ADMIN).findById(id).accountNumber();
    }

    private MemoClient client(final String subject, final String... roles) {

        final ClientTransport transport = new RestClientTransport(
            LocalServerRestClients.builder()
                .defaultHeader(AUTHORIZATION, BEARER + tokens.mintForSubject(subject, roles)),
            codec, Map.of(SERVICE, "http://localhost:" + port + "/api"));

        return new MemoClient(transport);
    }
}
