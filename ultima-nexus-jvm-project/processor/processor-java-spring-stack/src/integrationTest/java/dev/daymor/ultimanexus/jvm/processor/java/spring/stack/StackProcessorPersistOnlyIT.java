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

package dev.daymor.ultimanexus.jvm.processor.java.spring.stack;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.testing.CompilationPaths;
import dev.daymor.ultimanexus.jvm.processor.common.testing.ProcessorCompilation;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests for what a {@code @PersistOnly} entity generates.
 *
 * <p>
 * The declaration says the entity is reachable from nowhere, so it has no wire —
 * and nothing that only a wire would need should exist. Suppressing the
 * controller and keeping the wire records is the shape that put a password hash
 * into a public type with an unmasked {@code toString()} and a registered
 * JSON converter, on an entity whose endpoint was already gone.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class StackProcessorPersistOnlyIT {

    /** Runs only the stack processor, processing without compiling. */
    private static final ProcessorCompilation STACK = ProcessorCompilation.of(StackProcessor.class);

    /** Test package path. */
    private static final String PKG_PATH = "test/model";

    /** Java file extension. */
    private static final String JAVA = ".java";

    /** The internal-only source type. */
    private static final String ACCOUNT = "TestAccount";

    @Test
    void shouldGenerateNoWireRecordsForAnEntityReachableFromNowhere() throws IOException {

        final Path generated = generate();

        // A record carrying the password hash as a public component is a leak whether or not an
        // endpoint serves it: it prints through toString() and registers with the JSON runtime.
        assertThat(generated.resolve(PKG_PATH + "/dto/TestAccountResponse" + JAVA)).doesNotExist();
        assertThat(generated.resolve(PKG_PATH + "/dto/TestAccountRequest" + JAVA)).doesNotExist();
        assertThat(generated.resolve(PKG_PATH + "/dto/TestAccountDtoMapper" + JAVA)).doesNotExist();
    }

    @Test
    void shouldStillGenerateWhatPersistenceNeeds() throws IOException {

        final Path generated = generate();

        // The point of @PersistOnly is that the entity IS persisted, so the store-facing half must
        // survive: suppressing it would make the annotation mean "generate nothing".
        assertThat(generated.resolve(PKG_PATH + "/TestAccountEntity" + JAVA)).exists();
        assertThat(generated.resolve(PKG_PATH + "/persistence/TestAccountEntityMapper" + JAVA)).exists();
    }

    @Test
    void shouldGenerateNothingThatWouldNameTheSuppressedRecords() throws IOException {

        final Path generated = generate();

        // A patch applier and its parser both name the patch request record, so suppressing the
        // records and keeping them would not compile — the leak is closed by generating neither.
        assertThat(generated.resolve(PKG_PATH + "/TestAccountPatchApplier" + JAVA)).doesNotExist();
        assertThat(generated.resolve(PKG_PATH + "/TestAccountMergeDtoPatchParserConfig" + JAVA)).doesNotExist();
    }

    @Test
    void shouldGenerateNoControllerForAnEntityReachableFromNowhere() throws IOException {

        assertThat(generate().resolve(PKG_PATH + "/TestAccountController" + JAVA)).doesNotExist();
    }

    private static Path generate() throws IOException {

        final Path tempDir = Files.createTempDirectory("persist-only-it");
        final CompilationPaths paths = CompilationPaths.under(tempDir);
        STACK.compile(paths, paths.writeSource(PKG_PATH + "/" + ACCOUNT + JAVA, accountSource()));
        return paths.generatedDir();
    }

    private static String accountSource() {

        return "package test.model;\n\n"
            + "import java.util.UUID;\n"
            + "import org.jspecify.annotations.Nullable;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.PersistOnly;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;\n"
            + "import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;\n\n"
            + "@GenerateStack\n@PersistOnly\n@GenerateDto(mode = GenerateDtoMode.SPLIT)\n"
            + "public record "
            + ACCOUNT
            + "(\n"
            + "    @Nullable UUID id,\n"
            + "    @Nullable String username,\n"
            + "    @Nullable String passwordHash\n"
            + ") implements Identifiable<UUID> {\n\n"
            + "    @Override\n"
            + "    public int compareTo(final Identifiable<UUID> o) {\n"
            + "        return 0;\n    }\n}\n";
    }
}
