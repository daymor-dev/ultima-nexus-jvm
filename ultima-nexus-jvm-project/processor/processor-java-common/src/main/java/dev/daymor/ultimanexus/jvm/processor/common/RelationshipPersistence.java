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

package dev.daymor.ultimanexus.jvm.processor.common;

import java.util.List;

/**
 * Persistence-level configuration for a JPA relationship —
 * cascade operations, orphan removal, and join-column / join-
 * table choices.
 *
 * {@snippet :
 *
 * RelationshipPersistence persistence = new RelationshipPersistence(true, List.of("ALL"), "company_id", false);
 * }
 *
 * @param  orphanRemoval whether orphan removal is enabled
 * @param  cascade       the cascade operations (defensive copy)
 * @param  joinColumn    the join column name, or empty for
 *                       auto-derivation
 * @param  joinTable     whether to use a direct join table for
 *                       {@code @ManyToMany}
 * @author               Malcolm Rozé
 * @since                0.9.0
 */
public record RelationshipPersistence(
    boolean orphanRemoval, List<String> cascade, String joinColumn, boolean joinTable) {

    /**
     * Creates a persistence config with a defensive copy of the
     * cascade list.
     *
     * @param orphanRemoval whether orphan removal is enabled
     * @param cascade       the cascade operations
     * @param joinColumn    the join column name
     * @param joinTable     whether to use a direct join table
     */
    public RelationshipPersistence {

        cascade = List.copyOf(cascade);
    }
}
