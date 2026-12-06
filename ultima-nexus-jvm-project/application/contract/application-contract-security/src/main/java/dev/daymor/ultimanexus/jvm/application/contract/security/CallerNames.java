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

import org.jspecify.annotations.Nullable;

/**
 * Names the authenticated subject behind a call, for the code a generated use case runs on the caller's behalf.
 *
 * {@snippet :
 *
 * String caller = CallerNames.of(accessorProvider.getIfAvailable());
 * }
 *
 * @author Malcolm Rozé
 * @see    SecurityContextAccessor
 * @since  0.9.0
 */
public final class CallerNames {

    private CallerNames() {

        // Not instantiable
    }

    /**
     * The name of the authenticated subject.
     *
     * @param  accessor the accessor reading the security context, {@code null} when the application has none.
     * @return          the subject's name, or {@code null} for an anonymous call or an application without
     *                  security.
     */
    public static @Nullable String of(final @Nullable SecurityContextAccessor accessor) {

        if (accessor == null) {

            return null;
        }
        return accessor.currentPrincipal().map(Principal::name).orElse(null);
    }
}
