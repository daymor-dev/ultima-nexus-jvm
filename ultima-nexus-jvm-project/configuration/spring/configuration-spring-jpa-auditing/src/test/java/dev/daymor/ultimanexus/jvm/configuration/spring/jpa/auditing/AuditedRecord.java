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

package dev.daymor.ultimanexus.jvm.configuration.spring.jpa.auditing;

import java.time.Instant;

import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.Id;

import org.jspecify.annotations.Nullable;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

/**
 * The one JPA entity of the auditing tests: Spring Data's
 * {@link AuditingEntityListener} stamps its creation date when the
 * auditing handler of the context is wired.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@Entity
@EntityListeners(AuditingEntityListener.class)
public class AuditedRecord {

    /** The identifier, assigned by the test. */
    @Id
    private @Nullable Long id;

    /** The creation instant, written by the auditing handler. */
    @CreatedDate
    private @Nullable Instant createdAt;

    /** Constructor JPA needs. */
    protected AuditedRecord() {

        // JPA instantiates the entity through this constructor and sets the fields itself.
    }

    /**
     * Creates a record with the given identifier.
     *
     * @param id the identifier.
     */
    public AuditedRecord(final long id) {

        this.id = id;
    }

    /**
     * Returns the identifier.
     *
     * @return the identifier, null before one is set.
     */
    public @Nullable Long getId() {

        return id;
    }

    /**
     * Returns the creation instant the auditing handler wrote.
     *
     * @return the instant, null when no auditing handler stamped the record.
     */
    public @Nullable Instant getCreatedAt() {

        return createdAt;
    }
}
