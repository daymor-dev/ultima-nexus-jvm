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
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Hand-written controller demonstrating the full custom flow
 * from controller to repository.
 *
 * <p>
 * This controller complements the generated CRUD endpoints by
 * providing a name-based search that flows through
 * {@link CompanySearchService} down to the custom
 * {@link CompanySearchRepository#findByName(String)} query.
 * </p>
 *
 * <p>
 * Custom flow: {@code CompanySearchController}
 * &rarr; {@link CompanySearchService}
 * &rarr; {@link CompanySearchRepository#findByName(String)}
 * </p>
 *
 * {@snippet :
 * // GET /companies/search?name=Acme
 * // -> CompanySearchService.searchByName("Acme")
 * // -> CompanySearchRepository.findByName("Acme")
 * }
 *
 * @author Malcolm Rozé
 * @see    CompanySearchService
 * @see    CompanySearchRepository
 * @since  0.9.0
 */
@RestController
@RequestMapping("/companies")
@RequiredArgsConstructor
public class CompanySearchController {

    /** The company search service. */
    private final CompanySearchService companySearchService;

    /**
     * Searches for companies by name.
     *
     * @param  name the company name to search for
     * @return      matching companies
     */
    @GetMapping("/search")
    public ResponseEntity<List<CompanyEntity>> searchByName(@RequestParam final String name) {

        return ResponseEntity.ok(companySearchService.searchByName(name));
    }
}
