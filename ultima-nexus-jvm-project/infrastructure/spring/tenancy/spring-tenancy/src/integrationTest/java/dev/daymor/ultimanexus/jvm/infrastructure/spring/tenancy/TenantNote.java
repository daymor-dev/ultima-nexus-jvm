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

import java.util.UUID;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import org.hibernate.annotations.TenantId;
import org.jspecify.annotations.Nullable;

/**
 * A tenant-scoped row, as the generator emits one for a {@code @TenantScoped} entity.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@Entity
@Table(name = "tenant_note")
public class TenantNote {

    /** The row identifier. */
    @Id
    private UUID id;

    /** The tenant Hibernate fills on insert and filters every read by. */
    @TenantId
    @Nullable
    private String tenantId;

    /** The note text. */
    private String text;

    /** For Hibernate. */
    protected TenantNote() {

        this(UUID.randomUUID(), "");
    }

    /**
     * Creates a note.
     *
     * @param id   the row identifier.
     * @param text the note text.
     */
    public TenantNote(final UUID id, final String text) {

        this.id = id;
        this.text = text;
    }

    /**
     * Returns the row identifier.
     *
     * @return the identifier.
     */
    public UUID getId() {

        return id;
    }

    /**
     * Returns the tenant the row was written under.
     *
     * @return the tenant, filled by Hibernate on insert.
     */
    public @Nullable String getTenantId() {

        return tenantId;
    }

    /**
     * Returns the note text.
     *
     * @return the text.
     */
    public String getText() {

        return text;
    }
}
