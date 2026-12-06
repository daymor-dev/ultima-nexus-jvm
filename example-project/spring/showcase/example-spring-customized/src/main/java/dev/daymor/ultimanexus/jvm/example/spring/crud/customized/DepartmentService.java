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

import dev.daymor.ultimanexus.jvm.annotation.GenerateService;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.service.readable.ServiceExistsById;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.service.readable.ServiceFindById;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.service.writable.ServiceDeleteById;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.service.writable.ServiceSave;

/**
 * Custom service extending framework services for selective
 * operations: save, findById, existsById, and deleteById.
 *
 * <p>
 * By extending {@link ServiceSave}, {@link ServiceFindById},
 * {@link ServiceExistsById}, and {@link ServiceDeleteById}, this
 * interface restricts the department aggregate to four operations.
 * The {@link ServiceExistsById} service is required as an implicit
 * dependency of {@link ServiceDeleteById}. The
 * {@link GenerateService} annotation generates
 * {@code DepartmentServiceImpl} that delegates to
 * {@link DepartmentOutputPort} and adds {@code @Transactional}
 * boundaries.
 * </p>
 *
 * {@snippet :
 * // The generated DepartmentServiceImpl provides:
 * // DepartmentEntity save(DepartmentEntity model)
 * // DepartmentEntity findById(UUID id)
 * // boolean existsById(UUID id)
 * // void deleteById(UUID id)
 * //
 * // Save and deleteById run in a read-write transaction;
 * // findById and existsById run in a read-only transaction.
 * }
 *
 * @author Malcolm Roz&eacute;
 * @see    ServiceSave
 * @see    ServiceFindById
 * @see    ServiceExistsById
 * @see    ServiceDeleteById
 * @since  0.9.0
 */
@GenerateService
public interface DepartmentService
    extends ServiceSave<UUID, DepartmentEntity>, ServiceFindById<UUID, DepartmentEntity>, ServiceExistsById<UUID>,
    ServiceDeleteById<UUID, DepartmentEntity> {

    /**
     * Returns the department output port for custom queries.
     *
     * @return the department output port
     */
    DepartmentOutputPort getDepartmentOutputPort();

    /**
     * Finds all departments matching the given title.
     *
     * @param  title the department title to search for
     * @return       all matching departments
     */
    default List<DepartmentEntity> findByTitle(final String title) {

        return getDepartmentOutputPort().findByTitle(title);
    }
}
