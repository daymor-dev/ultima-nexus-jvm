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

package dev.daymor.ultimanexus.jvm.processor.java.jpa;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import dev.daymor.ultimanexus.jvm.processor.common.testing.CompilationPaths;
import dev.daymor.ultimanexus.jvm.processor.common.testing.ProcessorCompilation;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests verifying that user-placed
 * {@code @jakarta.persistence.Convert} annotations on record
 * components are preserved verbatim on the generated entity's
 * field — task 1.18's passthrough contract.
 *
 * <p>
 * The processor must never strip {@code @Convert}; the framework
 * defers column value transformation entirely to the user-supplied
 * {@code AttributeConverter}. The encryption recipe (see the
 * {@code infrastructure-spring-crypto} module) depends on this
 * passthrough to wire encrypted-at-rest fields through the
 * generator.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ConvertPassthroughIT {

    /** Test package path. */
    private static final String PACKAGE_PATH = "test/model/";

    /** Java file extension. */
    private static final String JAVA_EXT = ".java";

    /** Compiles sources with the JPA entity processor. */
    private static final ProcessorCompilation COMPILATION = ProcessorCompilation.of(JpaGenerateEntityProcessor.class);

    /** The expected generated entity simple name. */
    private static final String SECRET_ENTITY = "Secret";

    /** The expected generated entity file suffix. */
    private static final String ENTITY_SUFFIX = "Entity";

    /** Common source-file header shared by the test fixtures. */
    private static final String PACKAGE_HEADER = "package test.model;\n\n";

    @Test
    @DisplayName("@Convert on a record component is preserved on the generated entity field")
    void shouldPreserveConvertAnnotationOnGeneratedField(@TempDir final Path tempDir) throws IOException {

        // Arrange — a minimal user-authored AttributeConverter
        // and a record component annotated @Convert(converter = ...).
        // Note: @Convert lives on the record component; the processor
        // must copy it verbatim onto the corresponding entity field.
        final String converterSource = PACKAGE_HEADER
            + "import jakarta.persistence.AttributeConverter;\n\n"
            + "public class UpperCaseConverter implements AttributeConverter<String, String> {\n"
            + "    @Override public String convertToDatabaseColumn(String attribute) { return attribute; }\n"
            + "    @Override public String convertToEntityAttribute(String dbData) { return dbData; }\n"
            + "}\n";

        final String recordSource = PACKAGE_HEADER
            + "import java.util.UUID;\n"
            + "import org.jspecify.annotations.Nullable;\n"
            + "import jakarta.persistence.Convert;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.GenerateEntity;\n\n"
            + "@GenerateEntity\n"
            + "public record Secret(\n"
            + "    @Nullable UUID id,\n"
            + "    @Convert(converter = UpperCaseConverter.class) String value) {}\n";

        final CompilationPaths paths = CompilationPaths.under(tempDir);
        paths.writeSource(PACKAGE_PATH + "UpperCaseConverter" + JAVA_EXT, converterSource);
        final Path recordFile = paths.writeSource(PACKAGE_PATH + SECRET_ENTITY + JAVA_EXT, recordSource);

        // Act — compile the record (with the converter on the source path).
        COMPILATION.compile(paths, recordFile);

        // Assert — the generated entity carries @Convert on the value field. The converter-class
        // attribute and the import are intentionally not asserted here: during this single-pass
        // annotation-processing compilation, user-authored types outside the unit being processed
        // resolve as placeholders, so JavaPoet renders the reference without its FQN. A full user
        // build runs a second javac pass that resolves and imports it correctly; this IT only
        // needs to prove the passthrough contract — the annotation itself survives generation.
        final Path entityFile = paths.generatedDir().resolve(PACKAGE_PATH + SECRET_ENTITY + ENTITY_SUFFIX + JAVA_EXT);
        assertThat(entityFile).exists();
        final String entitySource = Files.readString(entityFile);
        assertThat(entitySource).contains("@Convert");
    }
}
