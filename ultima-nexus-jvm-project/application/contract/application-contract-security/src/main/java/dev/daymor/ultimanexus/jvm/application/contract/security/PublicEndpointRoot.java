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

package dev.daymor.ultimanexus.jvm.application.contract.security;

/**
 * What the paths of a {@link PublicEndpointContribution} are relative to.
 *
 * <p>
 * Most public routes belong to the API — a sign-in endpoint, a webhook
 * receiver — and are written without the API prefix so that changing the
 * prefix never breaks them. A few routes are not the API's at all: the ones a
 * browser or an external party reaches at a fixed address, such as the OAuth2
 * authorization and callback endpoints a provider redirects to. Those must be
 * opened exactly where they are served, whatever the prefix is.
 * </p>
 *
 * {@snippet :
 *
 * String prefix = PublicEndpointRoot.APPLICATION_ROOT.prefix("/api"); // ""
 *
 * String api = PublicEndpointRoot.API_PREFIX.prefix("/api");          // "/api"
 * }
 *
 * @author Malcolm Rozé
 * @see    PublicEndpointContribution
 * @since  0.9.0
 */
public enum PublicEndpointRoot {

    /** The paths are relative to the application's API prefix. */
    API_PREFIX,

    /** The paths are absolute, served at the application root. */
    APPLICATION_ROOT;

    /**
     * The prefix to prepend to a path declared relative to this root.
     *
     * {@snippet :
     *
     * String pattern = contribution.root().prefix(apiPrefix) + path;
     * }
     *
     * @param  apiPrefix The application's API prefix, or the empty string
     *                   when the API is mounted at the root.
     * @return           {@code apiPrefix} for {@link #API_PREFIX}, the empty
     *                   string for {@link #APPLICATION_ROOT}.
     */
    public String prefix(final String apiPrefix) {

        return switch (this) {

            case API_PREFIX -> apiPrefix;
            case APPLICATION_ROOT -> "";
        };
    }
}
