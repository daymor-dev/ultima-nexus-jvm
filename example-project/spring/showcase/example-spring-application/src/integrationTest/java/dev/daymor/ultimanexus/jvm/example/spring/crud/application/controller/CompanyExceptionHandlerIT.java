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

import java.util.UUID;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException;
import dev.daymor.ultimanexus.jvm.application.exception.NotFoundException;
import dev.daymor.ultimanexus.jvm.configuration.spring.web.mvc.exception.ErrorResponseAutoConfig;
import dev.daymor.ultimanexus.jvm.example.spring.crud.application.CompanyController;
import dev.daymor.ultimanexus.jvm.example.spring.crud.application.CompanyInputAdapter;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.exception.ControllerExceptionHandler;
import dev.daymor.ultimanexus.jvm.test.integration.spring.web.mvc.exception.ControllerExceptionHandlerTest;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.willThrow;

/**
 * Integration test for the {@link ControllerExceptionHandler}
 * verifying that {@link NotFoundException} and
 * {@link InvalidInputException} are correctly mapped to RFC 9457
 * Problem Detail responses through MockMvc.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@WebMvcTest(CompanyController.class)
@Import(ErrorResponseAutoConfig.class)
@ActiveProfiles("test")
class CompanyExceptionHandlerIT implements ControllerExceptionHandlerTest {

    /** Base path for company endpoints. */
    private static final String BASE_PATH = "/companies/";

    /** Fixed UUID for not-found tests. */
    private static final String NOT_FOUND_ID = "00000000-0000-0000-0000-000000000000";

    /** Fixed UUID for invalid-input tests. */
    private static final String INVALID_INPUT_ID = "00000000-0000-0000-0000-000000000001";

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
    public String getNotFoundRequestPath() {

        return BASE_PATH + NOT_FOUND_ID;
    }

    @Override
    public void stubNotFoundRequest() {

        willThrow(new NotFoundException("Company", NOT_FOUND_ID)).given(inputAdapter)
            .findById(UUID.fromString(NOT_FOUND_ID));
    }

    @Override
    public String getInvalidInputRequestPath() {

        return BASE_PATH + INVALID_INPUT_ID;
    }

    @Override
    public void stubInvalidInputRequest() {

        willThrow(new InvalidInputException("Name is required")).given(inputAdapter).findById(any(UUID.class));
    }
}
