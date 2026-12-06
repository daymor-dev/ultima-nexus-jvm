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

package dev.daymor.ultimanexus.jvm.processor.java.spring.file;

import java.util.Objects;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeName;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.java.spring.DomainTypes;

/**
 * Which callers reach the rows an attachment hangs off.
 *
 * <p>
 * An entity that is neither owned nor tenant-scoped is open: every caller the role matrix admits reaches every row,
 * and so its files. The rows of an entity declaring {@code @OwnedBy} or {@code @OwnedThrough} belong to a subject,
 * and those of a {@code @TenantScoped} entity to a tenant, so its file routes reach a row only through the entity's
 * own generated service, which narrows each read to the caller's owner scope and confines it to the caller's tenant;
 * {@link #scopedRows()} names that service and the model it reads.
 * </p>
 *
 * {@snippet :
 *
 * RowScope rows = RowScope.of(metadata);
 *
 * if (rows.scoped()) {
 *
 *     ClassName service = rows.scopedRows().service();
 * }
 * }
 *
 * @param  idType the entity's boxed id type.
 * @param  rows   the scoped entity's service, {@code null} when the entity is open.
 * @param  probe  an open entity's service, read only to tell a record that does not exist (404) from one that holds
 *                no file (204); {@code null} for a scoped entity, whose routes already read the row, and when the
 *                entity is not known.
 * @author        Malcolm Rozé
 * @since         0.9.0
 */
public record RowScope(TypeName idType, @Nullable ScopedRows rows, @Nullable ScopedRows probe) {

    /** The suffix of the entity's generated service. */
    private static final String SERVICE_SUFFIX = "Service";

    /**
     * Validates the components.
     *
     * @param idType the entity's boxed id type.
     * @param rows   the scoped entity's service, {@code null} when the entity is open.
     * @param probe  an open entity's service, or {@code null}.
     */
    public RowScope {

        Objects.requireNonNull(idType, "idType");
    }

    /**
     * The rows of an entity every caller the role matrix admits reaches.
     *
     * @param  idType the entity's boxed id type.
     * @return        the open scope.
     */
    public static RowScope open(final TypeName idType) {

        return new RowScope(idType, null, null);
    }

    /**
     * The scope an entity declares: open, or narrowed to the caller through its generated service when the entity
     * declares {@code @OwnedBy}, {@code @OwnedThrough} or {@code @TenantScoped}.
     *
     * @param  metadata the entity.
     * @return          the entity's scope.
     */
    public static RowScope of(final EntityMetadata metadata) {

        if (!metadata.owned() && !metadata.tenantScope().enabled()) {

            return new RowScope(metadata.boxedIdType(), null, rowsOf(metadata));
        }
        return new RowScope(metadata.boxedIdType(), rowsOf(metadata), null);
    }

    private static ScopedRows rowsOf(final EntityMetadata metadata) {

        return new ScopedRows(ClassName.get(metadata.packageName(), metadata.entitySimpleName() + SERVICE_SUFFIX),
            DomainTypes.domainOf(metadata), metadata.entitySimpleName(), metadata.owned());
    }

    /**
     * Whether the rows belong to a subject or a tenant, so every file route is narrowed to the caller.
     *
     * @return {@code true} for an owned or a tenant-scoped entity.
     */
    public boolean scoped() {

        return rows != null;
    }

    /**
     * The scoped entity's service, for a scoped entity.
     *
     * @return                       the scoped rows.
     * @throws IllegalStateException when the entity is open.
     */
    public ScopedRows scopedRows() {

        if (rows == null) {

            throw new IllegalStateException(
                "The entity declares neither an owner nor a tenant scope: its file routes are not scoped");
        }
        return rows;
    }

    /**
     * The generated service a scoped entity's file routes read the row through.
     *
     * <p>
     * The service confines every read of a tenant-scoped entity to the caller's tenant, on every store that accepts
     * the scope. For an owned entity it also narrows the read to the caller's owner scope, and a write reads the row
     * in the owner-only scope the entity's own update and delete use; a tenant-scoped entity without an owner reads
     * the row for a write exactly as for a read, in the caller's tenant.
     * </p>
     *
     * {@snippet :
     *
     * ClassName service = ClassName.get("com.example", "NoteService");
     *
     * ScopedRows rows = new ScopedRows(service, ClassName.get("com.example", "Note"), "Note", true);
     * }
     *
     * @param service    the entity's generated service.
     * @param model      the model the service reads, named by the not-found answer.
     * @param entityName the entity's simple name, under which its ownership policy is registered.
     * @param owned      whether the rows belong to a subject, so a write is narrowed to the owner-only scope.
     */
    public record ScopedRows(ClassName service, ClassName model, String entityName, boolean owned) {

    }
}
