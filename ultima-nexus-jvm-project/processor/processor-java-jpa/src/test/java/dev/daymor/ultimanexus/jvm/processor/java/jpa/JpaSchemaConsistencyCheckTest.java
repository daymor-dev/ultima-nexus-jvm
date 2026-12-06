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

import java.util.List;
import java.util.Map;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.TypeSpec;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.migration.MigrationRegistrar;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link JpaSchemaConsistencyCheck}: the compile-time report
 * of every difference between the generated mapping and the generated
 * migration, raised once per compilation.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class JpaSchemaConsistencyCheckTest {

    /** The entity the probes register. */
    private static final String PRODUCT_NAME = "Product";

    /** The suffix of a generated entity, and the simple name of the annotation marking one. */
    private static final String ENTITY = "Entity";

    /** The package of the probe entity. */
    private static final String JAKARTA_PERSISTENCE = "jakarta.persistence";

    /** A migration creating the product table without its title column. */
    private static final String SCRIPT = "CREATE TABLE product (\n  id uuid not null,\n  PRIMARY KEY (id)\n);\n";

    @Test
    void shouldReportEveryMismatchOnceWhenSeveralProcessorsFlush() {

        // Arrange
        final JpaSchemaConsistencyCheck check
            = JpaSchemaConsistencyCheck.forMigration(MigrationRegistrar.forOptions(Map.of()));
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();
        check.register(product(), SchemaShapes.plain(), source(), List.of(productEntity()));

        // Act
        check.report(List.of(SCRIPT), environment);
        check.report(List.of(SCRIPT), environment);

        // Assert
        assertThat(environment.recorded().errors())
            .containsExactly("The generated migration does not create the schema the "
                + "generated JPA mapping expects (1 mismatch); a database migrated with these scripts fails schema "
                + "validation at startup:\n  - column product.title is mapped as varchar(255) but the migration "
                + "does not create it");
    }

    @Test
    void shouldStaySilentWhenEntityMigrationIsDisabled() {

        // Arrange
        final JpaSchemaConsistencyCheck check
            = JpaSchemaConsistencyCheck.forMigration(MigrationRegistrar.forOptions(Map.of()));
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();
        final FakeSourceType disabled = source().withAnnotation(
            FakeSourceAnnotation.of("dev.daymor.ultimanexus.jvm.annotation.GenerateMigration").with("enabled", false));
        check.register(product(), SchemaShapes.plain(), disabled, List.of(productEntity()));

        // Act
        check.report(List.of(SCRIPT), environment);

        // Assert
        assertThat(environment.recorded().errors())
            .as("the application owns the schema of an entity it migrates itself")
            .isEmpty();
    }

    private static EntityMetadata product() {

        return SchemaShapes.entity(PRODUCT_NAME, SchemaShapes.UUID, List.of());
    }

    private static FakeSourceType source() {

        return FakeSourceType.of(SchemaShapes.PACKAGE_NAME + '.' + PRODUCT_NAME, SourceShape.RECORD, List.of(),
            List.of());
    }

    private static JavaFile productEntity() {

        final TypeSpec entity = TypeSpec.classBuilder(PRODUCT_NAME + ENTITY)
            .addAnnotation(ClassName.get(JAKARTA_PERSISTENCE, ENTITY))
            .addAnnotation(AnnotationSpec.builder(ClassName.get(JAKARTA_PERSISTENCE, "Table"))
                .addMember("name", "$S", "product")
                .build())
            .addField(FieldSpec.builder(SchemaShapes.UUID, "id", Modifier.PRIVATE)
                .addAnnotation(ClassName.get(JAKARTA_PERSISTENCE, "Id"))
                .build())
            .addField(FieldSpec.builder(SchemaShapes.STRING, "title", Modifier.PRIVATE).build())
            .build();
        return JavaFile.builder(SchemaShapes.PACKAGE_NAME, entity).build();
    }
}
