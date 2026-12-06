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
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.TypeName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;

import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.AnnotationSpecs;
import dev.daymor.ultimanexus.jvm.processor.common.identity.DefaultIdentityMethodBuilder;
import dev.daymor.ultimanexus.jvm.processor.common.resolve.SourceIdFieldReader;
import dev.daymor.ultimanexus.jvm.processor.common.spi.EntityGenerationExtension;
import dev.daymor.ultimanexus.jvm.processor.common.spi.EntityGenerationExtensions;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceProperty;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link EntityClassGenerator} passthrough of
 * Hibernate's {@code @Formula} annotation, verifying that
 * {@code @Column} and other column-level inferences are
 * suppressed for computed read-only fields.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
class EntityClassGeneratorFormulaTest {

    /** The package used for generated entities. */
    private static final String PACKAGE_NAME = "com.example";

    /** The UUID type used as ID. */
    private static final TypeName UUID_TYPE = TypeName.get(UUID.class);

    /** The String type used for properties. */
    private static final TypeName STRING_TYPE = TypeName.get(String.class);

    /** The Integer type used for computed numeric fields. */
    private static final TypeName INTEGER_TYPE = TypeName.get(Integer.class);

    /** The source type name. */
    private static final ClassName SOURCE_TYPE = ClassName.get(PACKAGE_NAME, "Invoice");

    /** The generated entity class name. */
    private static final String ENTITY_CLASS_NAME = "InvoiceEntity";

    /** The processor canonical name used in @Generated. */
    private static final String PROCESSOR_NAME
        = "dev.daymor.ultimanexus.jvm.processor.java.jpa.JpaGenerateEntityProcessor";

    /** Excluded annotation packages. */
    private static final Set<String> EXCLUDED_PACKAGES = Set.of("lombok");

    /** The default inheritance strategy. */
    private static final String INHERITANCE_NONE = "NONE";

    /** The default discriminator column. */
    private static final String DEFAULT_DTYPE = "dtype";

    /** The table name. */
    private static final String TABLE_NAME = "invoice";

    /** The Hibernate annotations package. */
    private static final String HIBERNATE_ANNOTATIONS = "org.hibernate.annotations";

    /** The JPA persistence package. */
    private static final String JAKARTA_PERSISTENCE = "jakarta.persistence";

    /** The Formula annotation simple name. */
    private static final String FORMULA_NAME = "Formula";

    /** The Formula {@link ClassName} used to mock the Hibernate extension. */
    private static final ClassName FORMULA_CLASS = ClassName.get(HIBERNATE_ANNOTATIONS, FORMULA_NAME);

    /** The Formula annotation literal. */
    private static final String FORMULA_LITERAL = "@Formula";

    /** The Column annotation literal. */
    private static final String COLUMN_LITERAL = "@Column";

    /** The field name used in the column-suppression test. */
    private static final String NAME_UPPER_FIELD = "nameUpper";

    /** The warning-message fragment identifying a virtual-column conflict diagnostic. */
    private static final String VIRTUAL_COLUMN_WARNING_PREFIX = "Virtual-column annotation on field";

    /** The field name used in the conflict tests. */
    private static final String FORMULA_FIELD = "computed";

    /** A sample SQL expression used across formula-propagation tests. */
    private static final String TOTAL_EXPRESSION = "subtotal + tax";

    /** The computed field name used in propagation / no-warning tests. */
    private static final String TOTAL_FIELD = "total";

    private EntityGeneratorConfig createConfig(final List<PropertyDescriptor> properties) {

        return EntityGeneratorConfig.builder()
            .naming(PACKAGE_NAME, ENTITY_CLASS_NAME, SOURCE_TYPE, SourceKind.RECORD, TABLE_NAME)
            .inheritance(INHERITANCE_NONE, DEFAULT_DTYPE, "", null)
            .idModel(new SourceIdFieldReader.IdField(UUID_TYPE, FakeSourceProperty.of("id", "java.util.UUID")),
                IdStrategyConfig.DEFAULT, null)
            .properties(properties)
            .processing(new DefaultIdentityMethodBuilder(), PROCESSOR_NAME, EXCLUDED_PACKAGES)
            .build();
    }

    private static AnnotationSpec formula(final String expression) {

        return AnnotationSpec.builder(FORMULA_CLASS).addMember("value", "$S", expression).build();
    }

    /**
     * Builds an {@link ExtensionDispatcher} carrying a synthetic
     * extension that reports {@code @Formula} as a virtual-column
     * annotation. Used to test the JPA module's virtual-column
     * branch without depending on the Hibernate module.
     *
     * @param  config the generator config the dispatcher is bound to
     * @return        a dispatcher with a single virtual-column
     *                extension
     */
    private static ExtensionDispatcher virtualColumnDispatcher(final EntityGeneratorConfig config) {

        final EntityGenerationExtension extension = new EntityGenerationExtension() {

            @Override
            public boolean suppressesScalarInference(final AnnotationSpec spec) {

                return AnnotationSpecs.hasSimpleName(spec, FORMULA_CLASS);
            }
        };
        return ExtensionDispatcher.forGenerator(EntityGenerationExtensions.of(List.of(extension)), config);
    }

    /**
     * Builds {@link ScalarFieldOptions} whose suppression predicate
     * matches {@code @Formula} by simple name — the test equivalent
     * of the Hibernate extension's hook.
     *
     * @param  isBusinessKey whether the field is a business key
     * @param  autoUnique    whether to auto-emit
     *                       {@code @Column(unique = true)}
     * @param  warnings      the warnings sink
     * @return               the options record
     */
    private static ScalarFieldOptions formulaAwareOptions(
        final boolean isBusinessKey, final boolean autoUnique, final List<String> warnings) {

        return new ScalarFieldOptions(List.of(), isBusinessKey, autoUnique, warnings,
            spec -> AnnotationSpecs.hasSimpleName(spec, FORMULA_CLASS));
    }

    @Test
    void shouldPropagateFormulaAnnotationWhenPresentOnProperty() {

        // Arrange
        final AnnotationSpec formula = formula(TOTAL_EXPRESSION);
        final List<PropertyDescriptor> properties
            = List.of(new PropertyDescriptor(TOTAL_FIELD, INTEGER_TYPE, List.of(formula), false, false, false, null));
        final EntityGeneratorConfig config = createConfig(properties);
        final EntityClassGenerator generator = new EntityClassGenerator(config, virtualColumnDispatcher(config));

        // Act
        final JavaFile result = generator.generate();

        // Assert
        final String code = result.toString();
        assertThat(code).contains(FORMULA_LITERAL);
        assertThat(code).contains('"' + TOTAL_EXPRESSION + '"');
    }

    @Test
    void shouldNotEmitColumnWhenFieldCarriesFormula() {

        // Arrange
        final AnnotationSpec formula = formula("UPPER(name)");
        final List<PropertyDescriptor> properties = List
            .of(new PropertyDescriptor(NAME_UPPER_FIELD, STRING_TYPE, List.of(formula), false, false, false, null));
        final EntityGeneratorConfig config = createConfig(properties);
        final EntityClassGenerator generator = new EntityClassGenerator(config, virtualColumnDispatcher(config));

        // Act
        final JavaFile result = generator.generate();

        // Assert — @Formula present, no @Column inferred even though
        // the field is non-nullable
        final String code = result.toString();
        assertThat(code).contains(FORMULA_LITERAL);
        assertThat(extractFieldBlock(code, NAME_UPPER_FIELD)).doesNotContain(COLUMN_LITERAL);
    }

    @Test
    void shouldPreserveUserColumnWhenBothFormulaAndColumnProvided() {

        // Arrange — user explicitly wrote both; we respect their choice
        final AnnotationSpec formula = formula("CURRENT_TIMESTAMP");
        final AnnotationSpec userColumn = AnnotationSpec.builder(ClassName.get(JAKARTA_PERSISTENCE, "Column"))
            .addMember("insertable", "false")
            .build();
        final List<PropertyDescriptor> properties = List.of(
            new PropertyDescriptor("computedAt", STRING_TYPE, List.of(formula, userColumn), true, false, false, null));
        final EntityGeneratorConfig config = createConfig(properties);
        final EntityClassGenerator generator = new EntityClassGenerator(config, virtualColumnDispatcher(config));

        // Act
        final JavaFile result = generator.generate();

        // Assert — both annotations propagated verbatim
        final String code = result.toString();
        assertThat(code).contains(FORMULA_LITERAL);
        assertThat(code).contains("insertable = false");
    }

    @Test
    void shouldNotEmitWarningsForPlainFormulaField() {

        // Arrange — @Formula without any conflicting intent
        final AnnotationSpec formula = formula(TOTAL_EXPRESSION);
        final List<PropertyDescriptor> properties
            = List.of(new PropertyDescriptor(TOTAL_FIELD, INTEGER_TYPE, List.of(formula), false, false, false, null));
        final EntityGeneratorConfig config = createConfig(properties);
        final EntityClassGenerator generator = new EntityClassGenerator(config, virtualColumnDispatcher(config));

        // Act
        generator.generate();

        // Assert — no warnings for the normal case; the framework
        // silently suppresses the redundant @Column inference.
        assertThat(generator.warnings()).isEmpty();
    }

    @Test
    void shouldEmitWarningWhenFormulaFieldMarkedAsBusinessKey() {

        // Arrange — ScalarFieldBuilder called directly to isolate
        // the @Formula + @BusinessKey interaction.
        final AnnotationSpec formula = formula(TOTAL_EXPRESSION);
        final PropertyDescriptor property
            = new PropertyDescriptor(FORMULA_FIELD, INTEGER_TYPE, List.of(formula), false, false, false, null);
        final List<String> warnings = new ArrayList<>();

        // Act — isBusinessKey = true; @Formula suppresses @NaturalId
        final FieldSpec field
            = ScalarFieldBuilder.build(property, Modifier.PRIVATE, formulaAwareOptions(true, true, warnings));

        // Assert — warning recorded, @NaturalId not emitted
        assertThat(warnings).hasSize(1);
        assertThat(warnings.get(0)).startsWith(VIRTUAL_COLUMN_WARNING_PREFIX)
            .contains("@BusinessKey")
            .contains(FORMULA_FIELD);
        assertThat(field.toString()).doesNotContain("@NaturalId");
    }

    @Test
    void shouldEmitWarningWhenFormulaFieldIsEmbeddable() {

        // Arrange — isEmbeddable=true signals the property type carries @Embeddable
        final AnnotationSpec formula = formula("make_point(x, y)");
        final PropertyDescriptor property
            = new PropertyDescriptor(FORMULA_FIELD, STRING_TYPE, List.of(formula), false, true, false, null);
        final List<String> warnings = new ArrayList<>();

        // Act
        final FieldSpec field
            = ScalarFieldBuilder.build(property, Modifier.PRIVATE, formulaAwareOptions(false, false, warnings));

        // Assert
        assertThat(warnings).hasSize(1);
        assertThat(warnings.get(0)).startsWith(VIRTUAL_COLUMN_WARNING_PREFIX).contains("embeddable");
        assertThat(field.toString()).doesNotContain("@Embedded");
    }

    @Test
    void shouldEmitWarningWhenFormulaFieldIsEnum() {

        // Arrange — isEnum=true signals the property type is an enum
        final AnnotationSpec formula = formula("CASE WHEN balance > 0 THEN 'ACTIVE' ELSE 'INACTIVE' END");
        final PropertyDescriptor property
            = new PropertyDescriptor(FORMULA_FIELD, STRING_TYPE, List.of(formula), true, false, false, null);
        final List<String> warnings = new ArrayList<>();

        // Act
        final FieldSpec field
            = ScalarFieldBuilder.build(property, Modifier.PRIVATE, formulaAwareOptions(false, false, warnings));

        // Assert
        assertThat(warnings).hasSize(1);
        assertThat(warnings.get(0)).startsWith(VIRTUAL_COLUMN_WARNING_PREFIX).contains("enum");
        assertThat(field.toString()).doesNotContain("@Enumerated");
    }

    private static String extractFieldBlock(final String code, final String fieldName) {

        final int declarationIndex = code.indexOf(fieldName);

        if (declarationIndex < 0) {

            return "";
        }
        final int start = Math.max(0, code.lastIndexOf("\n\n", declarationIndex));
        return code.substring(start, declarationIndex);
    }
}
