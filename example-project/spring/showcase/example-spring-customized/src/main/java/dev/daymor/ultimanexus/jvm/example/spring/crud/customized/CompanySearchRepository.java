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

package dev.daymor.ultimanexus.jvm.example.spring.crud.customized;

import java.util.List;

import org.springframework.stereotype.Repository;

/**
 * Custom repository extending the generated {@code CompanyRepository}
 * with a name-based search query.
 *
 * <p>
 * Extends the generated CRUD repository to add domain-specific
 * query methods. Spring Data JPA auto-derives the
 * {@link #findByName(String)} query from the method name.
 * </p>
 *
 * {@snippet :
 * // Inherits all generated CRUD from CompanyRepository:
 * // save, findById, existsById, deleteById
 * //
 * // Adds custom query: SELECT * FROM company WHERE name = ?
 * }
 *
 * @author Malcolm Rozé
 * @see    CompanySearchService
 * @since  0.9.0
 */
@Repository
public interface CompanySearchRepository extends CompanyRepository {

    /**
     * Finds all companies matching the given name.
     *
     * @param  name the company name to search for
     * @return      all matching companies, never {@code null}
     */
    List<CompanyEntity> findByName(String name);
}
