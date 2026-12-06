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

/**
 * Functional test interface for a role-gated read: a principal whose role
 * is insufficient is answered 403.
 *
 * <p>
 * The generator mixes this suite in only for an entity that declares read
 * roles. A resource restricting only writes (or using field-level
 * authorization) leaves reads open to any authenticated principal, so it
 * does not get this suite.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    FTSecuredAccessTest
 * @since  0.9.0
 */
public interface FTSecuredReadRoleTest extends FTSecurityTestBase {

    /**
     * Returns a role that is NOT sufficient to access the secured endpoint,
     * used to exercise the 403 path.
     *
     * @return A role name distinct from the required role.
     */
    String getInsufficientRole();

    @Test
    @DisplayName("Should return 403 when the authenticated role is insufficient")
    default void shouldReturn403WhenRoleInsufficient() {

        // Act / Assert
        createAuthenticatedClient(getInsufficientRole()).get()
            .uri(getBasePath())
            .exchange()
            .expectStatus()
            .isForbidden();
    }
}
