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

package dev.daymor.ultimanexus.jvm.example.spring.crud.application;

import java.util.function.Function;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import dev.daymor.ultimanexus.jvm.adapter.AdaptableResult;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit test for {@link CompanyInputAdapter}, covering the
 * exists-by-id output adapter's 200/404 response shaping and the
 * input-port wiring. The service collaborator is mocked and no
 * Spring context is started.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
final class CompanyInputAdapterTest {

    /** Mocked hexagonal service the adapter delegates every input port to. */
    @Mock
    private CompanyService companyService;

    private static ResponseEntity<?> resolveExists(final CompanyInputAdapter adapter, final boolean exists) {

        final AdaptableResult<ResponseEntity<?>, ResponseEntity<?>> result
            = adapter.existsByIdOutputAdapters().adapt(exists);
        return result.fold(Function.identity(), Function.identity());
    }

    @Test
    void shouldReturnOkWhenEntityExists() {

        final CompanyInputAdapter adapter = new CompanyInputAdapter(companyService);

        final ResponseEntity<?> response = resolveExists(adapter, true);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    @Test
    void shouldReturnNotFoundWhenEntityAbsent() {

        final CompanyInputAdapter adapter = new CompanyInputAdapter(companyService);

        final ResponseEntity<?> response = resolveExists(adapter, false);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void shouldDelegateEveryInputPortToTheService() {

        final CompanyInputAdapter adapter = new CompanyInputAdapter(companyService);

        assertThat(adapter.getInputPortSave()).isSameAs(companyService);
        assertThat(adapter.getInputPortFindById()).isSameAs(companyService);
        assertThat(adapter.getInputPortExistsById()).isSameAs(companyService);
        assertThat(adapter.getInputPortUpdateById()).isSameAs(companyService);
        assertThat(adapter.getInputPortDeleteById()).isSameAs(companyService);
    }
}
