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

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * Custom service providing company search functionality.
 *
 * <p>
 * This hand-written service complements the generated CRUD stack
 * by adding a name-based search that flows through the custom
 * {@link CompanySearchRepository#findByName(String)} query.
 * </p>
 *
 * {@snippet :
 *
 * @Autowired
 * private CompanySearchService searchService;
 *
 * List<CompanyEntity> results = searchService.searchByName("Acme");
 * }
 *
 * @author Malcolm Rozé
 * @see    CompanySearchRepository
 * @see    CompanySearchController
 * @since  0.9.0
 */
@Service
@RequiredArgsConstructor
public class CompanySearchService {

    /** The custom company repository. */
    private final CompanySearchRepository companyCustomRepository;

    /**
     * Searches for companies matching the given name.
     *
     * @param  name the company name to search for
     * @return      all matching companies
     */
    public List<CompanyEntity> searchByName(final String name) {

        return companyCustomRepository.findByName(name);
    }
}
