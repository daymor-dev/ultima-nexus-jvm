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

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

/**
 * Custom repository demonstrating explicit JPQL
 * {@link Query @Query} methods on top of the generated
 * {@code CompanyRepository}.
 *
 * <p>
 * Where {@link CompanySearchRepository} shows Spring Data's
 * derived-query feature (method-name parsing), this repository
 * goes one step further by declaring an explicit JPQL query with
 * a named parameter and ordering clause that cannot be expressed
 * as a derived query. This is the customization path to reach for
 * when the generated CRUD and method-name derivation are not
 * expressive enough.
 * </p>
 *
 * {@snippet :
 *
 * // GET /companies/advanced/by-status?status=ACTIVE
 * List<CompanyEntity> active = companyAdvancedRepository.findByStatusOrderedByName(CompanyStatus.ACTIVE);
 * }
 *
 * @author Malcolm Rozé
 * @see    CompanyAdvancedService
 * @see    CompanyAdvancedController
 * @since  0.9.0
 */
@Repository
public interface CompanyAdvancedRepository extends CompanyRepository {

    /**
     * Returns all companies with the given status ordered by name
     * ascending. Uses an explicit JPQL query to combine filtering
     * and ordering in a single statement.
     *
     * @param  status the operational status to filter by
     * @return        matching companies ordered by name
     */
    @Query("SELECT c FROM CompanyEntity c WHERE c.status = :status ORDER BY c.name ASC")
    List<CompanyEntity> findByStatusOrderedByName(@Param("status") CompanyStatus status);
}
