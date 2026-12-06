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

package dev.daymor.ultimanexus.jvm.test.functional.spring.client;

import org.jspecify.annotations.Nullable;

/**
 * The outcome of an exchange, independent of the stack that performed it.
 *
 * <p>
 * Spring models this as {@code EntityExchangeResult} once per stack — one in its servlet test
 * package, one in its reactive one — and the two are unrelated types. A test that names either is
 * pinned to that stack, so this restates the three accessors a functional test reads. The values
 * themselves are ordinary Spring HTTP types, which both stacks already share.
 * </p>
 *
 * {@snippet :
 * final HttpTestResult<byte[]> result
 *     = requestClient().get().uri("/api/orders").exchange().expectStatus().isOk().expectBody().returnResult();
 *
 * assertThat(result.getResponseHeaders().getFirst("X-Request-ID")).isNotBlank();
 * }
 *
 * @param  <T> The decoded body type.
 * @author     Malcolm Rozé
 * @see        HttpTestClient
 * @since      0.9.0
 */
public interface HttpTestResult<T> extends HttpTestExchange {

    /**
     * Returns the decoded response body, or {@code null} when the response carried none.
     *
     * {@snippet :
     *
     * final byte[] body = result.getResponseBody();
     * }
     *
     * @return The decoded body, or {@code null} for an empty response.
     */
    @Nullable
    T getResponseBody();
}
