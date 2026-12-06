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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.tenancy;

import java.io.Serial;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import org.hibernate.annotations.SQLDelete;
import org.hibernate.annotations.SQLRestriction;
import org.hibernate.annotations.TenantId;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * A row-level tenant-scoped, restorable entity mapped the way the processor maps one: a {@code @TenantId} column and
 * the mapped {@code deleted} column with {@code @SQLDelete} and {@code @SQLRestriction}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@Entity
@Table(name = RestorableMemo.TABLE)
@SQLDelete(sql = "update " + RestorableMemo.TABLE + " set deleted = true where id = ?")
@SQLRestriction("deleted = false")
public class RestorableMemo implements Identifiable<UUID> {

    /** The table. */
    static final String TABLE = "restorable_memo";

    @Serial
    private static final long serialVersionUID = 1L;

    /** The primary key. */
    @Id
    private UUID id;

    /** The tenant owning the row, set by Hibernate on persist. */
    @TenantId
    @Column(name = "tenant_id")
    private @Nullable String tenantId;

    /** The text. */
    @Column(name = "text")
    private String text;

    /** Whether the row is soft-deleted. */
    @Column(name = "deleted")
    private boolean deleted;

    /**
     * Creates a memo.
     *
     * @param memoId   the primary key.
     * @param memoText the text.
     */
    RestorableMemo(final UUID memoId, final String memoText) {

        this.id = memoId;
        this.text = memoText;
    }

    /** The no-argument constructor the persistence provider instantiates through. */
    protected RestorableMemo() {

        this(UUID.randomUUID(), "");
    }

    @Override
    public UUID getId() {

        return id;
    }

    /**
     * Returns the text.
     *
     * @return the text.
     */
    String getText() {

        return text;
    }

    /**
     * Returns whether the row is soft-deleted.
     *
     * @return {@code true} once deleted and not restored.
     */
    boolean isDeleted() {

        return deleted;
    }
}
