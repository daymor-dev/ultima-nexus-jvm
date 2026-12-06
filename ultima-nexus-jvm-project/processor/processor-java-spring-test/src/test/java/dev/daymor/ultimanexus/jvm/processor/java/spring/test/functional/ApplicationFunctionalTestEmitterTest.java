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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test.functional;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.GenerateTestsConfig;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.SuiteWebStack;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the application-scoped actuator functional test: it reads global endpoints and no rows, so
 * it asks for no store bean and empties nothing, and runs in an application persisting through any backend.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ApplicationFunctionalTestEmitterTest {

    /** The application class carrying {@code @GenerateApplication}. */
    private static final String APPLICATION = "com.example.shop.ShopApplication";

    @Test
    @DisplayName("Should inject no JPA bean, since an application persisting through JDBC or jOOQ has none")
    void shouldInjectNoEntityManagerFactoryWhenEmittingTheActuatorSuite() {

        // Arrange
        final FakeSourceType application
            = FakeSourceType.of(APPLICATION, SourceShape.CONCRETE_CLASS, List.of(), List.of());

        // Act
        final String suite = emit(application, SuiteWebStack.SERVLET);

        // Assert
        assertThat(suite).contains("class ShopApplicationActuatorFT")
            .doesNotContain("EntityManagerFactory")
            .doesNotContain("cleanDatabase");
    }

    @Test
    @DisplayName("Should boot the stack the application is served on")
    void shouldBootTheGivenStackWhenEmittingTheActuatorSuite() {

        // Arrange
        final FakeSourceType application
            = FakeSourceType.of(APPLICATION, SourceShape.CONCRETE_CLASS, List.of(), List.of());

        // Act
        final String reactive = emit(application, SuiteWebStack.REACTIVE);
        final String servlet = emit(application, SuiteWebStack.SERVLET);

        // Assert
        assertThat(reactive).contains("\"spring.main.web-application-type=reactive\"").contains("RANDOM_PORT");
        assertThat(servlet).contains("\"spring.main.web-application-type=servlet\"");
    }

    private static String emit(final FakeSourceType application, final SuiteWebStack stack) {

        return ApplicationFunctionalTestEmitter
            .emit(application, stack, "proc.Name", GenerateTestsConfig.TestProfileConfig.defaults(),
                new FakeSourceEnvironment())
            .toString();
    }
}
