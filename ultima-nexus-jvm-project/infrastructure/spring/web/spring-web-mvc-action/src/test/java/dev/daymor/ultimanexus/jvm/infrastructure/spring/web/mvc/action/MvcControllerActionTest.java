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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.action;

import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;

import dev.daymor.ultimanexus.jvm.adapter.Adaptable;
import dev.daymor.ultimanexus.jvm.adapter.input.action.InputAdapterAction;
import dev.daymor.ultimanexus.jvm.application.contract.action.Invocable;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link MvcControllerAction}: the REST delegation seam
 * binding an action adapter to {@code ResponseEntity<?>}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class MvcControllerActionTest {

    /** The body the action's use case echoes back. */
    private static final String BODY = "north-tower";

    /** The expected HTTP {@code OK} status code. */
    private static final int OK = 200;

    // A REST controller whose action adapter echoes the request body into
    // a 200 OK response, with the use case acting as identity.
    private static MvcControllerAction<String, String, String> echoController() {

        final InputAdapterAction<String, String, String, ResponseEntity<?>> adapter = new InputAdapterAction<>() {

            @Override
            public Invocable<String, String> getInvocable() {

                return command -> command;
            }

            @Override
            public Adaptable<String, String, ResponseEntity<?>> actionInputAdapters() {

                return Adaptable.identity();
            }

            @Override
            public Adaptable<String, ResponseEntity<?>, ResponseEntity<?>> actionOutputAdapters() {

                return Adaptable.from(ResponseEntity::ok);
            }
        };

        return () -> adapter;
    }

    @Test
    void shouldDispatchThroughTheAdapterToAnHttpResponse() {

        final ResponseEntity<?> response = echoController().dispatchAction(BODY);

        assertThat(response.getStatusCode().value()).isEqualTo(OK);
        assertThat(response.getBody()).isEqualTo(BODY);
    }
}
