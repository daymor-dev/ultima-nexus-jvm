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

import java.nio.charset.StandardCharsets;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.client.RestTestClient;

import dev.daymor.ultimanexus.jvm.example.spring.crud.customized.security.AuthenticatedFtTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;

/**
 * End-to-end functional test pinning the
 * {@code @GenerateDto(dtoMapper = ...)} escape hatch on the
 * {@link Parcel} SINGLE-mode entity. The framework still emits the
 * generated {@code ParcelDto}, {@code ParcelModel},
 * {@code ParcelEntity}, and {@code ParcelEntityMapper}, but
 * skips emitting its own {@code ParcelDtoMapper} because the user
 * supplied {@link ParcelDtoMapperOverride} via the
 * {@code dtoMapper} attribute on {@link Parcel}'s
 * {@code @GenerateDto}.
 *
 * <p>
 * {@link ParcelDtoMapperOverride#toDto} deliberately uppercases
 * the label, so observing an uppercased label in the GET response
 * after POSTing a lowercase label proves the user-supplied bean —
 * and not a framework-generated one — is the bean the controller
 * actually invokes.
 * </p>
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
class ParcelMapperEscapeHatchFT {

    /** HTTP base path for the generated controller. */
    private static final String PARCELS_PATH = "/api/parcels";

    /** Single-resource path template. */
    private static final String PARCELS_BY_ID = PARCELS_PATH + "/{id}";

    /** Request-body key for the parcel label. */
    private static final String LABEL_KEY = "label";

    /** Initial parcel label — deliberately lowercase. */
    private static final String INITIAL_LABEL = "alpha";

    /** Expected label after the user mapper's Domain→DTO uppercase. */
    private static final String EXPECTED_DTO_LABEL = "ALPHA";

    /** JSON-path expression for the parcel label in the wire DTO. */
    private static final String LABEL_FIELD = "$.label";

    /** The injected web client. */
    @Autowired
    private RestTestClient client;

    @Test
    void shouldRouteThroughUserSuppliedDtoMapperOnGetUnderSingleMode() {

        final String id = createSprocket();

        client.get()
            .uri(PARCELS_BY_ID, id)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(LABEL_FIELD)
            .isEqualTo(EXPECTED_DTO_LABEL);
    }

    private String createSprocket() {

        final byte[] response = client.post()
            .uri(PARCELS_PATH)
            .contentType(MediaType.APPLICATION_JSON)
            .body(Map.of(LABEL_KEY, INITIAL_LABEL))
            .exchange()
            .expectStatus()
            .isCreated()
            .expectBody()
            .returnResult()
            .getResponseBody();
        return idFrom(new String(response, StandardCharsets.UTF_8));
    }

    private static String idFrom(final String json) {

        final int keyIndex = json.indexOf("\"id\"");
        final int colon = json.indexOf(':', keyIndex);
        final int firstQuote = json.indexOf('"', colon);
        final int secondQuote = json.indexOf('"', firstQuote + 1);
        return json.substring(firstQuote + 1, secondQuote);
    }
}
