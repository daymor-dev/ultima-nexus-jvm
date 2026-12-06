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
import java.util.function.Function;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.MvcUriComponentsBuilder;

import dev.daymor.ultimanexus.jvm.adapter.Adaptable;
import dev.daymor.ultimanexus.jvm.adapter.BiAdaptable;
import dev.daymor.ultimanexus.jvm.adapter.input.readable.InputAdapterExistsById;
import dev.daymor.ultimanexus.jvm.adapter.input.readable.InputAdapterFindById;
import dev.daymor.ultimanexus.jvm.adapter.input.writable.InputAdapterDeleteById;
import dev.daymor.ultimanexus.jvm.adapter.input.writable.InputAdapterSave;
import dev.daymor.ultimanexus.jvm.adapter.input.writable.InputAdapterUpdateById;
import dev.daymor.ultimanexus.jvm.application.port.input.readable.InputPortExistsById;
import dev.daymor.ultimanexus.jvm.application.port.input.readable.InputPortFindById;
import dev.daymor.ultimanexus.jvm.application.port.input.writable.InputPortDeleteById;
import dev.daymor.ultimanexus.jvm.application.port.input.writable.InputPortSave;
import dev.daymor.ultimanexus.jvm.application.port.input.writable.InputPortUpdateById;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.adapter.ResponseEntityAdapter;

/**
 * Input adapter that bridges the web layer to the application
 * services for the company CRUD operations.
 *
 * <p>
 * {@code CompanyInputAdapter} implements every input adapter
 * interface provided by the framework for the read / save / update /
 * delete operations, using {@link CompanyEntity} directly as both
 * the inbound DTO and the persistence model. Because no conversion
 * is needed, the adapter pipelines use identity transformations.
 * Each adapter method pair (input adapters / output adapters) is
 * composed using the {@link Adaptable} and {@link BiAdaptable}
 * railway-oriented pipelines. PATCH is showcased by the annotation
 * example project, which generates the multi-strategy controller
 * surface automatically.
 * </p>
 *
 * {@snippet :
 *
 * @Autowired
 * private CompanyInputAdapter inputAdapter;
 *
 * CompanyEntity entity = CompanyEntity.builder().name("Acme Corp").build();
 *
 * ResponseEntity<?> response = inputAdapter.save(entity);
 * }
 *
 * @author Malcolm Rozé
 * @see    CompanyService
 * @see    CompanyController
 * @see    Adaptable
 * @since  0.9.0
 */
@Component
@RequiredArgsConstructor
public class CompanyInputAdapter
    implements InputAdapterSave<UUID, UUID, CompanyEntity, CompanyEntity, ResponseEntity<?>>,
    InputAdapterFindById<UUID, UUID, CompanyEntity, ResponseEntity<?>>,
    InputAdapterUpdateById<UUID, UUID, CompanyEntity, CompanyEntity, ResponseEntity<?>>,
    InputAdapterDeleteById<UUID, UUID, CompanyEntity, ResponseEntity<?>>,
    InputAdapterExistsById<UUID, UUID, ResponseEntity<?>> {

    /** The company service. */
    private final CompanyService companyService;

    @Override
    public InputPortSave<UUID, CompanyEntity> getInputPortSave() {

        return companyService;
    }

    @Override
    public InputPortFindById<UUID, CompanyEntity> getInputPortFindById() {

        return companyService;
    }

    @Override
    public InputPortExistsById<UUID> getInputPortExistsById() {

        return companyService;
    }

    @Override
    public InputPortDeleteById<UUID, CompanyEntity> getInputPortDeleteById() {

        return companyService;
    }

    @Override
    public InputPortUpdateById<UUID, CompanyEntity> getInputPortUpdateById() {

        return companyService;
    }

    @Override
    public Adaptable<UUID, UUID, ResponseEntity<?>> existsByIdInputAdapters() {

        return Adaptable.identity();
    }

    @Override
    public Adaptable<Boolean, ResponseEntity<?>, ResponseEntity<?>> existsByIdOutputAdapters() {

        return Adaptable.from(exists -> {

            if (Boolean.TRUE.equals(exists)) {

                return ResponseEntity.ok().build();
            }
            return ResponseEntity.notFound().build();
        });
    }

    @Override
    public Adaptable<UUID, UUID, ResponseEntity<?>> findByIdInputAdapters() {

        return Adaptable.identity();
    }

    @Override
    public Adaptable<CompanyEntity, ResponseEntity<?>, ResponseEntity<?>> findByIdOutputAdapters() {

        return ResponseEntityAdapter.ok();
    }

    @Override
    public Adaptable<UUID, UUID, ResponseEntity<?>> deleteByIdInputAdapters() {

        return Adaptable.identity();
    }

    @Override
    public Adaptable<Void, ResponseEntity<?>, ResponseEntity<?>> deleteByIdOutputAdapters() {

        return ResponseEntityAdapter.noContent();
    }

    @Override
    public Adaptable<CompanyEntity, CompanyEntity, ResponseEntity<?>> saveInputAdapters() {

        return Adaptable.identity();
    }

    @Override
    public Adaptable<CompanyEntity, ResponseEntity<?>, ResponseEntity<?>> saveOutputAdapters() {

        return ResponseEntityAdapter.created(entity -> MvcUriComponentsBuilder.fromController(CompanyController.class)
            .path("/{id}")
            .buildAndExpand(entity.getId())
            .toUri());
    }

    @Override
    public BiAdaptable<UUID, CompanyEntity, UUID, CompanyEntity, ResponseEntity<?>> updateByIdInputAdapters() {

        return BiAdaptable.from(Function.identity(), Function.identity());
    }

    @Override
    public Adaptable<CompanyEntity, ResponseEntity<?>, ResponseEntity<?>> updateByIdOutputAdapters() {

        return ResponseEntityAdapter.ok();
    }
}
