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

import dev.daymor.ultimanexus.jvm.annotation.GenerateOutputPort;
import dev.daymor.ultimanexus.jvm.application.port.output.readable.OutputPortExistsById;
import dev.daymor.ultimanexus.jvm.application.port.output.readable.OutputPortFindById;
import dev.daymor.ultimanexus.jvm.application.port.output.writable.OutputPortDeleteById;
import dev.daymor.ultimanexus.jvm.application.port.output.writable.OutputPortSave;

/**
 * Custom output port extending framework ports for selective
 * operations: save, findById, existsById, and deleteById.
 *
 * <p>
 * By extending {@link OutputPortSave}, {@link OutputPortFindById},
 * {@link OutputPortExistsById}, and {@link OutputPortDeleteById},
 * this interface declares the exact persistence contract for the
 * department aggregate. The {@link OutputPortExistsById} port is
 * required as an implicit dependency of
 * {@link OutputPortDeleteById}. The {@link GenerateOutputPort}
 * annotation generates {@code DepartmentOutputPortImpl} that
 * delegates to {@link DepartmentRepository}.
 * </p>
 *
 * {@snippet :
 * // The generated DepartmentOutputPortImpl provides:
 * //   DepartmentEntity save(DepartmentEntity model)
 * //   Optional<DepartmentEntity> findById(UUID id)
 * //   boolean existsById(UUID id)
 * //   void deleteById(UUID id)
 * }
 *
 * @author Malcolm Roz&eacute;
 * @see    OutputPortSave
 * @see    OutputPortFindById
 * @see    OutputPortExistsById
 * @see    OutputPortDeleteById
 * @since  0.9.0
 */
@GenerateOutputPort
public interface DepartmentOutputPort
    extends OutputPortSave<DepartmentEntity>, OutputPortFindById<UUID, DepartmentEntity>, OutputPortExistsById<UUID>,
    OutputPortDeleteById<UUID> {

    /**
     * Returns the department repository for custom queries.
     *
     * @return the department repository
     */
    DepartmentRepository getDepartmentRepository();

    /**
     * Finds all departments matching the given title.
     *
     * @param  title the department title to search for
     * @return       all matching departments
     */
    default List<DepartmentEntity> findByTitle(final String title) {

        return getDepartmentRepository().findByTitle(title);
    }
}
