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

import org.springframework.http.ResponseEntity;

import dev.daymor.ultimanexus.jvm.adapter.input.readable.InputAdapterExistsById;
import dev.daymor.ultimanexus.jvm.adapter.input.readable.InputAdapterFindById;
import dev.daymor.ultimanexus.jvm.adapter.input.writable.InputAdapterDeleteById;
import dev.daymor.ultimanexus.jvm.adapter.input.writable.InputAdapterSave;
import dev.daymor.ultimanexus.jvm.annotation.GenerateInputAdapter;

/**
 * Custom input adapter extending framework adapters for selective
 * operations: save, findById, existsById, and deleteById.
 *
 * <p>
 * By extending {@link InputAdapterSave},
 * {@link InputAdapterFindById}, {@link InputAdapterExistsById},
 * and {@link InputAdapterDeleteById}, this interface defines the
 * adaptation contract for exactly four operations. The
 * {@link InputAdapterExistsById} adapter is required as an implicit
 * dependency of {@link InputAdapterDeleteById}. The
 * {@link GenerateInputAdapter} annotation generates
 * {@code DepartmentInputAdapterImpl} that converts between
 * {@link DepartmentEntity} and {@link ResponseEntity} using
 * {@code Adaptable} pipelines.
 * </p>
 *
 * <p>
 * The generated {@link DepartmentEntity} is used as both the
 * inbound and persistent type — no DTO-to-entity mapping needed.
 * </p>
 *
 * {@snippet :
 * // The generated DepartmentInputAdapterImpl provides:
 * //   ResponseEntity<?> save(DepartmentEntity input)
 * //   ResponseEntity<?> findById(UUID id)
 * //   ResponseEntity<?> existsById(UUID id)
 * //   ResponseEntity<?> deleteById(UUID id)
 * }
 *
 * @author Malcolm Roz&eacute;
 * @see    InputAdapterSave
 * @see    InputAdapterFindById
 * @see    InputAdapterExistsById
 * @see    InputAdapterDeleteById
 * @since  0.9.0
 */
@GenerateInputAdapter
public interface DepartmentInputAdapter
    extends InputAdapterSave<UUID, UUID, DepartmentEntity, DepartmentEntity, ResponseEntity<?>>,
    InputAdapterFindById<UUID, UUID, DepartmentEntity, ResponseEntity<?>>,
    InputAdapterExistsById<UUID, UUID, ResponseEntity<?>>,
    InputAdapterDeleteById<UUID, UUID, DepartmentEntity, ResponseEntity<?>> {

    /**
     * Returns the department service for custom queries.
     *
     * @return the department service
     */
    DepartmentService getDepartmentService();

    /**
     * Searches for departments matching the given title.
     *
     * @param  title the department title to search for
     * @return       matching departments as a response entity
     */
    default ResponseEntity<List<DepartmentEntity>> searchByTitle(final String title) {

        return ResponseEntity.ok(getDepartmentService().findByTitle(title));
    }
}
