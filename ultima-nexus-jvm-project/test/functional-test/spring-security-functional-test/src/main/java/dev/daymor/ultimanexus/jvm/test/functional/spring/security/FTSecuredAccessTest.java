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

package dev.daymor.ultimanexus.jvm.test.functional.spring.security;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;

/**
 * Functional test interface for {@code @Secured}-annotated
 * endpoints.
 *
 * <p>
 * Provides default tests covering the four standard outcomes of a
 * Spring Security-protected endpoint: 401 when the request is
 * unauthenticated, 403 when the authenticated principal lacks the
 * required role, 200 when the principal has the required role,
 * The cross-site-write property lives in {@code FTBearerWriteTest}
 * (writable module). The role-gated read check lives in {@link FTSecuredReadRoleTest}, mixed
 * in only for an entity that gates reads by role.
 * The Bearer-JWT path is exercised through the
 * {@link FTSecurityTestBase#createAuthenticatedClient(String)}
 * helper, which is expected to set the {@code Authorization}
 * header.
 * </p>
 *
 * {@snippet :
 * import org.springframework.boot.test.context.SpringBootTest;
 *
 * @SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
 * @AutoConfigureRestTestClient
 * class CompanyFT implements FTSecuredAccessTest {
 *
 *     @Override
 *     public String getRequiredRole() {
 *
 *         return "ROLE_USER";
 *     }
 *
 *     @Override
 *     public String getInsufficientRole() {
 *
 *         return "ROLE_GUEST";
 *     }
 *
 *     // ... other template methods inherited from FTSecurityTestBase
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FTSecurityTestBase
 * @since  0.9.0
 */
public interface FTSecuredAccessTest extends FTSecurityTestBase {

    /** An origin no application serves, as a forged cross-site request carries. */
    String FORGED_ORIGIN = "https://attacker.example";

    /** The ambient cookies a browser would attach to a forged request. */
    String FORGED_COOKIES = "JSESSIONID=forged; XSRF-TOKEN=forged";

    /**
     * Returns the role required to access the secured endpoint
     * under test.
     *
     * @return A role name (e.g. {@code "ROLE_USER"}).
     */
    String getRequiredRole();

    /**
     * Returns a role that is NOT sufficient to access the secured
     * endpoint, used to exercise the 403 path.
     *
     * @return A role name distinct from the required role.
     */
    String getInsufficientRole();

    @Test
    @DisplayName("Should return 401 when the request is unauthenticated")
    default void shouldReturn401WhenUnauthenticated() {

        // Act / Assert
        createClientWithoutAuth().get().uri(getBasePath()).exchange().expectStatus().isUnauthorized();
    }

    @Test
    @DisplayName("Should return 200 when the authenticated role is sufficient")
    default void shouldAllow200WithCorrectRole() {

        // Act / Assert
        createAuthenticatedClient(getRequiredRole()).get().uri(getBasePath()).exchange().expectStatus().isOk();
    }

    @Test
    @DisplayName("Should accept Bearer JWT carried in the Authorization header")
    default void shouldAcceptBearerTokenInAuthorizationHeader() {

        // Arrange
        final String token = getValidJwtToken(getRequiredRole());

        // Act / Assert
        getClient().get()
            .uri(getBasePath())
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
            .exchange()
            .expectStatus()
            .isOk();
    }
}
