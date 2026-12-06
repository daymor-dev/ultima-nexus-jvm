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
 * Service exposing the custom status-filtered query declared on
 * {@link CompanyAdvancedRepository}.
 *
 * <p>
 * This service sits beside the generated {@code CompanyService} and
 * provides the small slice of behaviour that the generated stack
 * cannot express. Downstream callers get a hand-written service
 * that delegates straight through to the custom repository.
 * </p>
 *
 * {@snippet :
 *
 * @Autowired
 * private CompanyAdvancedService advancedService;
 *
 * List<CompanyEntity> active = advancedService.findActiveOrderedByName();
 * }
 *
 * @author Malcolm Rozé
 * @see    CompanyAdvancedRepository
 * @see    CompanyAdvancedController
 * @since  0.9.0
 */
@Service
@RequiredArgsConstructor
public class CompanyAdvancedService {

    /** The advanced company repository. */
    private final CompanyAdvancedRepository companyAdvancedRepository;

    /**
     * Returns all companies with the given status ordered by name.
     *
     * @param  status the operational status to filter by
     * @return        matching companies ordered by name
     */
    public List<CompanyEntity> findByStatusOrderedByName(final CompanyStatus status) {

        return companyAdvancedRepository.findByStatusOrderedByName(status);
    }
}
