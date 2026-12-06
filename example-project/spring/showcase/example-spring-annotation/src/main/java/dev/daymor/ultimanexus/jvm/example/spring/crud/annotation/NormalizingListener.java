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

package dev.daymor.ultimanexus.jvm.example.spring.crud.annotation;

import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;

/**
 * JPA entity listener demonstrating
 * {@code @Persistence(listeners = ...)}.
 *
 * <p>
 * A listener is a plain Java class with lifecycle-callback methods
 * annotated {@code @PrePersist} / {@code @PostLoad} / etc. Each
 * callback method takes a single {@link Object} parameter — the
 * entity instance Hibernate is about to flush or has just loaded.
 * Keep the logic tight: simple field normalisation, transient-field
 * computation, or lightweight defaulting. Anything needing external
 * resources or heavy CPU belongs in the service layer, not in a
 * listener.
 * </p>
 *
 * <p>
 * 2026 guidance: entity-listener callbacks are invoked
 * <em>before</em> callbacks defined inside the entity class. This
 * keeps your entity records as clean POJOs and lets the listener be
 * unit-tested in isolation — no database needed.
 * </p>
 *
 * {@snippet :
 * @GenerateStack
 * @Persistence(listeners = NormalizingListener.class)
 * public record Article(@Nullable UUID id, String title, String body) {}
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public class NormalizingListener {

    /**
     * Example {@code @PrePersist} hook: trims leading / trailing
     * whitespace from the entity's string fields before the
     * {@code INSERT} runs. In a real project this would reflect on
     * the entity or cast to a shared base type.
     *
     * @param entity the entity being persisted
     */
    @PrePersist
    public void beforeInsert(final Object entity) {

        // Real implementations would normalise fields here.
    }

    /**
     * Example {@code @PreUpdate} hook: same normalisation as
     * {@link #beforeInsert(Object)}, but only runs when Hibernate
     * detects the managed entity is dirty.
     *
     * @param entity the entity being updated
     */
    @PreUpdate
    public void beforeUpdate(final Object entity) {

        // Real implementations would normalise fields here.
    }
}
