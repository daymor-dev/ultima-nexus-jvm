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

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;

/**
 * Unit test for the customization {@link CompanyAdvancedService},
 * a thin orchestrator delegating a status-ordered query to its custom
 * repository. The repository is mocked, so the test runs with no
 * Spring context and proves the service forwards the call and returns
 * the repository result unchanged.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
final class CompanyAdvancedServiceTest {

    /** Mocked advanced company repository. */
    @Mock
    private CompanyAdvancedRepository companyAdvancedRepository;

    /** Service under test with the mocked repository injected. */
    @InjectMocks
    private CompanyAdvancedService companyAdvancedService;

    @Test
    void shouldReturnRepositoryResultWhenFindingByStatusOrderedByName() {

        final List<CompanyEntity> expected = List.of();
        given(companyAdvancedRepository.findByStatusOrderedByName(CompanyStatus.ACTIVE)).willReturn(expected);

        final List<CompanyEntity> result = companyAdvancedService.findByStatusOrderedByName(CompanyStatus.ACTIVE);

        assertThat(result).isSameAs(expected);
        then(companyAdvancedRepository).should().findByStatusOrderedByName(CompanyStatus.ACTIVE);
    }
}
