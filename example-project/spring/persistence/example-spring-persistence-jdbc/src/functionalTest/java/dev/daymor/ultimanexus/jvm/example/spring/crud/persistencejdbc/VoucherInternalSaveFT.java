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

package dev.daymor.ultimanexus.jvm.example.spring.crud.persistencejdbc;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.client.RestTestClient;

import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Proves over HTTP that a voucher keeps the generated service save while its stack exposes no create: the custom
 * issuing endpoint saves through the service and the row is read back by the generated routes, whereas the generated
 * collection route refuses a {@code POST}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@Import(PostgresContainerTestConfig.class)
@TestPropertySource(properties = "ultima-nexus.security.filter-chain.enabled=false")
class VoucherInternalSaveFT {

    /** The generated vouchers collection. */
    private static final String VOUCHERS = "/api/vouchers";

    /** The custom issuing endpoint. */
    private static final String ISSUANCE = "/api/voucher-issuance";

    /** Types a JSON object body. */
    private static final ParameterizedTypeReference<Map<String, Object>> JSON_OBJECT
        = new ParameterizedTypeReference<>() {

        };

    /** Drives the running application over HTTP. */
    @Autowired
    private RestTestClient client;

    @Test
    void shouldSaveThroughTheServiceAndReadItBackThroughGeneratedRoutes() {

        final Map<String,
            Object> issued = client.post()
                .uri(ISSUANCE)
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"code\":\"SPRING-26\"}")
                .exchange()
                .expectStatus()
                .isCreated()
                .expectBody(JSON_OBJECT)
                .returnResult()
                .getResponseBody();

        assertThat(issued).isNotNull();
        final String id = String.valueOf(issued.get("id"));

        client.get()
            .uri(VOUCHERS + '/' + id)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath("$.code")
            .isEqualTo("SPRING-26");
        client.delete().uri(VOUCHERS + '/' + id).exchange().expectStatus().isNoContent();
    }

    @Test
    void shouldRefuseTheGeneratedCollectionCreate() {

        client.post()
            .uri(VOUCHERS)
            .contentType(MediaType.APPLICATION_JSON)
            .body("{\"code\":\"NOPE\"}")
            .exchange()
            .expectStatus()
            .isEqualTo(HttpStatus.METHOD_NOT_ALLOWED);
    }
}
