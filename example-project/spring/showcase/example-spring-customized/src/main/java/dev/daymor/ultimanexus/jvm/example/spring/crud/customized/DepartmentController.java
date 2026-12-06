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
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import dev.daymor.ultimanexus.jvm.annotation.GenerateController;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.readable.MvcControllerExistsById;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.readable.MvcControllerFindById;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.writable.MvcControllerDeleteById;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.writable.MvcControllerSave;

/**
 * Custom controller extending framework MVC controllers for
 * selective operations and a custom search endpoint.
 *
 * <p>
 * The custom {@link #searchByTitle(String)} endpoint flows through
 * every hexagonal layer:
 * {@code DepartmentController}
 * &rarr; {@link DepartmentInputAdapter}
 * &rarr; {@link DepartmentService}
 * &rarr; {@link DepartmentOutputPort}
 * &rarr; {@link DepartmentRepository#findByTitle(String)}.
 * Each layer declares an abstract getter for its dependency,
 * which the generated Impl provides via constructor injection.
 * </p>
 *
 * {@snippet :
 * // Generated CRUD at /departments:
 * // POST /departments -> save
 * // GET /departments/{id} -> findById
 * // HEAD /departments/{id} -> existsById
 * // DELETE /departments/{id} -> deleteById
 * // Custom:
 * // GET /departments/search?title= -> searchByTitle
 * }
 *
 * @author Malcolm Rozé
 * @see    MvcControllerSave
 * @see    MvcControllerFindById
 * @see    MvcControllerExistsById
 * @see    MvcControllerDeleteById
 * @see    DepartmentInputAdapter
 * @since  0.9.0
 */
@GenerateController("/departments")
public interface DepartmentController
    extends MvcControllerSave<UUID, UUID, DepartmentEntity, DepartmentEntity>,
    MvcControllerFindById<UUID, UUID, DepartmentEntity>, MvcControllerExistsById<UUID, UUID, DepartmentEntity>,
    MvcControllerDeleteById<UUID, UUID, DepartmentEntity, DepartmentEntity> {

    /**
     * Returns the department input adapter for custom queries.
     *
     * @return the department input adapter
     */
    DepartmentInputAdapter getDepartmentInputAdapter();

    /**
     * Searches for departments by title.
     *
     * <p>
     * Flows through all layers: controller &rarr; input adapter
     * &rarr; service &rarr; output port &rarr; repository.
     * </p>
     *
     * @param  title the department title to search for
     * @return       matching departments
     */
    @GetMapping("/search")
    default ResponseEntity<List<DepartmentEntity>> searchByTitle(@RequestParam final String title) {

        return getDepartmentInputAdapter().searchByTitle(title);
    }
}
