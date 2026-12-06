/*
 * Copyright (C) 2026 daymor.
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

package dev.daymor.ultimanexus.jvm.configuration.spring.ai.semanticsearch;

import java.io.Serial;

/**
 * The collection refused to scope a search for this caller; the endpoint answers {@code 401} for an anonymous caller
 * and {@code 403} for an authenticated one.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class SemanticAccessDeniedException extends RuntimeException {

    @Serial
    private static final long serialVersionUID = 1L;

    /** Whether the caller was authenticated. */
    private final boolean signedIn;

    /**
     * Creates the exception.
     *
     * @param authenticated whether the caller was authenticated.
     */
    public SemanticAccessDeniedException(final boolean authenticated) {

        super("The caller may not search this collection");
        this.signedIn = authenticated;
    }

    /**
     * Whether the caller was authenticated.
     *
     * @return {@code true} for a {@code 403}, {@code false} for a {@code 401}.
     */
    public boolean authenticated() {

        return signedIn;
    }
}
