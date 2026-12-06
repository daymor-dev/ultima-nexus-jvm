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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.TypeName;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.BusinessKeyField;
import dev.daymor.ultimanexus.jvm.processor.common.ClassNaming;
import dev.daymor.ultimanexus.jvm.processor.common.CrudApiInfo;
import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.DtoContext;
import dev.daymor.ultimanexus.jvm.processor.common.DtoTypology;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.IdTypeInfo;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PatchInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyCatalog;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.TypeHierarchy;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.openapi.ApiMetaConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link UniqueSeedFields} and the {@link SeedVariation} values it
 * derives: every unique rule an entity declares gets one field varied per seeded
 * row, and every row's value is distinct and satisfies the field's declared
 * bounds.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class UniqueSeedFieldsTest {

    /** The test entity's package. */
    private static final String PACKAGE = "com.example";

    /** The Bean Validation constraints package. */
    private static final String CONSTRAINTS = "jakarta.validation.constraints";

    /** The unique text field. */
    private static final String CODE = "code";

    /** The unique numeric field. */
    private static final String SERIAL = "serial";

    /** The row variable the run-time expressions read. */
    private static final String INDEX = "index";

    /** The text type. */
    private static final TypeName STRING = ClassName.get(String.class);

    /** The boxed integer type. */
    private static final TypeName INTEGER = ClassName.get(Integer.class);

    /** The value row zero of a numeric variation takes. */
    private static final long BASE = 1000L;

    /** A row index past the first ones. */
    private static final int ROW = 3;

    /** How many rows a distinctness check renders. */
    private static final int RENDERED_ROWS = 10;

    /** The declared maximum length of a sized text. */
    private static final int MAX_LENGTH = 6;

    /** The declared maximum of a bounded number. */
    private static final long MAXIMUM = 500;

    /** The unique long field. */
    private static final String TOTAL = "total";

    /** The unique decimal field. */
    private static final String AMOUNT = "amount";

    /** The unique date field. */
    private static final String DAY = "day";

    /** The unique UUID field. */
    private static final String TOKEN = "token";

    /** The leading scope of a compound index. */
    private static final String SCOPE = "scope";

    /** The unique enum field. */
    private static final String STATUS = "status";

    /** The test entity's simple name. */
    private static final String ENTITY = "Company";

    /** The pattern annotation's simple name. */
    private static final String PATTERN = "Pattern";

    /** The pattern annotation's member. */
    private static final String REGEXP = "regexp";

    @Test
    @DisplayName("A @Unique text field is varied by the row index after its sample")
    void shouldVaryUniqueTextBySampleAndIndexWhenFieldIsUnique() {

        // Arrange
        final EntityMetadata metadata = metadata(List.of(property(CODE, STRING)), List.of(List.of(CODE)));

        // Act
        final List<SeedVariation> variations = UniqueSeedFields.of(metadata);

        // Assert
        assertThat(variations).containsExactly(new SeedVariation.Text(CODE, "Sample Code-"));
        final SeedVariation variation = variations.getFirst();
        assertThat(variation.value(CodeBlock.of(INDEX))).hasToString("\"Sample Code-\" + index");
        assertThat(variation.json(ROW)).isEqualTo("\"Sample Code-" + ROW + "\"");
        assertThat(variation.json(INDEX)).hasToString("\"\\\"Sample Code-\" + index + \"\\\"\"");
    }

    @Test
    @DisplayName("A @Unique Integer field counts up from a base, row by row")
    void shouldCountUpFromBaseWhenUniqueFieldIsNumeric() {

        // Arrange
        final EntityMetadata metadata = metadata(List.of(property(SERIAL, INTEGER)), List.of(List.of(SERIAL)));

        // Act
        final List<SeedVariation> variations = UniqueSeedFields.of(metadata);

        // Assert
        assertThat(variations).containsExactly(new SeedVariation.Number(SERIAL, INTEGER, BASE));
        assertThat(variations.getFirst().value(CodeBlock.of(INDEX))).hasToString("1000 + index");
        assertThat(variations.getFirst().json(ROW)).isEqualTo(String.valueOf(BASE + ROW));
    }

    @Test
    @DisplayName("A @Unique long, BigDecimal, date and UUID each yield a distinct value per row")
    void shouldYieldDistinctValuesWhenUniqueFieldIsLongDecimalDateOrUuid() {

        // Arrange
        final List<PropertyDescriptor> properties
            = List.of(property(TOTAL, TypeName.LONG), property(AMOUNT, ClassName.get("java.math", "BigDecimal")),
                property(DAY, ClassName.get("java.time", "LocalDate")), property(TOKEN, ClassName.get(UUID.class)));
        final EntityMetadata metadata
            = metadata(properties, List.of(List.of(TOTAL), List.of(AMOUNT), List.of(DAY), List.of(TOKEN)));

        // Act
        final List<SeedVariation> variations = UniqueSeedFields.of(metadata);

        // Assert
        assertThat(variations).extracting(SeedVariation::fieldName).containsExactly(TOTAL, AMOUNT, DAY, TOKEN);
        assertThat(variations).allSatisfy(variation -> assertThat(rows(variation)).hasSize(RENDERED_ROWS));
        assertThat(variations.get(0).value(CodeBlock.of(INDEX))).hasToString("1000L + index");
        assertThat(variations.get(1).value(CodeBlock.of(INDEX)))
            .hasToString("java.math.BigDecimal.valueOf(1000L + index)");
        assertThat(variations.get(2).json(1)).isEqualTo("\"2020-01-03\"");
        assertThat(variations.get(ROW).json(1)).isEqualTo("\"" + new UUID(0L, BASE + 1) + "\"");
    }

    @Test
    @DisplayName("A compound unique rule varies one member, a text one first")
    void shouldVaryTextMemberOnlyWhenRuleIsCompound() {

        // Arrange
        final EntityMetadata metadata
            = metadata(List.of(property(CODE, STRING), property(SERIAL, INTEGER)), List.of(List.of(CODE, SERIAL)));

        // Act
        final List<SeedVariation> variations = UniqueSeedFields.of(metadata);

        // Assert
        assertThat(variations).extracting(SeedVariation::fieldName).containsExactly(CODE);
    }

    @Test
    @DisplayName("A compound unique index varies its trailing member, not its scope")
    void shouldVaryTrailingMemberWhenUniqueIndexIsCompound() {

        // Arrange
        final List<PropertyDescriptor> properties = List.of(property(SCOPE, STRING), property(CODE, STRING));
        final PersistenceConfig config = PersistenceConfig.EMPTY
            .withIndexes(List.of(new PersistenceConfig.IndexDefinition("", List.of(SCOPE, CODE), true, "")));

        // Act
        final List<SeedVariation> variations = UniqueSeedFields.of(metadata(properties, config, BusinessKeyField.NONE));

        // Assert
        assertThat(variations).extracting(SeedVariation::fieldName).containsExactly(CODE);
    }

    @Test
    @DisplayName("Every member of a business key that no constraint states is still varied")
    void shouldVaryBusinessKeyWhenNoConstraintStatesIt() {

        // Arrange
        final BusinessKeyField businessKey = BusinessKeyField.of(List.of(new BusinessKeyField.Component(CODE, STRING)));

        // Act
        final List<SeedVariation> variations
            = UniqueSeedFields.of(metadata(List.of(property(CODE, STRING)), PersistenceConfig.EMPTY, businessKey));

        // Assert
        assertThat(variations).extracting(SeedVariation::fieldName).containsExactly(CODE);
    }

    @Test
    @DisplayName("Two single-field unique rules each get their own varied field")
    void shouldVaryEveryFieldWhenTwoRulesAreSeparate() {

        // Arrange
        final EntityMetadata metadata = metadata(List.of(property(CODE, STRING), property(SERIAL, INTEGER)),
            List.of(List.of(CODE), List.of(SERIAL)));

        // Act
        final List<SeedVariation> variations = UniqueSeedFields.of(metadata);

        // Assert
        assertThat(variations).extracting(SeedVariation::fieldName).containsExactly(CODE, SERIAL);
    }

    @Test
    @DisplayName("A rule including the identifier needs no varied field")
    void shouldVaryNothingWhenRuleIncludesIdentifier() {

        // Arrange
        final EntityMetadata metadata = metadata(List.of(property(CODE, STRING)), List.of(List.of("id", CODE)));

        // Act / Assert
        assertThat(UniqueSeedFields.of(metadata)).isEmpty();
        assertThat(UniqueSeedFields.unvariable(metadata)).isEmpty();
    }

    @Test
    @DisplayName("A unique enum cannot be varied and is reported")
    void shouldReportRuleWhenOnlyMemberIsEnum() {

        // Arrange
        final PropertyDescriptor status
            = new PropertyDescriptor(STATUS, ClassName.get(PACKAGE, "Status"), List.of(), true, false, false, null);
        final EntityMetadata metadata = metadata(List.of(status), List.of(List.of(STATUS)));

        // Act / Assert
        assertThat(UniqueSeedFields.of(metadata)).isEmpty();
        assertThat(UniqueSeedFields.unvariable(metadata)).containsExactly(List.of(STATUS));
    }

    @Test
    @DisplayName("A unique number bounded to fewer values than a seed needs is reported")
    void shouldReportRuleWhenBoundsAreTooNarrow() {

        // Arrange
        final PropertyDescriptor rank = property(SERIAL, INTEGER, bound("Min", 1), bound("Max", RENDERED_ROWS));
        final EntityMetadata metadata = metadata(List.of(rank), List.of(List.of(SERIAL)));

        // Act / Assert
        assertThat(UniqueSeedFields.unvariable(metadata)).containsExactly(List.of(SERIAL));
    }

    @Test
    @DisplayName("A unique number bounded above counts up to its maximum and no further")
    void shouldStayWithinMaximumWhenUniqueNumberIsBounded() {

        // Arrange
        final PropertyDescriptor rank = property(SERIAL, INTEGER, bound("Min", 1), bound("Max", MAXIMUM));

        // Act
        final SeedVariation variation
            = UniqueSeedFields.of(metadata(List.of(rank), List.of(List.of(SERIAL)))).getFirst();

        // Assert
        assertThat(variation)
            .isEqualTo(new SeedVariation.Number(SERIAL, INTEGER, MAXIMUM - UniqueSeedFields.CAPACITY + 1));
        assertThat(variation.json(UniqueSeedFields.CAPACITY - 1)).isEqualTo(String.valueOf(MAXIMUM));
    }

    @Test
    @DisplayName("A unique text with a declared maximum length keeps every row within it")
    void shouldStayWithinMaximumLengthWhenUniqueTextIsSized() {

        // Arrange
        final AnnotationSpec size
            = AnnotationSpec.builder(ClassName.get(CONSTRAINTS, "Size")).addMember("max", "$L", MAX_LENGTH).build();
        final PropertyDescriptor code = property(CODE, STRING, size);

        // Act
        final SeedVariation variation = UniqueSeedFields.of(metadata(List.of(code), List.of(List.of(CODE)))).getFirst();

        // Assert
        assertThat(rows(variation)).hasSize(RENDERED_ROWS)
            .allSatisfy(value -> assertThat(value.length() - 2).isLessThanOrEqualTo(MAX_LENGTH));
        assertThat(variation.json(UniqueSeedFields.CAPACITY - 1)).isEqualTo("\"Samp99\"");
    }

    @Test
    @DisplayName("A unique text with a declared pattern takes a form every row matches")
    void shouldMatchPatternWhenUniqueTextDeclaresOne() {

        // Arrange
        final AnnotationSpec pattern = AnnotationSpec.builder(ClassName.get(CONSTRAINTS, PATTERN))
            .addMember(REGEXP, "$S", "^[A-Za-z]+\\d+$")
            .build();
        final PropertyDescriptor code = property(CODE, STRING, pattern);

        // Act
        final SeedVariation variation = UniqueSeedFields.of(metadata(List.of(code), List.of(List.of(CODE)))).getFirst();

        // Assert
        assertThat(variation).isEqualTo(new SeedVariation.Text(CODE, "SampleCode"));
    }

    @Test
    @DisplayName("A unique text whose pattern no generated form matches is reported")
    void shouldReportRuleWhenNoFormMatchesPattern() {

        // Arrange
        final AnnotationSpec pattern
            = AnnotationSpec.builder(ClassName.get(CONSTRAINTS, PATTERN)).addMember(REGEXP, "$S", "^[a-z]+$").build();
        final PropertyDescriptor code = property(CODE, STRING, pattern);

        // Act / Assert
        assertThat(UniqueSeedFields.unvariable(metadata(List.of(code), List.of(List.of(CODE)))))
            .containsExactly(List.of(CODE));
    }

    private static Set<String> rows(final SeedVariation variation) {

        final Set<String> values = new HashSet<>();

        for (int row = 0; row < RENDERED_ROWS; row++) {

            values.add(variation.json(row));
        }
        return values;
    }

    private static AnnotationSpec bound(final String name, final long value) {

        return AnnotationSpec.builder(ClassName.get(CONSTRAINTS, name)).addMember("value", "$L", value).build();
    }

    private static
        PropertyDescriptor property(final String name, final TypeName type, final AnnotationSpec... annotations) {

        return new PropertyDescriptor(name, type, List.of(annotations), false, false, false, null);
    }

    private static EntityMetadata metadata(final List<PropertyDescriptor> properties, final List<List<String>> rules) {

        final List<PersistenceConfig.UniqueConstraintDefinition> constraints = new ArrayList<>();
        rules.forEach(rule -> constraints.add(new PersistenceConfig.UniqueConstraintDefinition("", rule)));
        return metadata(properties, PersistenceConfig.EMPTY.withUniqueConstraints(constraints), BusinessKeyField.NONE);
    }

    private static EntityMetadata metadata(
        final List<PropertyDescriptor> properties, final PersistenceConfig config, final BusinessKeyField businessKey) {

        final TypeName uuid = TypeName.get(UUID.class);
        return new EntityMetadata(
            new ClassNaming(PACKAGE, ENTITY, ClassName.get(PACKAGE, ENTITY), ClassName.get(PACKAGE, "CompanyEntity"),
                DtoTypology.SAME),
            new IdTypeInfo(uuid, uuid), new PropertyCatalog(properties, List.of()),
            new CrudApiInfo(CrudOperationSet.all(), "/companies", PatchInfo.defaults(), ApiMetaConfig.disabled()),
            new PersistenceInfo("company", SourceKind.RECORD, PersistenceFlags.NONE, InheritanceInfo.NONE, config),
            TypeHierarchy.NONE, DtoContext.DEFAULT, AdapterPlan.DEFAULT, businessKey);
    }
}
