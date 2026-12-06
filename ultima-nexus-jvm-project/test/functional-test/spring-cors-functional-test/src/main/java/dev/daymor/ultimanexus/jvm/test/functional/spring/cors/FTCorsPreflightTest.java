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

package dev.daymor.ultimanexus.jvm.test.functional.spring.cors;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;

/**
 * Functional test interface for CORS preflight responses.
 *
 * <p>
 * Provides default tests covering the preflight contract for an entity
 * carrying a per-entity {@code @Cors} overlay: a preflight {@code
 * OPTIONS} from an allowed origin returns 200 with the
 * {@code Access-Control-*} response headers populated and an
 * {@code Access-Control-Allow-Origin} that echoes the origin, while a
 * preflight from a disallowed origin is rejected with 403.
 * </p>
 *
 * {@snippet :
 * import org.springframework.boot.test.context.SpringBootTest;
 *
 * @SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
 * @AutoConfigureRestTestClient
 * class NotificationFT implements FTCorsPreflightTest {
 *
 *     @Override
 *     public String getCorsEnabledPath() {
 *
 *         return "/notifications";
 *     }
 *
 *     @Override
 *     public String corsAllowedOrigin() {
 *
 *         return "https://admin.example.com";
 *     }
 *
 *     // ... other template methods inherited from FTCorsTestBase
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FTCorsTestBase
 * @since  0.9.0
 */
public interface FTCorsPreflightTest extends FTCorsTestBase {

    /** Origin that is not configured as allowed — used by the rejection test. */
    String DISALLOWED_ORIGIN = "https://untrusted.invalid";

    /** Header probed by the preflight via {@code Access-Control-Request-Headers}. */
    String PREFLIGHT_REQUEST_HEADERS = "Content-Type";

    @Test
    @DisplayName("OPTIONS preflight from an allowed origin returns 200 echoing the origin")
    default void shouldAcceptPreflightFromAllowedOrigin() {

        // Act / Assert
        requestClient().options()
            .uri(getCorsEnabledPath())
            .header(HttpHeaders.ORIGIN, corsAllowedOrigin())
            .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, corsAllowedMethod())
            .exchange()
            .expectStatus()
            .isOk()
            .expectHeader()
            .valueEquals(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, corsAllowedOrigin());
    }

    @Test
    @DisplayName("OPTIONS preflight from an allowed origin emits Access-Control-Allow-Methods header")
    default void shouldIncludeAllowedMethodsHeader() {

        // Act / Assert
        requestClient().options()
            .uri(getCorsEnabledPath())
            .header(HttpHeaders.ORIGIN, corsAllowedOrigin())
            .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, corsAllowedMethod())
            .exchange()
            .expectHeader()
            .exists(HttpHeaders.ACCESS_CONTROL_ALLOW_METHODS);
    }

    @Test
    @DisplayName("OPTIONS preflight from an allowed origin emits Access-Control-Allow-Headers header")
    default void shouldIncludeAllowedHeadersHeader() {

        // Act / Assert
        requestClient().options()
            .uri(getCorsEnabledPath())
            .header(HttpHeaders.ORIGIN, corsAllowedOrigin())
            .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, corsAllowedMethod())
            .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, PREFLIGHT_REQUEST_HEADERS)
            .exchange()
            .expectHeader()
            .exists(HttpHeaders.ACCESS_CONTROL_ALLOW_HEADERS);
    }

    @Test
    @DisplayName("OPTIONS preflight from an allowed origin emits Access-Control-Max-Age header")
    default void shouldIncludeMaxAgeHeader() {

        // Act / Assert
        requestClient().options()
            .uri(getCorsEnabledPath())
            .header(HttpHeaders.ORIGIN, corsAllowedOrigin())
            .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, corsAllowedMethod())
            .exchange()
            .expectHeader()
            .exists(HttpHeaders.ACCESS_CONTROL_MAX_AGE);
    }

    @Test
    @DisplayName("OPTIONS preflight from a disallowed origin is rejected with 403")
    default void shouldRejectPreflightFromDisallowedOrigin() {

        // Act / Assert
        requestClient().options()
            .uri(getCorsEnabledPath())
            .header(HttpHeaders.ORIGIN, DISALLOWED_ORIGIN)
            .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, corsAllowedMethod())
            .exchange()
            .expectStatus()
            .isForbidden();
    }
}
