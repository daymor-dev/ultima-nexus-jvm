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
import java.util.UUID;

import dev.daymor.ultimanexus.jvm.annotation.GenerateRepository;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.data.readable.RepositoryExistsById;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.data.readable.RepositoryFindById;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.data.writable.RepositoryDeleteById;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.data.writable.RepositorySave;

/**
 * Custom repository extending framework CRUD fragments for
 * selective operations: save, findById, existsById, and deleteById.
 *
 * <p>
 * By extending {@link RepositorySave}, {@link RepositoryFindById},
 * {@link RepositoryExistsById}, and {@link RepositoryDeleteById},
 * this interface declares exactly which Spring Data operations the
 * department aggregate supports. The {@link RepositoryExistsById}
 * fragment is required as an implicit dependency of
 * {@link RepositoryDeleteById}. The {@link GenerateRepository}
 * annotation generates {@code DepartmentRepositoryImpl} that extends
 * this interface and is automatically discovered by Spring Data JPA.
 * </p>
 *
 * <p>
 * The custom {@link #findByTitle(String)} method demonstrates
 * adding domain-specific queries alongside generated CRUD.
 * </p>
 *
 * {@snippet :
 * // The generated DepartmentRepositoryImpl inherits:
 * //   DepartmentEntity save(DepartmentEntity entity)
 * //   Optional<DepartmentEntity> findById(UUID id)
 * //   boolean existsById(UUID id)
 * //   void deleteById(UUID id)
 * // Custom query derived by Spring Data:
 * //   List<DepartmentEntity> findByTitle(String title)
 * }
 *
 * @author Malcolm Roz&eacute;
 * @see    RepositorySave
 * @see    RepositoryFindById
 * @see    RepositoryExistsById
 * @see    RepositoryDeleteById
 * @since  0.9.0
 */
@GenerateRepository
public interface DepartmentRepository
    extends RepositorySave<UUID, DepartmentEntity>, RepositoryFindById<UUID, DepartmentEntity>,
    RepositoryExistsById<UUID, DepartmentEntity>, RepositoryDeleteById<UUID, DepartmentEntity> {

    /**
     * Finds all departments matching the given title.
     *
     * <p>
     * Spring Data JPA derives the query from the method name.
     * </p>
     *
     * @param  title the department title to search for
     * @return       all matching departments, never {@code null}
     */
    List<DepartmentEntity> findByTitle(String title);
}
