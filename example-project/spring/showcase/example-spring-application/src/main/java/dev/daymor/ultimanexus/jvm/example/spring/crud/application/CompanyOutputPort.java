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

import java.util.Optional;
import java.util.UUID;

import org.springframework.stereotype.Component;

import dev.daymor.ultimanexus.jvm.application.port.output.readable.OutputPortExistsById;
import dev.daymor.ultimanexus.jvm.application.port.output.readable.OutputPortFindById;
import dev.daymor.ultimanexus.jvm.application.port.output.writable.OutputPortDeleteById;
import dev.daymor.ultimanexus.jvm.application.port.output.writable.OutputPortSave;
import dev.daymor.ultimanexus.jvm.application.port.output.writable.OutputPortUpdateById;

/**
 * Output port implementation that delegates persistence operations
 * to the {@link CompanyRepository}.
 *
 * <p>
 * {@code CompanyOutputPort} is the adapter between the application
 * layer's output port interfaces and the Spring Data JPA repository.
 * It implements the five output port contracts required by the
 * company CRUD operations: save, find-by-id, exists-by-id,
 * delete-by-id, and update-by-id. PATCH semantics are supplied by
 * {@link CompanyService} (which combines {@code findById} +
 * {@code save} with the per-entity {@code PatchApplier}) — the
 * output port itself stays free of patch-merge logic.
 * </p>
 *
 * {@snippet :
 *
 * @Autowired
 * private CompanyOutputPort outputPort;
 *
 * CompanyEntity entity = CompanyEntity.builder().name("Acme Corp").build();
 *
 * CompanyEntity saved = outputPort.save(entity);
 *
 * Optional<CompanyEntity> found = outputPort.findById(saved.getId());
 * }
 *
 * @author Malcolm Rozé
 * @see    CompanyRepository
 * @see    OutputPortSave
 * @see    OutputPortFindById
 * @since  0.9.0
 */
@Component
public class CompanyOutputPort
    implements OutputPortSave<CompanyEntity>, OutputPortFindById<UUID, CompanyEntity>, OutputPortExistsById<UUID>,
    OutputPortDeleteById<UUID>, OutputPortUpdateById<UUID, CompanyEntity> {

    /** The company repository. */
    private final CompanyRepository companyRepository;

    /**
     * Creates a new {@code CompanyOutputPort}.
     *
     * @param companyRepository the company repository
     */
    public CompanyOutputPort(final CompanyRepository companyRepository) {

        this.companyRepository = companyRepository;
    }

    @Override
    public boolean existsById(final UUID id) {

        return companyRepository.existsById(id);
    }

    @Override
    public Optional<CompanyEntity> findById(final UUID id) {

        return companyRepository.findById(id);
    }

    @Override
    public void deleteById(final UUID id) {

        companyRepository.deleteById(id);
    }

    @Override
    public CompanyEntity save(final CompanyEntity model) {

        return companyRepository.save(model);
    }

    @Override
    public CompanyEntity updateById(final UUID id, final CompanyEntity model) {

        return companyRepository.save(model.toBuilder().id(id).build());
    }
}
