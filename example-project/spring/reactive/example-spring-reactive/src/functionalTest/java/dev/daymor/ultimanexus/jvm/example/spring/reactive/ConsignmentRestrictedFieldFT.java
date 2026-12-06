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

package dev.daymor.ultimanexus.jvm.example.spring.reactive;

import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.annotation.MaskStrategy;
import dev.daymor.ultimanexus.jvm.application.contract.security.RestrictedFieldRegistry;
import dev.daymor.ultimanexus.jvm.application.contract.security.RuntimeRestrictedFieldConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.JwtTestFactory;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.SecuredFtTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Proves a write refused by the restricted-field guard answers, on WebFlux, with the same {@code 403} and a
 * problem detail naming the field the blocking stack gives.
 *
 * <p>
 * The processor rejects per-field authorization on a reactive entity, so the refusal is driven through a probe
 * endpoint whose request type is registered with the same registry the generated stacks use. The guard
 * refuses while the body is being decoded, so the reactive codec wraps the refusal in its own decoding
 * exception; unless the handler unwraps it the caller reads a generic {@code 400} and cannot tell which field
 * was refused.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import({
    PostgresContainerTestConfig.class, SecuredFtTestConfig.class, ConsignmentRestrictedFieldFT.ProbeConfig.class,
    ConsignmentRestrictedFieldFT.CustomsProbeController.class
})
class ConsignmentRestrictedFieldFT {

    /** The probe path, mapped without the API prefix the WebFlux configurer prepends. */
    private static final String PROBE = "/api/customs-probe";

    /** The restricted property. */
    private static final String NOTE = "note";

    /** The role every caller here holds. */
    private static final String USER = "USER";

    /** The role allowed to write the restricted property. */
    private static final String AUDITOR = "AUDITOR";

    /** The randomly assigned reactive server port. */
    @LocalServerPort
    private int port;

    /** Mints the bearer token each scenario's caller presents. */
    @Autowired
    private JwtTestFactory jwtTestFactory;

    @Test
    void shouldRefuseTheRestrictedWriteAsForbiddenNamingTheField() {

        AuthenticatedWebTestClients.boundTo(port, jwtTestFactory, USER, "ADMIN")
            .post()
            .uri(PROBE)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(Map.of(NOTE, "held"))
            .exchange()
            .expectStatus()
            .isForbidden()
            .expectBody()
            .jsonPath("$.title")
            .isEqualTo("restricted_field_write")
            .jsonPath("$.detail")
            .value(String.class, detail -> assertThat(detail).contains(NOTE));
    }

    @Test
    void shouldAcceptTheWriteFromAnAuditor() {

        AuthenticatedWebTestClients.boundTo(port, jwtTestFactory, USER, AUDITOR)
            .post()
            .uri(PROBE)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(Map.of(NOTE, "cleared"))
            .exchange()
            .expectStatus()
            .isOk();
    }

    /**
     * The request body whose {@code note} only an auditor may write.
     *
     * @param note the restricted value.
     */
    record CustomsNote(String note) {}

    /**
     * Echoes an accepted body, so a pass proves the decode went through.
     */
    @RestController
    static class CustomsProbeController {

        @PostMapping("/customs-probe")
        Mono<Map<String, String>> accept(@RequestBody final CustomsNote body) {

            return Mono.just(Map.of(NOTE, body.note()));
        }
    }

    /**
     * Registers the probe's restriction with the registry the deserializer consults.
     */
    @TestConfiguration(proxyBeanMethods = false)
    static class ProbeConfig {

        @Bean
        @Primary
        RestrictedFieldRegistry probeRegistry() {

            return dtoType -> {

                if (!CustomsNote.class.equals(dtoType)) {

                    return Map.of();
                }
                return Map.of(NOTE,
                    new RuntimeRestrictedFieldConfig(Set.of(AUDITOR), false, true, MaskStrategy.EXCLUDE));
            };
        }
    }
}
