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

package dev.daymor.ultimanexus.jvm.processor.common.security;

import java.util.Objects;

/**
 * Resolved per-operation Spring Expression Language overrides
 * extracted from the nested {@code @PreAuth} attribute of
 * {@code @Secured}.
 *
 * <p>
 * Each slot mirrors a canonical single-row CRUD operation; an
 * empty slot means "fall back to the role-based mapping" (which
 * itself falls back to {@code isAuthenticated()} on a bare
 * {@code @Secured}). Bulk and filtered variants inherit the
 * matching single-row slot at the codegen site — a {@code save}
 * expression covers {@code saveAll}; a {@code deleteById}
 * expression covers {@code deleteAllById} and
 * {@code deleteFiltered}.
 * </p>
 *
 * {@snippet :
 *
 * SecurityPreAuthConfig none = SecurityPreAuthConfig.none();
 *
 * SecurityPreAuthConfig tenantAware = new SecurityPreAuthConfig("", "",
 *     "hasRole('ADMIN') and #body.tenantId == " + "authentication.principal.tenantId", "", "", "");
 *
 * if (tenantAware.hasSave()) {
 *
 *     // emit @PreAuthorize(saveExpression()) on the save handler
 * }
 * }
 *
 * @param  findById   SpEL applied to {@code findById}; empty falls
 *                    back to the role mapping
 * @param  findAll    SpEL applied to every find-all variant
 * @param  save       SpEL applied to every save variant
 * @param  updateById SpEL applied to every update variant
 * @param  patchById  SpEL applied to every patch variant
 * @param  deleteById SpEL applied to every delete variant
 * @author            Malcolm Rozé
 * @see               dev.daymor.ultimanexus.jvm.annotation.PreAuth
 * @since             0.9.0
 */
public record SecurityPreAuthConfig(
    String findById, String findAll, String save, String updateById, String patchById, String deleteById) {

    /** Shared empty configuration returned by {@link #none()}. */
    private static final SecurityPreAuthConfig NONE = new SecurityPreAuthConfig("", "", "", "", "", "");

    /** Canonical constructor performing null-validation. */
    public SecurityPreAuthConfig {

        Objects.requireNonNull(findById, "findById");
        Objects.requireNonNull(findAll, "findAll");
        Objects.requireNonNull(save, "save");
        Objects.requireNonNull(updateById, "updateById");
        Objects.requireNonNull(patchById, "patchById");
        Objects.requireNonNull(deleteById, "deleteById");
    }

    /**
     * Returns the empty configuration — every slot is the empty
     * string. The codegen weave falls back to the role mapping for
     * every operation.
     *
     * @return the shared empty configuration
     */
    public static SecurityPreAuthConfig none() {

        return NONE;
    }

    /**
     * Returns {@code true} when at least one slot carries a
     * non-empty SpEL expression.
     *
     * @return {@code true} when at least one per-operation override
     *         is set
     */
    public boolean hasAnyExpression() {

        return hasFindById() || hasFindAll() || hasSave() || hasUpdateById() || hasPatchById() || hasDeleteById();
    }

    /**
     * Returns whether {@link #findById()} carries an expression.
     *
     * @return {@code true} when the slot is non-empty
     */
    public boolean hasFindById() {

        return !findById.isEmpty();
    }

    /**
     * Returns whether {@link #findAll()} carries an expression.
     *
     * @return {@code true} when the slot is non-empty
     */
    public boolean hasFindAll() {

        return !findAll.isEmpty();
    }

    /**
     * Returns whether {@link #save()} carries an expression.
     *
     * @return {@code true} when the slot is non-empty
     */
    public boolean hasSave() {

        return !save.isEmpty();
    }

    /**
     * Returns whether {@link #updateById()} carries an expression.
     *
     * @return {@code true} when the slot is non-empty
     */
    public boolean hasUpdateById() {

        return !updateById.isEmpty();
    }

    /**
     * Returns whether {@link #patchById()} carries an expression.
     *
     * @return {@code true} when the slot is non-empty
     */
    public boolean hasPatchById() {

        return !patchById.isEmpty();
    }

    /**
     * Returns whether {@link #deleteById()} carries an expression.
     *
     * @return {@code true} when the slot is non-empty
     */
    public boolean hasDeleteById() {

        return !deleteById.isEmpty();
    }
}
