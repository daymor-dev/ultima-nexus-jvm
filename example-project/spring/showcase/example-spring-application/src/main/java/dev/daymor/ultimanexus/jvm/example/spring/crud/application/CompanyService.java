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

import java.util.UUID;

import org.springframework.stereotype.Service;

import dev.daymor.ultimanexus.jvm.application.port.output.readable.OutputPortExistsById;
import dev.daymor.ultimanexus.jvm.application.port.output.readable.OutputPortFindById;
import dev.daymor.ultimanexus.jvm.application.port.output.writable.OutputPortDeleteById;
import dev.daymor.ultimanexus.jvm.application.port.output.writable.OutputPortSave;
import dev.daymor.ultimanexus.jvm.application.port.output.writable.OutputPortUpdateById;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.service.readable.ServiceExistsById;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.service.readable.ServiceFindById;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.service.writable.ServiceDeleteById;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.service.writable.ServiceSave;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.service.writable.ServiceUpdateById;

/**
 * Spring-managed service providing CRUD operations for
 * {@link CompanyEntity}.
 *
 * <p>
 * {@code CompanyService} aggregates the five service interfaces from
 * the Ultima Nexus framework that cover the non-PATCH operations.
 * Each interface contributes a default implementation that delegates
 * to the corresponding output port, so this class only needs to
 * supply the port accessors and the model class. PATCH-by-id is not
 * wired here because the application example demonstrates the
 * hand-written hexagonal layout — the multi-strategy PATCH surface
 * is showcased by the annotation-driven example project, where the
 * processor generates the controller, adapter, applier, and parser
 * bean automatically.
 * </p>
 *
 * {@snippet :
 *
 * @Autowired
 * private CompanyService companyService;
 *
 * CompanyEntity entity = CompanyEntity.builder().name("Acme Corp").build();
 *
 * CompanyEntity saved = companyService.save(entity);
 *
 * CompanyEntity found = companyService.findById(saved.getId());
 * }
 *
 * @author Malcolm Rozé
 * @see    CompanyOutputPort
 * @see    ServiceSave
 * @see    ServiceFindById
 * @since  0.9.0
 */
@Service
public class CompanyService
    implements ServiceSave<UUID, CompanyEntity>, ServiceFindById<UUID, CompanyEntity>, ServiceExistsById<UUID>,
    ServiceUpdateById<UUID, CompanyEntity>, ServiceDeleteById<UUID, CompanyEntity> {

    /** The company output port. */
    private final CompanyOutputPort companyOutputPort;

    /**
     * Creates a new {@code CompanyService}.
     *
     * @param companyOutputPort the company output port
     */
    public CompanyService(final CompanyOutputPort companyOutputPort) {

        this.companyOutputPort = companyOutputPort;
    }

    @Override
    public OutputPortSave<CompanyEntity> getOutputPortSave() {

        return companyOutputPort;
    }

    @Override
    public OutputPortFindById<UUID, CompanyEntity> getOutputPortFindById() {

        return companyOutputPort;
    }

    @Override
    public OutputPortDeleteById<UUID> getOutputPortDeleteById() {

        return companyOutputPort;
    }

    @Override
    public OutputPortUpdateById<UUID, CompanyEntity> getOutputPortUpdateById() {

        return companyOutputPort;
    }

    @Override
    public OutputPortExistsById<UUID> getOutputPortExistsById() {

        return companyOutputPort;
    }

    @Override
    public Class<CompanyEntity> getModelClass() {

        return CompanyEntity.class;
    }
}
