/*
 * Copyright (C) 2026 daymor.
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

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import dev.daymor.ultimanexus.jvm.processor.common.testing.CompilationPaths;
import dev.daymor.ultimanexus.jvm.processor.common.testing.ProcessorCompilation;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Runs the application processor on inner entities that declare a patchable collection of an inner type the author
 * declared, and proves the declaration the generated patch applies is accepted while the one it cannot build is
 * refused.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class PatchableCollectionApplicationIT {

    /** Compiles every fixture with the application processor, without a source path. */
    private static final ProcessorCompilation COMPILATION
        = ProcessorCompilation.of(ApplicationProcessor.class).withoutSourcePath();

    /** The words the refusal of a collection whose members a patch cannot build states. */
    private static final String UNBUILDABLE = "is patchable, but a patch rebuilds each member";

    /** The patch declaration of the fixture's entity. */
    private static final String PATCH_ALL
        = "@Patch(allowed = {PatchStrategy.MERGE_DTO, PatchStrategy.JSON_PATCH, PatchStrategy.MERGE_PATCH})";

    /** The file every fixture is written to. */
    private static final String SHOP_SOURCE = "Shop.java";

    @Test
    void shouldAcceptPatchableCollectionOfAnInnerTypeWhenInnerEntityKeepsTheEntityAsDomain(@TempDir final Path tempDir)
        throws IOException {

        // Arrange
        final CompilationPaths paths = CompilationPaths.under(tempDir);
        paths.writeSource(SHOP_SOURCE, shop(PATCH_ALL));

        // Act
        final List<String> errors = COMPILATION.compileAll(paths).errors();

        // Assert
        assertThat(errors).as("the patch assigns the related generated entity, which has a builder")
            .noneSatisfy(message -> assertThat(message).contains(UNBUILDABLE));
    }

    private static String shop(final String declaration) {

        return String.join("\n", "package test.shop;", "import java.util.Set;", "import java.util.UUID;",
            "import org.jspecify.annotations.Nullable;", "import dev.daymor.ultimanexus.jvm.annotation.EntityConfig;",
            "import dev.daymor.ultimanexus.jvm.annotation.GenerateApplication;",
            "import dev.daymor.ultimanexus.jvm.annotation.Patch;",
            "import dev.daymor.ultimanexus.jvm.annotation.PatchStrategy;",
            "import dev.daymor.ultimanexus.jvm.annotation.Relationship;",
            "import dev.daymor.ultimanexus.jvm.annotation.RelationshipFeature;",
            "import dev.daymor.ultimanexus.jvm.annotation.RelationshipType;",
            "@GenerateApplication(@EntityConfig(versioned = true, auditable = true, softDelete = true))",
            "public interface Shop {", "    " + declaration,
            "    record Product(@Nullable UUID id, String name, @Relationship(type = RelationshipType.MANY_TO_MANY,"
                + " patchable = true, generate = {RelationshipFeature.LINK, RelationshipFeature.FIND})"
                + " @Nullable Set<Label> labels) {}",
            "    record Label(@Nullable UUID id, String text) {}", "}");
    }
}
