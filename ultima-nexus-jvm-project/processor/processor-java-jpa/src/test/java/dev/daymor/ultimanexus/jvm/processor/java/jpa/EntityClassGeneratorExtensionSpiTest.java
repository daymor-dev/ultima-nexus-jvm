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

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;

import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.identity.DefaultIdentityMethodBuilder;
import dev.daymor.ultimanexus.jvm.processor.common.resolve.SourceIdFieldReader;
import dev.daymor.ultimanexus.jvm.processor.common.spi.EntityGenerationContext;
import dev.daymor.ultimanexus.jvm.processor.common.spi.EntityGenerationExtension;
import dev.daymor.ultimanexus.jvm.processor.common.spi.EntityGenerationExtensions;
import dev.daymor.ultimanexus.jvm.processor.common.spi.SpecialFieldsContribution;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceProperty;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests for the {@link EntityGenerationExtension} SPI
 * wired into {@link EntityClassGenerator}. Verifies that registered
 * extensions receive the expected hook calls and that an empty
 * registry produces output byte-identical to the pre-SPI generator.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
class EntityClassGeneratorExtensionSpiTest {

    /** The package used for generated entities. */
    private static final String PACKAGE_NAME = "com.example";

    /** The UUID type used as ID. */
    private static final TypeName UUID_TYPE = TypeName.get(UUID.class);

    /** The source type name. */
    private static final ClassName SOURCE_INTERFACE = ClassName.get(PACKAGE_NAME, "Company");

    /** The generated entity class name. */
    private static final String ENTITY_CLASS_NAME = "CompanyEntity";

    /** The processor canonical name used in @Generated. */
    private static final String PROCESSOR_NAME
        = "dev.daymor.ultimanexus.jvm.processor.java.jpa.JpaGenerateEntityProcessor";

    /** Excluded annotation packages. */
    private static final Set<String> EXCLUDED_PACKAGES = Set.of("lombok");

    /** The table name. */
    private static final String TABLE_NAME = "company";

    /** The no-inheritance strategy. */
    private static final String INHERITANCE_NONE = "NONE";

    /** The default discriminator column. */
    private static final String DEFAULT_DTYPE = "dtype";

    /** Recorded hook label for the class-annotations call. */
    private static final String CALL_CLASS_ANNOTATIONS = "classAnnotations";

    /** Recorded hook label for the id-field call. */
    private static final String CALL_ID_FIELD = "idField";

    /** Recorded hook label for the special-fields call. */
    private static final String CALL_SPECIAL_FIELDS = "specialFields";

    private EntityGeneratorConfig createConfig() {

        return EntityGeneratorConfig.builder()
            .naming(PACKAGE_NAME, ENTITY_CLASS_NAME, SOURCE_INTERFACE, SourceKind.INTERFACE, TABLE_NAME)
            .inheritance(INHERITANCE_NONE, DEFAULT_DTYPE, "", null)
            .idModel(new SourceIdFieldReader.IdField(UUID_TYPE, FakeSourceProperty.of("id", "java.util.UUID")),
                IdStrategyConfig.DEFAULT, null)
            .properties(List.<PropertyDescriptor>of())
            .processing(new DefaultIdentityMethodBuilder(), PROCESSOR_NAME, EXCLUDED_PACKAGES)
            .build();
    }

    @Test
    void shouldProduceIdenticalOutputWhenRegistryIsEmpty() {

        // Arrange
        final EntityGeneratorConfig config = createConfig();

        // Act — one-arg constructor defaults to an empty dispatcher;
        // the two-arg variant with an explicit empty dispatcher must
        // produce the same string
        final String legacy = new EntityClassGenerator(config).generate().toString();
        final String viaEmptyRegistry
            = new EntityClassGenerator(config, ExtensionDispatcher.empty(config)).generate().toString();

        // Assert
        assertThat(viaEmptyRegistry).isEqualTo(legacy);
    }

    @Test
    void shouldInvokeHooksInOrderOnEveryRegisteredExtension() {

        // Arrange
        final RecordingExtension first = new RecordingExtension("first", 10);
        final RecordingExtension second = new RecordingExtension("second", 20);
        final EntityGenerationExtensions registry = EntityGenerationExtensions.of(List.of(second, first));

        // Act
        new EntityClassGenerator(createConfig(), ExtensionDispatcher.forGenerator(registry, createConfig())).generate();

        // Assert — extensions sorted by order. Special-fields runs
        // first because its contributions (entity-listeners, builder
        // properties) feed into the class-annotation emission and
        // the Lombok builder later in the pipeline.
        assertThat(first.calls).containsExactly(CALL_SPECIAL_FIELDS, CALL_CLASS_ANNOTATIONS, CALL_ID_FIELD);
        assertThat(second.calls).containsExactly(CALL_SPECIAL_FIELDS, CALL_CLASS_ANNOTATIONS, CALL_ID_FIELD);
    }

    @Test
    void shouldAppendExtensionClassAnnotationToGeneratedEntity() {

        // Arrange
        final EntityGenerationExtensions registry
            = EntityGenerationExtensions.of(List.of(new AnnotationAddingExtension()));

        // Act
        final String code
            = new EntityClassGenerator(createConfig(), ExtensionDispatcher.forGenerator(registry, createConfig()))
                .generate()
                .toString();

        // Assert
        assertThat(code).contains("@CustomMarker");
    }

    @Test
    void shouldAppendExtensionSpecialFieldToGeneratedEntity() {

        // Arrange
        final EntityGenerationExtensions registry = EntityGenerationExtensions.of(List.of(new SpecialFieldExtension()));

        // Act
        final String code
            = new EntityClassGenerator(createConfig(), ExtensionDispatcher.forGenerator(registry, createConfig()))
                .generate()
                .toString();

        // Assert
        assertThat(code).contains("private String extensionMarker;");
        assertThat(code).contains("public String getExtensionMarker()");
    }

    private static final class RecordingExtension implements EntityGenerationExtension {

        /** Human-readable label for diagnostic output. */
        private final String label;

        /** Priority exposed via {@link #order()}. */
        private final int priority;

        /** Ordered list of hook labels captured during this test. */
        private final List<String> calls = new ArrayList<>();

        private RecordingExtension(final String label, final int priority) {

            this.label = label;
            this.priority = priority;
        }

        @Override
        public int order() {

            return priority;
        }

        @Override
        public
            void contributeClassAnnotations(final TypeSpec.Builder typeBuilder, final EntityGenerationContext context) {

            calls.add(CALL_CLASS_ANNOTATIONS);
        }

        @Override
        public void contributeIdField(
            final FieldSpec.Builder fieldBuilder, final TypeName idType, final EntityGenerationContext context) {

            calls.add(CALL_ID_FIELD);
        }

        @Override
        public SpecialFieldsContribution contributeSpecialFields(final EntityGenerationContext context) {

            calls.add(CALL_SPECIAL_FIELDS);
            return SpecialFieldsContribution.NONE;
        }

        @Override
        public String toString() {

            return label;
        }
    }

    private static final class AnnotationAddingExtension implements EntityGenerationExtension {

        @Override
        public
            void contributeClassAnnotations(final TypeSpec.Builder typeBuilder, final EntityGenerationContext context) {

            typeBuilder
                .addAnnotation(AnnotationSpec.builder(ClassName.get("com.example.test", "CustomMarker")).build());
        }
    }

    private static final class SpecialFieldExtension implements EntityGenerationExtension {

        @Override
        public SpecialFieldsContribution contributeSpecialFields(final EntityGenerationContext context) {

            final FieldSpec field = FieldSpec.builder(String.class, "extensionMarker", Modifier.PRIVATE).build();
            final MethodSpec getter = MethodSpec.methodBuilder("getExtensionMarker")
                .addModifiers(Modifier.PUBLIC)
                .returns(String.class)
                .addStatement("return extensionMarker")
                .build();
            return new SpecialFieldsContribution(List.of(field), List.of(getter), List.of(), List.of());
        }
    }
}
