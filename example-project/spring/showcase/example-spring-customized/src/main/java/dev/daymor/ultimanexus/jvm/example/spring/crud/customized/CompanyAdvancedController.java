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
 * Controller exposing the advanced status-filtered company query.
 *
 * <p>
 * Complements the generated {@code CompanyController} by routing
 * {@code GET /companies/advanced/by-status?status=ACTIVE} to the
 * hand-written {@link CompanyAdvancedService}, which in turn calls
 * the custom JPQL query on
 * {@link CompanyAdvancedRepository}.
 * </p>
 *
 * {@snippet :
 * // GET /companies/advanced/by-status?status=ACTIVE
 * // -> CompanyAdvancedService.findByStatusOrderedByName(ACTIVE)
 * // -> CompanyAdvancedRepository.findByStatusOrderedByName(ACTIVE)
 * }
 *
 * @author Malcolm Rozé
 * @see    CompanyAdvancedService
 * @see    CompanyAdvancedRepository
 * @since  0.9.0
 */
@RestController
@RequestMapping("/companies/advanced")
@RequiredArgsConstructor
public class CompanyAdvancedController {

    /** The advanced company service. */
    private final CompanyAdvancedService companyAdvancedService;

    /**
     * Returns companies with the given status ordered by name.
     *
     * @param  status the operational status to filter by
     * @return        matching companies ordered by name
     */
    @GetMapping("/by-status")
    public ResponseEntity<List<CompanyEntity>> byStatus(@RequestParam final CompanyStatus status) {

        return ResponseEntity.ok(companyAdvancedService.findByStatusOrderedByName(status));
    }
}
