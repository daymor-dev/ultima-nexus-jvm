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
import java.util.Set;
import java.util.UUID;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.TypeName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;

import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.identity.DefaultIdentityMethodBuilder;
import dev.daymor.ultimanexus.jvm.processor.common.resolve.SourceIdFieldReader;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceProperty;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link EntityClassGenerator} JPA inheritance
 * annotation generation ({@code @Inheritance},
 * {@code @DiscriminatorColumn}, {@code @DiscriminatorValue},
 * {@code @MappedSuperclass}).
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
class EntityClassGeneratorInheritanceTest {

    /** The package used for generated entities. */
    private static final String PACKAGE_NAME = "com.example";

    /** The UUID type used as ID. */
    private static final TypeName UUID_TYPE = TypeName.get(UUID.class);

    /** The source type name. */
    private static final ClassName SOURCE_TYPE = ClassName.get(PACKAGE_NAME, "Company");

    /** The generated entity class name. */
    private static final String ENTITY_CLASS_NAME = "CompanyEntity";

    /** The processor canonical name used in @Generated. */
    private static final String PROCESSOR_NAME
        = "dev.daymor.ultimanexus.jvm.processor.java.jpa.JpaGenerateEntityProcessor";

    /** Excluded annotation packages. */
    private static final Set<String> EXCLUDED_PACKAGES = Set.of("lombok");

    /** The table name. */
    private static final String TABLE_NAME = "company";

    /** The expected @Entity annotation string. */
    private static final String ENTITY_ANNOTATION = "@Entity";

    /** The expected @Table annotation string. */
    private static final String TABLE_ANNOTATION = "@Table";

    /** The expected @MappedSuperclass annotation string. */
    private static final String MAPPED_SUPERCLASS_ANNOTATION = "@MappedSuperclass";

    /** The expected @Inheritance annotation string. */
    private static final String INHERITANCE_ANNOTATION = "@Inheritance";

    /** The expected @DiscriminatorColumn annotation string. */
    private static final String DISC_COLUMN_ANN = "@DiscriminatorColumn";

    /** The expected @DiscriminatorValue annotation string. */
    private static final String DISCRIMINATOR_VALUE_ANNOTATION = "@DiscriminatorValue";

    /** The SINGLE_TABLE inheritance strategy constant. */
    private static final String SINGLE_TABLE = "SINGLE_TABLE";

    /** The NONE inheritance strategy constant. */
    private static final String NONE = "NONE";

    /** The default discriminator column name. */
    private static final String DTYPE = "dtype";

    private EntityGeneratorConfig createConfig(final String inheritanceStrategy, final String discriminatorValue) {

        return EntityGeneratorConfig.builder()
            .naming(PACKAGE_NAME, ENTITY_CLASS_NAME, SOURCE_TYPE, SourceKind.RECORD, TABLE_NAME)
            .inheritance(inheritanceStrategy, DTYPE, discriminatorValue, null)
            .idModel(new SourceIdFieldReader.IdField(UUID_TYPE, FakeSourceProperty.of("id", "java.util.UUID")),
                IdStrategyConfig.DEFAULT, null)
            .properties(List.<PropertyDescriptor>of())
            .processing(new DefaultIdentityMethodBuilder(), PROCESSOR_NAME, EXCLUDED_PACKAGES)
            .build();
    }

    @Test
    void shouldAddInheritanceAndDiscriminatorWhenSingleTable() {

        // Arrange
        final EntityClassGenerator generator = new EntityClassGenerator(createConfig(SINGLE_TABLE, ""));

        // Act
        final JavaFile result = generator.generate();

        // Assert
        final String code = result.toString();
        assertThat(code).contains(INHERITANCE_ANNOTATION);
        assertThat(code).contains("InheritanceType.SINGLE_TABLE");
        assertThat(code).contains(DISC_COLUMN_ANN);
    }

    @Test
    void shouldAddJoinedInheritanceStrategy() {

        // Arrange
        final EntityClassGenerator generator = new EntityClassGenerator(createConfig("JOINED", ""));

        // Act
        final JavaFile result = generator.generate();

        // Assert
        final String code = result.toString();
        assertThat(code).contains(INHERITANCE_ANNOTATION);
        assertThat(code).contains("InheritanceType.JOINED");
        assertThat(code).contains(DISC_COLUMN_ANN);
    }

    @Test
    void shouldAddDiscriminatorValueWhenProvided() {

        // Arrange
        final EntityClassGenerator generator = new EntityClassGenerator(createConfig(SINGLE_TABLE, "CAR"));

        // Act
        final JavaFile result = generator.generate();

        // Assert
        assertThat(result.toString()).contains("@DiscriminatorValue(\"CAR\")");
    }

    @Test
    void shouldNotAddDiscriminatorValueWhenEmpty() {

        // Arrange
        final EntityClassGenerator generator = new EntityClassGenerator(createConfig(SINGLE_TABLE, ""));

        // Act
        final JavaFile result = generator.generate();

        // Assert
        assertThat(result.toString()).doesNotContain(DISCRIMINATOR_VALUE_ANNOTATION);
    }

    @Test
    void shouldGenerateMappedSuperclassInsteadOfEntity() {

        // Arrange
        final EntityClassGenerator generator = new EntityClassGenerator(createConfig("MAPPED_SUPERCLASS", ""));

        // Act
        final JavaFile result = generator.generate();

        // Assert
        final String code = result.toString();
        assertThat(code).contains(MAPPED_SUPERCLASS_ANNOTATION);
        assertThat(code).doesNotContain(ENTITY_ANNOTATION);
        assertThat(code).doesNotContain(TABLE_ANNOTATION);
        assertThat(code).doesNotContain(INHERITANCE_ANNOTATION);
    }

    @Test
    void shouldNotAddInheritanceAnnotationsWhenNone() {

        // Arrange
        final EntityClassGenerator generator = new EntityClassGenerator(createConfig(NONE, ""));

        // Act
        final JavaFile result = generator.generate();

        // Assert
        final String code = result.toString();
        assertThat(code).contains(ENTITY_ANNOTATION);
        assertThat(code).contains(TABLE_ANNOTATION);
        assertThat(code).doesNotContain(INHERITANCE_ANNOTATION);
        assertThat(code).doesNotContain(DISC_COLUMN_ANN);
        assertThat(code).doesNotContain(MAPPED_SUPERCLASS_ANNOTATION);
    }
}
