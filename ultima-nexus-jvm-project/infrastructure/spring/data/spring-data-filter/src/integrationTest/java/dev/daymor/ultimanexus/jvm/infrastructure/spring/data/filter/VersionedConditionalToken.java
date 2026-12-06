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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.data.filter;

import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import org.jspecify.annotations.Nullable;

/**
 * The token under optimistic locking: its stored version must equal the
 * replacement's for a compare-and-set write to match.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@Entity
@Table(name = "conditional_versioned_token")
class VersionedConditionalToken {

    /** The primary key. */
    @Id
    private UUID id;

    /** What the last write said. */
    @Column(name = "note")
    private String note;

    /** The optimistic-locking version. */
    @Version
    private @Nullable Long version;

    /**
     * Creates a token.
     *
     * @param tokenId      the primary key.
     * @param tokenNote    what the write says.
     * @param tokenVersion the version the token was read at, or {@code null}
     *                     before its first insert.
     */
    VersionedConditionalToken(final UUID tokenId, final String tokenNote, final @Nullable Long tokenVersion) {

        this.id = tokenId;
        this.note = tokenNote;
        this.version = tokenVersion;
    }

    /** The no-argument constructor the persistence provider instantiates through. */
    protected VersionedConditionalToken() {

        this(UUID.randomUUID(), "", null);
    }

    UUID getId() {

        return id;
    }

    String getNote() {

        return note;
    }

    @Nullable
    Long getVersion() {

        return version;
    }
}
