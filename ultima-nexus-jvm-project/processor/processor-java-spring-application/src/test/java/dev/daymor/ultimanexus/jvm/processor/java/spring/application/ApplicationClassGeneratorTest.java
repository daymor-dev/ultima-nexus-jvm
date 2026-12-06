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

package dev.daymor.ultimanexus.jvm.processor.java.spring.application;

import com.squareup.javapoet.JavaFile;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ApplicationClassGenerator} verifying the
 * generated {@code @SpringBootApplication} class structure.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ApplicationClassGeneratorTest {

    /** Test package name. */
    private static final String PACKAGE_NAME = "com.example";

    /** Test application class name. */
    private static final String APP_CLASS_NAME = "MyAppApplication";

    /** Processor name for @Generated. */
    private static final String PROCESSOR_NAME = "test.Processor";

    /** Expected annotation string. */
    private static final String SPRING_BOOT_APP_ANNOTATION = "@SpringBootApplication";

    /** Auditing annotation string that must never appear. */
    private static final String ENABLE_JPA_AUDITING_ANNOTATION = "@EnableJpaAuditing";

    private static String generate() {

        final JavaFile file = new ApplicationClassGenerator(PACKAGE_NAME, APP_CLASS_NAME, PROCESSOR_NAME).generate();
        return file.toString();
    }

    @Nested
    class ClassStructureTests {

        @Test
        void shouldGenerateSpringBootApplicationAnnotation() {

            assertThat(generate()).contains(SPRING_BOOT_APP_ANNOTATION);
        }

        @Test
        void shouldGenerateGeneratedAnnotation() {

            assertThat(generate()).contains("@Generated");
        }

        @Test
        void shouldGenerateFinalClass() {

            assertThat(generate()).contains("public final class " + APP_CLASS_NAME);
        }

        @Test
        void shouldGeneratePrivateConstructor() {

            assertThat(generate()).contains("private " + APP_CLASS_NAME + "(");
        }

        @Test
        void shouldGenerateMainMethod() {

            final String code = generate();
            assertThat(code).contains("public static void main(");
            assertThat(code).contains("SpringApplication.run(" + APP_CLASS_NAME + ".class, args)");
        }

        @Test
        void shouldUseCorrectPackage() {

            assertThat(generate()).contains("package " + PACKAGE_NAME + ";");
        }

        @Test
        void shouldImportNoExceptionHandlerSoItIsCorrectOnEveryStack() {

            assertThat(generate()).doesNotContain("ExceptionHandler")
                .doesNotContain("@Import")
                .doesNotContain(".mvc.")
                .doesNotContain("org.springframework.web.servlet");
        }

        @Test
        void shouldNeverEmitEnableJpaAuditing() {

            assertThat(generate()).doesNotContain(ENABLE_JPA_AUDITING_ANNOTATION);
        }
    }
}
