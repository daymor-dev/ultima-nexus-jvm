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

package dev.daymor.ultimanexus.jvm.example.spring.crud.application.service;

import java.util.UUID;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.Transactional;

import dev.daymor.ultimanexus.jvm.example.spring.crud.application.CompanyEntity;
import dev.daymor.ultimanexus.jvm.example.spring.crud.application.CompanyOutputPort;
import dev.daymor.ultimanexus.jvm.example.spring.crud.application.CompanyService;
import dev.daymor.ultimanexus.jvm.example.spring.crud.application.CompanyStatus;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.service.readable.ServiceExistsById;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.service.readable.ServiceFindById;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.service.writable.ServiceDeleteById;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.service.writable.ServiceSave;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.service.writable.ServiceUpdateById;
import dev.daymor.ultimanexus.jvm.test.integration.spring.service.readable.ServiceExistsByIdTest;
import dev.daymor.ultimanexus.jvm.test.integration.spring.service.readable.ServiceFindByIdTest;
import dev.daymor.ultimanexus.jvm.test.integration.spring.service.writable.ServiceDeleteByIdTest;
import dev.daymor.ultimanexus.jvm.test.integration.spring.service.writable.ServiceSaveTest;
import dev.daymor.ultimanexus.jvm.test.integration.spring.service.writable.ServiceUpdateByIdTest;

/**
 * Integration test for {@link CompanyService} verifying find-by-ID,
 * exists-by-ID, save, update-by-ID, and delete-by-ID operations
 * with a real Spring context, JPA persistence, and the
 * {@link CompanyOutputPort} wired to a live database.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@DataJpaTest
@Transactional
@Import({
    CompanyService.class, CompanyOutputPort.class
})
class CompanyServiceIT
    implements ServiceFindByIdTest<UUID, CompanyEntity>, ServiceExistsByIdTest<UUID, CompanyEntity>,
    ServiceSaveTest<UUID, CompanyEntity>, ServiceUpdateByIdTest<UUID, CompanyEntity>,
    ServiceDeleteByIdTest<UUID, CompanyEntity> {

    /** Default company name for test entities. */
    private static final String COMPANY_NAME = "Acme";

    /** The service under test. */
    @Autowired
    private CompanyService service;

    /** The test entity manager for persisting test data. */
    @Autowired
    private TestEntityManager entityManager;

    @Override
    public ServiceFindById<UUID, CompanyEntity> getServiceFindById() {

        return service;
    }

    @Override
    public ServiceExistsById<UUID> getServiceExistsById() {

        return service;
    }

    @Override
    public ServiceSave<UUID, CompanyEntity> getServiceSave() {

        return service;
    }

    @Override
    public ServiceUpdateById<UUID, CompanyEntity> getServiceUpdateById() {

        return service;
    }

    @Override
    public ServiceDeleteById<UUID, CompanyEntity> getServiceDeleteById() {

        return service;
    }

    @Override
    public CompanyEntity createAndPersistEntity() {

        return entityManager
            .persistFlushFind(CompanyEntity.builder().name(COMPANY_NAME).status(CompanyStatus.ACTIVE).build());
    }

    @Override
    public CompanyEntity createEntityWithoutId() {

        return CompanyEntity.builder().name(COMPANY_NAME).status(CompanyStatus.ACTIVE).build();
    }

    @Override
    public CompanyEntity createEntityWithId(final UUID id) {

        return CompanyEntity.builder().id(id).name(COMPANY_NAME).status(CompanyStatus.ACTIVE).build();
    }

    @Override
    public CompanyEntity createModifiedEntity(final UUID id) {

        return CompanyEntity.builder().id(id).name("Updated").status(CompanyStatus.ACTIVE).version(0L).build();
    }

    @Override
    public UUID getNonExistentId() {

        return UUID.fromString("00000000-0000-0000-0000-000000000000");
    }
}
