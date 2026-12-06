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

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import org.jspecify.annotations.Nullable;

/**
 * A single-use token, spent by setting {@code consumedAt}: the row a
 * compare-and-set write races for.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@Entity
@Table(name = "conditional_token")
class ConditionalToken {

    /** The primary key. */
    @Id
    private UUID id;

    /** What the last write said. */
    @Column(name = "note")
    private String note;

    /** When the token was spent, or {@code null} while unspent. */
    @Column(name = "consumed_at")
    private @Nullable Instant consumedAt;

    /**
     * Creates a token.
     *
     * @param tokenId    the primary key.
     * @param tokenNote  what the write says.
     * @param consumedOn when the token was spent, or {@code null}.
     */
    ConditionalToken(final UUID tokenId, final String tokenNote, final @Nullable Instant consumedOn) {

        this.id = tokenId;
        this.note = tokenNote;
        this.consumedAt = consumedOn;
    }

    /** The no-argument constructor the persistence provider instantiates through. */
    protected ConditionalToken() {

        this(UUID.randomUUID(), "", null);
    }

    UUID getId() {

        return id;
    }

    String getNote() {

        return note;
    }

    @Nullable
    Instant getConsumedAt() {

        return consumedAt;
    }
}
