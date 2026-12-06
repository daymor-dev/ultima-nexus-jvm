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

package dev.daymor.ultimanexus.jvm.example.spring.crud.application.controller;

import java.net.URI;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import dev.daymor.ultimanexus.jvm.application.exception.NotFoundException;
import dev.daymor.ultimanexus.jvm.configuration.spring.web.mvc.exception.ErrorResponseAutoConfig;
import dev.daymor.ultimanexus.jvm.example.spring.crud.application.CompanyController;
import dev.daymor.ultimanexus.jvm.example.spring.crud.application.CompanyEntity;
import dev.daymor.ultimanexus.jvm.example.spring.crud.application.CompanyInputAdapter;
import dev.daymor.ultimanexus.jvm.test.integration.spring.web.mvc.readable.MvcControllerExistsByIdTest;
import dev.daymor.ultimanexus.jvm.test.integration.spring.web.mvc.readable.MvcControllerFindByIdTest;
import dev.daymor.ultimanexus.jvm.test.integration.spring.web.mvc.writable.MvcControllerDeleteByIdTest;
import dev.daymor.ultimanexus.jvm.test.integration.spring.web.mvc.writable.MvcControllerSaveTest;
import dev.daymor.ultimanexus.jvm.test.integration.spring.web.mvc.writable.MvcControllerUpdateByIdTest;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;

/**
 * Integration test for {@link CompanyController} verifying HTTP
 * request handling for find-by-ID, exists-by-ID, save,
 * update-by-ID, and delete-by-ID endpoints using
 * {@link WebMvcTest} with a mocked {@link CompanyInputAdapter}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@WebMvcTest(CompanyController.class)
@Import(ErrorResponseAutoConfig.class)
class CompanyControllerIT
    implements MvcControllerFindByIdTest, MvcControllerExistsByIdTest, MvcControllerSaveTest,
    MvcControllerUpdateByIdTest, MvcControllerDeleteByIdTest {

    /** Entity name used in exception messages. */
    private static final String ENTITY_NAME = "Company";

    /** The MockMvc instance. */
    @Autowired
    private MockMvc mockMvc;

    /** The mocked input adapter. */
    @MockitoBean
    private CompanyInputAdapter inputAdapter;

    @Override
    public MockMvc getMockMvc() {

        return mockMvc;
    }

    @Override
    public String getBasePath() {

        return "/companies";
    }

    @Override
    public String getValidIdPath() {

        return UUID.randomUUID().toString();
    }

    @Override
    public String getValidInputJson() {

        return "{\"name\":\"Acme\",\"status\":\"ACTIVE\"}";
    }

    @Override
    public void stubFindByIdSuccess(final String idPath) {

        given(inputAdapter.findById(UUID.fromString(idPath))).willReturn(ResponseEntity.ok().build());
    }

    @Override
    public void stubFindByIdNotFound(final String idPath) {

        willThrow(new NotFoundException(ENTITY_NAME, idPath)).given(inputAdapter).findById(UUID.fromString(idPath));
    }

    @Override
    public void stubExistsByIdSuccess(final String idPath) {

        given(inputAdapter.existsById(UUID.fromString(idPath))).willReturn(ResponseEntity.ok().build());
    }

    @Override
    public void stubExistsByIdNotFound(final String idPath) {

        willThrow(new NotFoundException(ENTITY_NAME, idPath)).given(inputAdapter).existsById(UUID.fromString(idPath));
    }

    @Override
    public void stubSaveSuccess() {

        given(inputAdapter.save(any(CompanyEntity.class)))
            .willReturn(ResponseEntity.created(URI.create("/companies/1")).build());
    }

    @Override
    public void stubUpdateByIdSuccess(final String idPath) {

        given(inputAdapter.updateById(eq(UUID.fromString(idPath)), any(CompanyEntity.class), any()))
            .willReturn(ResponseEntity.ok().build());
    }

    @Override
    public void stubUpdateByIdNotFound(final String idPath) {

        willThrow(new NotFoundException(ENTITY_NAME, idPath)).given(inputAdapter)
            .updateById(eq(UUID.fromString(idPath)), any(CompanyEntity.class), any());
    }

    @Override
    public void stubDeleteByIdSuccess(final String idPath) {

        given(inputAdapter.deleteById(eq(UUID.fromString(idPath)), any()))
            .willReturn(ResponseEntity.noContent().build());
    }

    @Override
    public void stubDeleteByIdNotFound(final String idPath) {

        willThrow(new NotFoundException(ENTITY_NAME, idPath)).given(inputAdapter)
            .deleteById(eq(UUID.fromString(idPath)), any());
    }
}
