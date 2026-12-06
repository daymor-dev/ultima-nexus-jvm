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

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import dev.daymor.ultimanexus.jvm.processor.common.testing.CompilationPaths;
import dev.daymor.ultimanexus.jvm.processor.common.testing.ProcessorCompilation;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests for {@link StackProcessor} verifying that a
 * many-to-many link relationship on a messaging-exposed entity generates
 * per-relationship link / unlink message consumers driving the link
 * service, the broker-neutral peer of the link sub-resource REST
 * endpoints.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class StackProcessorLinkMessagingIT {

    /** Runs only the stack processor, processing without compiling. */
    private static final ProcessorCompilation STACK = ProcessorCompilation.of(StackProcessor.class);

    /** Source package path. */
    private static final String PACKAGE_PATH = "test/model";

    /** Java file extension. */
    private static final String JAVA_EXT = ".java";

    /** The owner source class name. */
    private static final String OWNER_CLASS = "Company";

    /** The target source class name. */
    private static final String TARGET_CLASS = "Tag";

    /** The shared file header: package, common imports, and the NONE-mode CRUD annotations. */
    private static final String HEADER = "package test.model;\n"
        + "\n"
        + "import java.util.Set;\n"
        + "import java.util.UUID;\n"
        + "import org.jspecify.annotations.Nullable;\n"
        + "import dev.daymor.ultimanexus.jvm.annotation.ExposeMessaging;\n"
        + "import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;\n"
        + "import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;\n"
        + "import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;\n"
        + "import dev.daymor.ultimanexus.jvm.annotation.Relationship;\n"
        + "import dev.daymor.ultimanexus.jvm.annotation.RelationshipFeature;\n"
        + "import dev.daymor.ultimanexus.jvm.annotation.RelationshipType;\n"
        + "\n"
        + "@GenerateDto(mode = GenerateDtoMode.NONE)\n"
        + "@GenerateStack\n";

    private static String tagSource() {

        return HEADER + "public record Tag(@Nullable UUID id, String label) {\n}\n";
    }

    private static String companySource() {

        return HEADER
            + "@ExposeMessaging(destination = \"company\")\n"
            + "public record Company(\n"
            + "    @Nullable UUID id, String name,\n"
            + "    @Relationship(type = RelationshipType.MANY_TO_MANY,\n"
            + "        generate = { RelationshipFeature.LINK }) @Nullable Set<Tag> tags) {\n"
            + "}\n";
    }

    @Test
    @DisplayName("A many-to-many link relationship on a messaging entity generates link + unlink consumers")
    void shouldGenerateLinkAndUnlinkConsumersForMessagingLinkRelationship(@TempDir final Path tempDir)
        throws IOException {

        // Arrange
        final CompilationPaths paths = CompilationPaths.under(tempDir);
        final Path tagFile = paths.writeSource(PACKAGE_PATH + "/" + TARGET_CLASS + JAVA_EXT, tagSource());
        final Path companyFile = paths.writeSource(PACKAGE_PATH + "/" + OWNER_CLASS + JAVA_EXT, companySource());

        // Act
        STACK.compile(paths, tagFile, companyFile);

        // Assert — the link stack the dispatcher binds is generated.
        assertThat(generated(paths, OWNER_CLASS + TARGET_CLASS + "Service")).exists();
        assertThat(generated(paths, OWNER_CLASS + TARGET_CLASS + "Id")).exists();

        // Assert — the messaging consumers drive the link / unlink use cases.
        final String consumers = read(paths, OWNER_CLASS + "MessageConsumers");
        assertThat(consumers).contains("companyTagsLink");
        assertThat(consumers).contains("companyTagsUnlink");
        assertThat(consumers).contains("LinkCommandDispatcher");
        assertThat(consumers).contains(OWNER_CLASS + TARGET_CLASS + "Id::new");
    }

    private static Path generated(final CompilationPaths paths, final String simpleName) {

        return paths.generated(PACKAGE_PATH + "/" + simpleName + JAVA_EXT);
    }

    private static String read(final CompilationPaths paths, final String simpleName) throws IOException {

        return Files.readString(generated(paths, simpleName));
    }
}
