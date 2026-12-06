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

import dev.daymor.ultimanexus.jvm.test.functional.spring.FTTestBase;
import dev.daymor.ultimanexus.jvm.test.functional.spring.client.HttpTestClient;

/**
 * Base interface for Spring Security functional tests.
 *
 * <p>
 * Extends {@link FTTestBase} with template methods specific to
 * authentication: building authenticated clients for a given
 * role, building unauthenticated clients, and minting Bearer
 * JWTs for header-based authentication. When a concrete test
 * class implements multiple security FT interfaces, these
 * methods only need to be implemented once.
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
 *     public HttpTestClient createAuthenticatedClient(String role) {
 *
 *         return getClient().mutate().defaultHeader("Authorization", "Bearer " + getValidJwtToken(role)).build();
 *     }
 *
 *     @Override
 *     public HttpTestClient createClientWithoutAuth() {
 *
 *         return getClient();
 *     }
 *
 *     @Override
 *     public String getValidJwtToken(String role) {
 *
 *         return jwtTestFactory.mintForRole(role);
 *     }
 *
 *     // ... other template methods inherited from FTTestBase
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FTTestBase
 * @since  0.9.0
 */
public interface FTSecurityTestBase extends FTTestBase {

    /**
     * Returns a {@link HttpTestClient} pre-configured to send an
     * {@code Authorization: Bearer <token>} header for a principal
     * carrying the given role.
     *
     * @param  role The required role (e.g. {@code "ROLE_USER"} or
     *              {@code "USER"}).
     * @return      An authenticated HttpTestClient.
     */
    HttpTestClient createAuthenticatedClient(String role);

    /**
     * Returns a {@link HttpTestClient} that sends no authentication
     * credentials. Typically the bare instance returned by
     * {@link #getClient()}.
     *
     * @return An unauthenticated HttpTestClient.
     */
    HttpTestClient createClientWithoutAuth();

    /**
     * Mints a valid JWT for a principal carrying the given role.
     *
     * @param  role The role to embed in the token's claims.
     * @return      A signed JWT suitable for the
     *              {@code Authorization: Bearer} header.
     */
    String getValidJwtToken(String role);
}
