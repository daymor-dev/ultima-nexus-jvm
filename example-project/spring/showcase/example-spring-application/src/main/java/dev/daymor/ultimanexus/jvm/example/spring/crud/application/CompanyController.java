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
import java.util.function.Predicate;

import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import dev.daymor.ultimanexus.jvm.adapter.input.readable.InputAdapterExistsById;
import dev.daymor.ultimanexus.jvm.adapter.input.readable.InputAdapterFindById;
import dev.daymor.ultimanexus.jvm.adapter.input.writable.InputAdapterDeleteById;
import dev.daymor.ultimanexus.jvm.adapter.input.writable.InputAdapterSave;
import dev.daymor.ultimanexus.jvm.adapter.input.writable.InputAdapterUpdateById;
import dev.daymor.ultimanexus.jvm.application.contract.readable.VersionSnapshot;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.readable.MvcControllerExistsById;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.readable.MvcControllerFindById;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.writable.MvcControllerDeleteById;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.writable.MvcControllerSave;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.writable.MvcControllerUpdateById;

/**
 * REST controller exposing CRUD endpoints for the company resource.
 *
 * <p>
 * {@code CompanyController} implements the five MVC controller
 * interfaces from the Ultima Nexus framework that cover the
 * non-PATCH operations, each providing a default endpoint
 * implementation that delegates to the corresponding
 * {@link CompanyInputAdapter} method. The controller is mapped to
 * {@code /companies} and produces / consumes JSON. PATCH is
 * showcased by the annotation example project.
 * </p>
 *
 * {@snippet :
 * // POST /companies -> save
 * // GET /companies/{id} -> findById
 * // HEAD /companies/{id} -> existsById
 * // PUT /companies/{id} -> updateById
 * // DELETE /companies/{id} -> deleteById
 * }
 *
 * @author Malcolm Rozé
 * @see    CompanyInputAdapter
 * @see    MvcControllerSave
 * @see    MvcControllerFindById
 * @since  0.9.0
 */
@RestController
@RequestMapping("/companies")
@RequiredArgsConstructor
public class CompanyController
    implements MvcControllerSave<UUID, UUID, CompanyEntity, CompanyEntity>,
    MvcControllerFindById<UUID, UUID, CompanyEntity>, MvcControllerExistsById<UUID, UUID, CompanyEntity>,
    MvcControllerUpdateById<UUID, UUID, CompanyEntity, CompanyEntity>,
    MvcControllerDeleteById<UUID, UUID, CompanyEntity, CompanyEntity> {

    /** The company input adapter. */
    private final CompanyInputAdapter companyInputAdapter;

    @Override
    public InputAdapterSave<UUID, UUID, CompanyEntity, CompanyEntity, ResponseEntity<?>> getInputAdapterSave() {

        return companyInputAdapter;
    }

    @Override
    public InputAdapterFindById<UUID, UUID, CompanyEntity, ResponseEntity<?>> getInputAdapterFindById() {

        return companyInputAdapter;
    }

    @Override
    public InputAdapterExistsById<UUID, UUID, ResponseEntity<?>> getInputAdapterExistsById() {

        return companyInputAdapter;
    }

    @Override
    public
        InputAdapterUpdateById<UUID, UUID, CompanyEntity, CompanyEntity, ResponseEntity<?>>
        getInputAdapterUpdateById() {

        return companyInputAdapter;
    }

    @Override
    public InputAdapterDeleteById<UUID, UUID, CompanyEntity, ResponseEntity<?>> getInputAdapterDeleteById() {

        return companyInputAdapter;
    }

    @Override
    public Predicate<VersionSnapshot> buildPrecondition(
        @Nullable final String ifMatch, @Nullable final String ifUnmodifiedSince) {

        return snapshot -> true;
    }
}
