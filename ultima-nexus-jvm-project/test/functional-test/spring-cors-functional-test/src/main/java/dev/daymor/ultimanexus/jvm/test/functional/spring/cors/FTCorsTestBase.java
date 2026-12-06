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

import dev.daymor.ultimanexus.jvm.test.functional.spring.FTTestBase;

/**
 * Base interface for CORS functional tests.
 *
 * <p>
 * Extends {@link FTTestBase} with template methods specific to CORS
 * preflight assertions: the CORS-enabled path, an origin the entity's
 * {@code @Cors(origins = ...)} configuration allows, and a method that
 * configuration permits. When a concrete test class implements multiple
 * CORS FT interfaces, these methods only need to be implemented once.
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
 *     @Override
 *     public String corsAllowedMethod() {
 *
 *         return "GET";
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
public interface FTCorsTestBase extends FTTestBase {

    /**
     * Returns the path of an endpoint that has CORS enabled. The
     * preflight test sends an {@code OPTIONS} request here and asserts
     * that the {@code Access-Control-*} response headers are present.
     *
     * @return A controller path with CORS enabled.
     */
    String getCorsEnabledPath();

    /**
     * Returns an origin the entity's {@code @Cors(origins = ...)}
     * configuration allows. The accepting preflight tests issue their
     * {@code OPTIONS} from this origin; the rejecting test uses an
     * origin that is not this one.
     *
     * @return An allowed cross-origin origin.
     */
    String corsAllowedOrigin();

    /**
     * Returns an HTTP method the entity's {@code @Cors(methods = ...)}
     * configuration permits — probed via the preflight's
     * {@code Access-Control-Request-Method} header.
     *
     * @return An allowed cross-origin request method.
     */
    String corsAllowedMethod();
}
