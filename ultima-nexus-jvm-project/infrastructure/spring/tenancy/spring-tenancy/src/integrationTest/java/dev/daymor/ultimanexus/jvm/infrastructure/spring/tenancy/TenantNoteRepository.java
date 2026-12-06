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

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.CrudRepository;

/**
 * A repository with a JPQL query, which Spring Data checks by opening a session when it creates the repository.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public interface TenantNoteRepository extends CrudRepository<TenantNote, UUID> {

    /**
     * Finds the notes whose text matches.
     *
     * @param  text the exact text.
     * @return      the matching notes of the current tenant.
     */
    @Query("select n from TenantNote n where n.text = :text")
    List<TenantNote> findByTextQuery(String text);
}
