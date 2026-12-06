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

package dev.daymor.ultimanexus.jvm.application.port.output.export;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.MaskStrategy;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ExportValues}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ExportValuesTest {

    /** The property name of the unrestricted showcase column. */
    private static final String NAME_PROPERTY = "name";

    /** The header label of the unrestricted showcase column. */
    private static final String NAME_HEADER = "Name";

    /** The property name of the restricted showcase column. */
    private static final String EMAIL_PROPERTY = "email";

    /** The header label of the restricted showcase column. */
    private static final String EMAIL_HEADER = "Email";

    /** A value that must appear verbatim in an unmasked cell. */
    private static final String COMPANY_NAME = "Acme Corporation";

    /** A value that must never appear verbatim in a masked cell. */
    private static final String SECRET_VALUE = "top-secret-value";

    @Test
    void shouldWriteRawTextWhenColumnCarriesNoMask() {

        // Arrange
        final ExportColumn column = ExportColumn.visible(NAME_PROPERTY, NAME_HEADER);

        // Act
        final String cell = ExportValues.render(column, COMPANY_NAME);

        // Assert
        assertThat(cell).isEqualTo(COMPANY_NAME);
    }

    @Test
    void shouldRedactValueWhenColumnCarriesMask() {

        // Arrange
        final ExportColumn column = ExportColumn.masked(EMAIL_PROPERTY, EMAIL_HEADER, MaskStrategy.DOMAIN_ONLY);

        // Act
        final String cell = ExportValues.render(column, "contact@acme.example");

        // Assert
        assertThat(cell).doesNotContain("contact").contains("acme.example");
    }

    @Test
    void shouldNeverLeakRawValueWhenColumnIsFullyMasked() {

        // Arrange
        final ExportColumn column = ExportColumn.masked("secret", "Secret", MaskStrategy.FULL);

        // Act
        final String cell = ExportValues.render(column, SECRET_VALUE);

        // Assert
        assertThat(cell).doesNotContain(SECRET_VALUE);
    }

    @Test
    void shouldWriteEmptyCellWhenValueIsNull() {

        // Arrange
        final ExportColumn column = ExportColumn.visible(NAME_PROPERTY, NAME_HEADER);

        // Act
        final String cell = ExportValues.render(column, null);

        // Assert
        assertThat(cell).isEmpty();
    }

    @Test
    void shouldWriteEmptyCellWhenMaskedValueIsNull() {

        // Arrange
        final ExportColumn column = ExportColumn.masked(EMAIL_PROPERTY, EMAIL_HEADER, MaskStrategy.DOMAIN_ONLY);

        // Act
        final String cell = ExportValues.render(column, null);

        // Assert
        assertThat(cell).isEmpty();
    }

    @Test
    void shouldRenderNonStringValueAsTextWhenColumnIsVisible() {

        // Arrange
        final ExportColumn column = ExportColumn.visible("count", "Count");

        // Act
        final String cell = ExportValues.render(column, 42);

        // Assert
        assertThat(cell).isEqualTo("42");
    }
}
