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

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import dev.daymor.ultimanexus.jvm.processor.common.testing.CompilationPaths;
import dev.daymor.ultimanexus.jvm.processor.common.testing.ProcessorCompilation;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Runs the application processor on inner entities that declare a row confinement or a field restriction the
 * generated application cannot honour, and proves each is refused at compile time rather than accepted and never
 * applied.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ApplicationDeclarationRefusalIT {

    /** Compiles every fixture with the application processor, without a source path. */
    private static final ProcessorCompilation COMPILATION
        = ProcessorCompilation.of(ApplicationProcessor.class).withoutSourcePath();

    /** The words every tenancy refusal states. */
    private static final String TENANCY_REFUSAL = "cannot be applied to an entity persisted through";

    /** The file every fixture is written to. */
    private static final String SHOP_SOURCE = "Shop.java";

    @Test
    void shouldAcceptSchemaTenantScopeWhenInnerEntityPersistsThroughJdbc(@TempDir final Path tempDir)
        throws IOException {

        // Arrange
        final CompilationPaths paths = CompilationPaths.under(tempDir);
        paths.writeSource(SHOP_SOURCE, shop("@TenantScoped(strategy = \"SCHEMA\") @PersistJdbc"));

        // Act
        final List<String> errors = COMPILATION.compileAll(paths).errors();

        // Assert
        assertThat(errors).as("the routed connection confines the tenant's rows to its own schema")
            .noneSatisfy(message -> assertThat(message).contains(TENANCY_REFUSAL));
    }

    @Test
    void shouldAcceptRowLevelTenantScopeWhenInnerEntityPersistsThroughJdbc(@TempDir final Path tempDir)
        throws IOException {

        // Arrange
        final CompilationPaths paths = CompilationPaths.under(tempDir);
        paths.writeSource(SHOP_SOURCE, shop("@TenantScoped @PersistJdbc"));

        // Act
        final List<String> errors = COMPILATION.compileAll(paths).errors();

        // Assert
        assertThat(errors).as("the generated JDBC adapter states the tenant in every statement")
            .noneSatisfy(message -> assertThat(message).contains(TENANCY_REFUSAL));
    }

    @Test
    void shouldAcceptTenantScopeWhenInnerEntityPersistsThroughJpa(@TempDir final Path tempDir) throws IOException {

        // Arrange
        final CompilationPaths paths = CompilationPaths.under(tempDir);
        paths.writeSource(SHOP_SOURCE, shop("@TenantScoped"));

        // Act
        final List<String> errors = COMPILATION.compileAll(paths).errors();

        // Assert
        assertThat(errors).noneSatisfy(message -> assertThat(message).contains(TENANCY_REFUSAL));
    }

    @Test
    void shouldApplyOwnershipWhenInnerEntityDeclaresOwnedBy(@TempDir final Path tempDir) throws IOException {

        // Arrange
        final CompilationPaths paths = CompilationPaths.under(tempDir);
        paths.writeSource(SHOP_SOURCE, shop("@OwnedBy(\"owner\")"));

        // Act
        final List<String> errors = COMPILATION.compileAll(paths).errors();

        // Assert
        assertThat(errors).as("an entity inside @GenerateApplication is read like a top-level one, ownership included")
            .noneSatisfy(message -> assertThat(message).contains("@OwnedBy cannot be applied"));
    }

    @Test
    void shouldRefuseOwnershipNamingNoPropertyWhenInnerEntityDeclaresOwnedBy(@TempDir final Path tempDir)
        throws IOException {

        // Arrange
        final CompilationPaths paths = CompilationPaths.under(tempDir);
        paths.writeSource(SHOP_SOURCE, shop("@OwnedBy(\"\")"));

        // Act
        final List<String> errors = COMPILATION.compileAll(paths).errors();

        // Assert
        assertThat(errors).anySatisfy(message -> assertThat(message).contains("@OwnedBy on Product names no property"));
    }

    @Test
    void shouldRefuseRestrictedFieldsWhenInnerEntityIsStreamed(@TempDir final Path tempDir) throws IOException {

        // Arrange
        final CompilationPaths paths = CompilationPaths.under(tempDir);
        paths.writeSource(SHOP_SOURCE,
            shop("@ExposeStream @Events @Secured(readRoles = \"USER\", fieldAccess = true)"));

        // Act
        final List<String> errors = COMPILATION.compileAll(paths).errors();

        // Assert
        assertThat(errors).anySatisfy(message -> assertThat(message)
            .contains("@ExposeStream on entity Product cannot apply @Secured(fieldAccess = true)")
            .contains("unmasked"));
    }

    @Test
    void shouldAcceptStreamWhenInnerEntityRestrictsNoField(@TempDir final Path tempDir) throws IOException {

        // Arrange
        final CompilationPaths paths = CompilationPaths.under(tempDir);
        paths.writeSource(SHOP_SOURCE, shop("@ExposeStream @Events @Secured(readRoles = \"USER\")"));

        // Act
        final List<String> errors = COMPILATION.compileAll(paths).errors();

        // Assert
        assertThat(errors).noneSatisfy(message -> assertThat(message).contains("@ExposeStream on entity Product"));
    }

    private static String shop(final String declaration) {

        return String.join("\n", "package test.shop;", "import java.util.UUID;",
            "import org.jspecify.annotations.Nullable;", "import dev.daymor.ultimanexus.jvm.annotation.Events;",
            "import dev.daymor.ultimanexus.jvm.annotation.ExposeStream;",
            "import dev.daymor.ultimanexus.jvm.annotation.GenerateApplication;",
            "import dev.daymor.ultimanexus.jvm.annotation.OwnedBy;",
            "import dev.daymor.ultimanexus.jvm.annotation.PersistJdbc;",
            "import dev.daymor.ultimanexus.jvm.annotation.Secured;",
            "import dev.daymor.ultimanexus.jvm.annotation.TenantScoped;", "@GenerateApplication",
            "public interface Shop {", "    " + declaration,
            "    record Product(@Nullable UUID id, String name, @Nullable String owner) {}", "}");
    }
}
