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

package dev.daymor.ultimanexus.jvm.test.functional.spring.security.federated;

import java.net.URI;

import org.jspecify.annotations.Nullable;

/**
 * One response the {@link FederatedSignInBrowser} received, with its redirect
 * left unfollowed.
 *
 * {@snippet :
 *
 * BrowserResponse back = browser.signInThrough("google");
 * assertThat(back.redirectTarget().getPath()).isEqualTo("/api/notes");
 * }
 *
 * @param  url      The URL requested.
 * @param  status   The status answered.
 * @param  location Where a redirect points, resolved against {@code url}, or
 *                  {@code null} when the response is not a redirect.
 * @param  body     The body, empty for a redirect.
 * @author          Malcolm Rozé
 * @since           0.9.0
 */
public record BrowserResponse(URI url, int status, @Nullable URI location, String body) {

    /**
     * Where the redirect points.
     *
     * {@snippet :
     *
     * URI next = response.redirectTarget();
     * }
     *
     * @return                       The absolute redirect target.
     * @throws IllegalStateException When the response was not a redirect.
     */
    public URI redirectTarget() {

        if (location == null) {

            throw new IllegalStateException(
                "Expected a redirect from " + url + " but it answered " + status + ": " + body);
        }

        return location;
    }
}
