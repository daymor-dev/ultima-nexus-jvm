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

package dev.daymor.ultimanexus.jvm.test.functional.spring.conditional;

import dev.daymor.ultimanexus.jvm.test.functional.spring.FTTestBase;

/**
 * Parent base for RFC 7232 conditional-request functional test
 * interfaces.
 *
 * <p>
 * Extends {@link FTTestBase} with template methods specific to
 * resources whose generated controllers stamp validators
 * ({@code ETag}, {@code Last-Modified}) and honour preconditions
 * ({@code If-None-Match}, {@code If-Match},
 * {@code If-Modified-Since}, {@code If-Unmodified-Since}).
 * </p>
 *
 * <p>
 * Concrete test classes implement the seeding and mutation hooks
 * to drive a deterministic round-trip: persist an entity, fetch
 * its current validators, then re-request the resource with the
 * captured validators to assert 304 / 412 responses. The mutation
 * hook is used to bump the persisted version so weak revalidation
 * can be tested.
 * </p>
 *
 * {@snippet :
 * import org.springframework.boot.test.context.SpringBootTest;
 *
 * @SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
 * @AutoConfigureRestTestClient
 * @Import(PostgresContainerTestConfig.class)
 * class CompanyConditionalFT implements FTConditionalRequestTest {
 *
 *     @Override
 *     public String createAndPersistEntityReturningIdPath() {
 *
 *         // persist a fresh entity and return its id segment
 *     }
 *
 *     @Override
 *     public void mutateAndPersistEntity(String idPath) {
 *
 *         // update some field on the persisted entity so its
 *         // version / Last-Modified moves forward
 *     }
 *
 *     // ... other template methods
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FTTestBase
 * @since  0.9.0
 */
public interface FTConditionalRequestTestBase extends FTTestBase {

    /**
     * Persists a fresh entity and returns its id as a path segment
     * suitable for URL construction (e.g. UUID stringified).
     *
     * @return The persisted entity's id as a path segment.
     */
    String createAndPersistEntityReturningIdPath();

    /**
     * Mutates and persists the entity identified by {@code idPath}
     * so that its version field or {@code Last-Modified} timestamp
     * advances. Used to test that the previously-fetched
     * validators become stale.
     *
     * @param idPath The id path segment returned by
     *               {@link #createAndPersistEntityReturningIdPath()}.
     */
    void mutateAndPersistEntity(String idPath);
}
