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

package dev.daymor.ultimanexus.jvm.test.functional.spring.idempotency;

import dev.daymor.ultimanexus.jvm.test.functional.spring.FTTestBase;

/**
 * Parent base for {@code Idempotency-Key} functional test
 * interfaces.
 *
 * <p>
 * Extends {@link FTTestBase} with template methods specific to
 * write endpoints that participate in the framework's idempotent
 * POST workflow: a request body builder, a key supplier, and the
 * write endpoint's path. Concrete test classes implement these
 * once to drive the standard replay / collision assertions.
 * </p>
 *
 * {@snippet :
 * import org.springframework.boot.test.context.SpringBootTest;
 *
 * @SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
 * @AutoConfigureRestTestClient
 * @Import(PostgresContainerTestConfig.class)
 * class TagIdempotencyFT implements FTIdempotencyKeyTest {
 *
 *     @Override
 *     public String getBasePath() {
 *
 *         return "/tags";
 *     }
 *
 *     @Override
 *     public String createWriteRequestJson() {
 *
 *         return "{\"label\":\"" + UUID.randomUUID() + "\"}";
 *     }
 *
 *     @Override
 *     public String getIdempotencyKeyForRequest() {
 *
 *         return "test-key-" + System.nanoTime();
 *     }
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FTTestBase
 * @since  0.9.0
 */
public interface FTIdempotencyTestBase extends FTTestBase {

    /**
     * Returns a fresh JSON request body suitable for the write
     * endpoint under test. Each invocation should produce a
     * distinct-but-valid body so collision tests can compare
     * two different payloads.
     *
     * @return A JSON request body string.
     */
    String createWriteRequestJson();

    /**
     * Returns a fresh idempotency key suitable for use in the
     * {@code Idempotency-Key} request header. Each invocation
     * should produce a unique key.
     *
     * @return A fresh idempotency key.
     */
    String getIdempotencyKeyForRequest();
}
