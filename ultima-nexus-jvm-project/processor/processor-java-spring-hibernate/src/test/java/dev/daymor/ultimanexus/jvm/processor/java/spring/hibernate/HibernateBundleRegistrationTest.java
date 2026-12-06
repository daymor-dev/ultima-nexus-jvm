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

package dev.daymor.ultimanexus.jvm.processor.java.spring.hibernate;

import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies this module registers no annotation processor of its own.
 *
 * <p>
 * The module is a dependency bundle: it pulls in the generation
 * processors and the Hibernate extension they load through the service
 * loader. Registering a processor here as well would run a second
 * instance alongside the one the generation module already registers,
 * and both would write the same files.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class HibernateBundleRegistrationTest {

    /** The service file every annotation processor is registered through. */
    private static final String PROCESSOR_SERVICE = "META-INF/services/javax.annotation.processing.Processor";

    /** The package this module would register a processor under. */
    private static final String OWN_PACKAGE = "dev.daymor.ultimanexus.jvm.processor.java.spring.hibernate";

    @Test
    @DisplayName("Should register no annotation processor of its own")
    void shouldRegisterNoProcessorOfItsOwn() throws IOException {

        // Arrange
        final List<URL> services
            = Collections.list(Thread.currentThread().getContextClassLoader().getResources(PROCESSOR_SERVICE));
        final List<String> registered = new ArrayList<>();

        // Act
        for (final URL service: services) {

            try (InputStream stream = service.openStream()) {

                registered.addAll(new String(stream.readAllBytes(), StandardCharsets.UTF_8).lines()
                    .filter(line -> !line.isBlank())
                    .toList());
            }
        }

        // Assert
        assertThat(registered).isNotEmpty().noneMatch(name -> name.startsWith(OWN_PACKAGE));
    }
}
