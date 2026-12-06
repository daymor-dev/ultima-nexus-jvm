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

import org.springframework.stereotype.Repository;

import dev.daymor.ultimanexus.jvm.infrastructure.spring.data.readable.RepositoryExistsById;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.data.readable.RepositoryFindById;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.data.writable.RepositoryDeleteById;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.data.writable.RepositorySave;

/**
 * Spring Data JPA repository providing persistence operations for
 * {@link DepartmentEntity}.
 *
 * <p>
 * This repository aggregates the read and write repository interfaces
 * supplied by the Ultima Nexus framework, giving callers a single
 * dependency for all department database interactions. It exists
 * primarily to exercise the framework's repository test fixture
 * interfaces against a second entity type.
 * </p>
 *
 * {@snippet :
 * @Autowired
 * private DepartmentRepository departmentRepository;
 *
 * DepartmentEntity saved = departmentRepository.save(DepartmentEntity.builder().title("Engineering").build());
 *
 * departmentRepository.findById(saved.getId());
 * }
 *
 * @author Malcolm Rozé
 * @see    DepartmentEntity
 * @see    RepositorySave
 * @see    RepositoryFindById
 * @see    RepositoryExistsById
 * @see    RepositoryDeleteById
 * @since  0.9.0
 */
@Repository
public interface DepartmentRepository
    extends RepositorySave<UUID, DepartmentEntity>, RepositoryFindById<UUID, DepartmentEntity>,
    RepositoryExistsById<UUID, DepartmentEntity>, RepositoryDeleteById<UUID, DepartmentEntity> {}
