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

import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

import dev.daymor.ultimanexus.jvm.application.contract.client.ClientCodec;
import dev.daymor.ultimanexus.jvm.application.contract.client.ClientException;
import dev.daymor.ultimanexus.jvm.application.contract.client.ClientTransport;
import dev.daymor.ultimanexus.jvm.application.contract.writable.WriteAttempt;
import dev.daymor.ultimanexus.jvm.application.contract.writable.WriteGuard;
import dev.daymor.ultimanexus.jvm.example.spring.crud.customized.client.CompanyClient;
import dev.daymor.ultimanexus.jvm.example.spring.crud.customized.security.AuthenticatedFtTestConfig;
import dev.daymor.ultimanexus.jvm.infrastructure.client.rest.RestClientTransport;
import dev.daymor.ultimanexus.jvm.test.functional.spring.IsolatedPostgresContainerTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.client.LocalServerRestClients;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.JwtTestFactory;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

/**
 * Functional test that a rejected typed-client call exposes the server's RFC 9457 problem as typed values.
 *
 * <p>
 * A write guard refuses a create with the application's own {@link DuplicateNameException}, which the application's
 * exception handler answers as {@code 409} with a {@code code} member. The client must hand the caller that status,
 * code and the title, so nothing parses a response body.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import({
    IsolatedPostgresContainerTestConfig.class, AuthenticatedFtTestConfig.class,
    ClientProblemFieldsFT.RefusingGuardConfig.class
})
@ActiveProfiles("test")
class ClientProblemFieldsFT {

    /** The logical service name the generated client targets. */
    private static final String SERVICE = "company";

    /** Header the framework's chain reads the bearer token from. */
    private static final String AUTHORIZATION = "Authorization";

    /** Roles the token carries: the application's chain authenticates every request. */
    private static final String[] TEST_ROLES = {
        "USER", "ADMIN"
    };

    /** The status the application's handler answers a duplicate name with. */
    private static final int CONFLICT = 409;

    /** The name the guard refuses. */
    private static final String REFUSED_NAME = "Refused By Guard Ltd";

    /** The live server port the application bound to. */
    @LocalServerPort
    private int port;

    /** The application's Jackson-backed client codec. */
    @Autowired
    private ClientCodec codec;

    /** Mints the bearer token the framework's chain validates. */
    @Autowired
    private JwtTestFactory jwtTestFactory;

    @Test
    void shouldExposeStatusAndProblemCodeWhenServerRefusesWrite() {

        final CompanyClient client = new CompanyClient(transport());

        final ClientException refused = catchThrowableOfType(ClientException.class,
            () -> client.save(CompanyEntity.builder().name(REFUSED_NAME).status(CompanyStatus.ACTIVE).build()));

        assertThat(refused.status()).isEqualTo(CONFLICT);
        assertThat(refused.problemCode()).isEqualTo(DuplicateNameException.ERROR_CODE);
        assertThat(refused.problemDetail().status()).isEqualTo(CONFLICT);
        assertThat(refused.problemDetail().detail()).isNotBlank();
        assertThat(refused.retryAfter()).isNull();
    }

    private ClientTransport transport() {

        return new RestClientTransport(
            LocalServerRestClients.builder()
                .defaultHeader(AUTHORIZATION, "Bearer " + jwtTestFactory.mintForRoles(TEST_ROLES)),
            codec, Map.of(SERVICE, "http://localhost:" + port + "/api"));
    }

    /** Declares the guard the way an application would: a bean typed with what it guards. */
    @TestConfiguration(proxyBeanMethods = false)
    static class RefusingGuardConfig {

        @Bean
        WriteGuard<UUID, CompanyEntity> refusingNameGuard() {

            return attempt -> {

                if (attempt instanceof WriteAttempt.Create(CompanyEntity company)
                    && REFUSED_NAME.equals(company.getName())) {

                    throw new DuplicateNameException("company name already exists: " + company.getName());
                }
            };
        }
    }
}
