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

import java.util.List;
import java.util.Objects;

/**
 * The three per-category role lists extracted from {@code @Secured}.
 *
 * <p>
 * Grouped into a separate record so the parent {@link SecurityConfig}
 * stays within the framework's seven-component cap. Each list is
 * either empty (defer to the per-operation SpEL or to
 * {@code isAuthenticated()}) or carries the role names that may
 * perform the matching operation category.
 * </p>
 *
 * <p>
 * {@link #effectiveDeleteRoles()} implements the documented
 * inheritance rule: an empty {@code deleteRoles} falls back to
 * {@code writeRoles}.
 * </p>
 *
 * @param  readRoles   roles allowed to perform read operations
 * @param  writeRoles  roles allowed to perform write operations
 * @param  deleteRoles roles allowed to perform delete operations;
 *                     empty inherits from {@code writeRoles}
 * @author             Malcolm Rozé
 * @see                SecurityConfig
 * @since              0.9.0
 */
public record SecurityRoleMatrix(List<String> readRoles, List<String> writeRoles, List<String> deleteRoles) {

    /** Shared empty matrix returned by {@link #empty()}. */
    private static final SecurityRoleMatrix EMPTY = new SecurityRoleMatrix(List.of(), List.of(), List.of());

    /**
     * Canonical constructor performing null-validation and
     * defensively copying the role lists.
     *
     * @param readRoles   the read-operation roles
     * @param writeRoles  the write-operation roles
     * @param deleteRoles the delete-operation roles
     */
    public SecurityRoleMatrix {

        Objects.requireNonNull(readRoles, "readRoles");
        Objects.requireNonNull(writeRoles, "writeRoles");
        Objects.requireNonNull(deleteRoles, "deleteRoles");
        readRoles = List.copyOf(readRoles);
        writeRoles = List.copyOf(writeRoles);
        deleteRoles = List.copyOf(deleteRoles);
    }

    /**
     * Returns the empty matrix — every list is empty. A bare
     * {@code @Secured} produces this matrix; the codegen weave
     * falls back to {@code isAuthenticated()} for every operation.
     *
     * @return the shared empty matrix
     */
    public static SecurityRoleMatrix empty() {

        return EMPTY;
    }

    /**
     * Returns the effective delete-operation role list — falls back
     * to {@link #writeRoles()} when {@link #deleteRoles()} is empty.
     *
     * @return the effective delete-operation roles
     */
    public List<String> effectiveDeleteRoles() {

        if (deleteRoles.isEmpty()) {

            return writeRoles;
        }
        return deleteRoles;
    }

    /**
     * Returns {@code true} when every category list is empty — the
     * bare-{@code @Secured} shape.
     *
     * @return {@code true} for the empty matrix
     */
    public boolean isEmpty() {

        return readRoles.isEmpty() && writeRoles.isEmpty() && deleteRoles.isEmpty();
    }
}
