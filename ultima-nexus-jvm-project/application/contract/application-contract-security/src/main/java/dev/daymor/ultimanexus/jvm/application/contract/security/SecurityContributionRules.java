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

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * The resolved HTTP-route authorisation rules carried by a single
 * {@link EntitySecurityContribution}. Three role lists — one per
 * HTTP-verb category (read / write / delete) — plus an explicit
 * "requires authentication" flag for the bare-{@code @Secured}
 * case (every role list empty but every request must still be
 * authenticated).
 *
 * <p>
 * Each role list is normalised to an unmodifiable copy of its
 * input at construction time. Empty lists carry the semantic "no
 * specific role required for this category" — the auth gate
 * collapses to the {@code requiresAuthentication} flag when every
 * list is empty (matches bare {@code @Secured}), or to the
 * role-list disjunction when the list is non-empty (matches
 * {@code @Secured(writeRoles = "ADMIN")}).
 * </p>
 *
 * @param  readRoles              The roles granted access to read
 *                                verbs ({@code GET}, {@code HEAD},
 *                                {@code OPTIONS}). Empty means
 *                                "any authenticated principal" when
 *                                {@link #requiresAuthentication()}
 *                                is {@code true}, or "no rule" when
 *                                it is {@code false}.
 * @param  writeRoles             The roles granted access to write
 *                                verbs ({@code POST}, {@code PUT},
 *                                {@code PATCH}). Same semantics as
 *                                {@link #readRoles()}.
 * @param  deleteRoles            The roles granted access to
 *                                {@code DELETE}. Same semantics.
 * @param  requiresAuthentication Whether every request to the
 *                                controller's base path must be
 *                                authenticated, independent of
 *                                any role rule. Set when
 *                                {@code @Secured} is present;
 *                                false only when no
 *                                {@code @Secured} annotation
 *                                was found.
 * @author                        Malcolm Rozé
 * @see                           EntitySecurityContribution
 * @since                         0.9.0
 */
public record SecurityContributionRules(
    List<String> readRoles, List<String> writeRoles, List<String> deleteRoles, boolean requiresAuthentication) {

    /**
     * Canonical constructor enforcing defensive copies + non-null
     * lists.
     *
     * @param readRoles              the read role list
     * @param writeRoles             the write role list
     * @param deleteRoles            the delete role list
     * @param requiresAuthentication whether the entity requires
     *                               authentication
     */
    public SecurityContributionRules {

        readRoles = Collections.unmodifiableList(new ArrayList<>(Objects.requireNonNull(readRoles, "readRoles")));
        writeRoles = Collections.unmodifiableList(new ArrayList<>(Objects.requireNonNull(writeRoles, "writeRoles")));
        deleteRoles = Collections.unmodifiableList(new ArrayList<>(Objects.requireNonNull(deleteRoles, "deleteRoles")));
    }
}
