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

package dev.daymor.ultimanexus.jvm.processor.common.filter;

import java.util.List;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link SpotBugsFilterWriter} covering
 * accumulation, XML rendering, resource writing, and graceful
 * I/O error handling.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class SpotBugsFilterWriterTest {

    /** The processor-unique file stem used across tests. */
    private static final String BASE_NAME = "test-filter";

    /** A simple top-level class FQN. */
    private static final String COMPANY_FQN = "com.example.Company";

    /** A nested-class FQN using the bytecode {@code $} separator. */
    private static final String NESTED_FQN = "com.example.MyApp$Inner";

    /** The escaped form of the nested class name in SpotBugs regex. */
    private static final String NESTED_ESCAPED = "MyApp\\$Inner";

    /** The FindBugsFilter root element opening tag. */
    private static final String FILTER_ROOT_OPEN = "<FindBugsFilter>";

    /** The expected resource path computed from {@link #BASE_NAME}. */
    private static final String EXPECTED_RESOURCE_PATH = "META-INF/spotbugs-filters/test-filter.xml";

    @Test
    void shouldStartEmpty() {

        // Arrange & Act
        final SpotBugsFilterWriter writer = new SpotBugsFilterWriter(BASE_NAME);

        // Assert
        assertThat(writer.isEmpty()).isTrue();
    }

    @Test
    void shouldRejectBlankBaseName() {

        // Arrange, Act & Assert
        assertThatThrownBy(() -> new SpotBugsFilterWriter(" ")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldIgnoreNullAndBlankClassNames() {

        // Arrange
        final SpotBugsFilterWriter writer = new SpotBugsFilterWriter(BASE_NAME);

        // Act
        writer.addClass((String) null);
        writer.addClass("");
        writer.addClass("   ");

        // Assert
        assertThat(writer.isEmpty()).isTrue();
    }

    @Test
    void shouldAccumulateUniqueClassNames() {

        // Arrange
        final SpotBugsFilterWriter writer = new SpotBugsFilterWriter(BASE_NAME);

        // Act
        writer.addClass(COMPANY_FQN);
        writer.addClass(COMPANY_FQN);
        writer.addClass(NESTED_FQN);

        // Assert
        assertThat(writer.isEmpty()).isFalse();
        assertThat(writer.buildXml()).contains(COMPANY_FQN.replace(".", "\\.")).contains(NESTED_ESCAPED);
    }

    @Test
    void shouldRenderFindBugsFilterRootWhenClassesPresent() {

        // Arrange
        final SpotBugsFilterWriter writer = new SpotBugsFilterWriter(BASE_NAME);
        writer.addClass(COMPANY_FQN);

        // Act
        final String xml = writer.buildXml();

        // Assert
        assertThat(xml).startsWith("<?xml version=\"1.0\" encoding=\"UTF-8\"?>")
            .contains(FILTER_ROOT_OPEN)
            .contains("</FindBugsFilter>");
    }

    @Test
    void shouldRenderExemptionForEiExposeRepPatterns() {

        // Arrange
        final SpotBugsFilterWriter writer = new SpotBugsFilterWriter(BASE_NAME);
        writer.addClass(COMPANY_FQN);

        // Act
        final String xml = writer.buildXml();

        // Assert
        assertThat(xml).contains("<Bug pattern=\"EI_EXPOSE_REP\"/>").contains("<Bug pattern=\"EI_EXPOSE_REP2\"/>");
    }

    @Test
    void shouldRenderRegexCoveringClassAndNestedTypes() {

        // Arrange
        final SpotBugsFilterWriter writer = new SpotBugsFilterWriter(BASE_NAME);
        writer.addClass(COMPANY_FQN);

        // Act
        final String xml = writer.buildXml();

        // Assert
        assertThat(xml).contains("<Class name=\"~com\\.example\\.Company(\\$.*)?\"/>");
    }

    @Test
    void shouldEscapeDollarInNestedClassName() {

        // Arrange
        final SpotBugsFilterWriter writer = new SpotBugsFilterWriter(BASE_NAME);
        writer.addClass(NESTED_FQN);

        // Act
        final String xml = writer.buildXml();

        // Assert
        assertThat(xml).contains("<Class name=\"~com\\.example\\.MyApp\\$Inner(\\$.*)?\"/>");
    }

    @Test
    void shouldRenderEntriesInSortedOrder() {

        // Arrange
        final SpotBugsFilterWriter writer = new SpotBugsFilterWriter(BASE_NAME);
        writer.addClass("com.example.Zebra");
        writer.addClass("com.example.Apple");
        writer.addClass("com.example.Mango");

        // Act
        final String xml = writer.buildXml();

        // Assert
        final int apple = xml.indexOf("Apple");
        final int mango = xml.indexOf("Mango");
        final int zebra = xml.indexOf("Zebra");
        assertThat(apple).isLessThan(mango);
        assertThat(mango).isLessThan(zebra);
    }

    @Test
    void shouldResolveBinaryNameFromSourceType() {

        // Arrange
        final SpotBugsFilterWriter writer = new SpotBugsFilterWriter(BASE_NAME);

        // Act
        writer.addClass(FakeSourceType.of(NESTED_FQN, SourceShape.CONCRETE_CLASS, List.of(), List.of()));

        // Assert
        assertThat(writer.buildXml()).contains(NESTED_ESCAPED);
    }

    @Test
    void shouldSkipFileCreationWhenEmpty() {

        // Arrange
        final SpotBugsFilterWriter writer = new SpotBugsFilterWriter(BASE_NAME);
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        // Act
        writer.writeIfNotEmpty(environment);

        // Assert
        assertThat(environment.recorded().writtenResources()).isEmpty();
    }

    @Test
    void shouldWriteXmlContentToTheFilterResource() {

        // Arrange
        final SpotBugsFilterWriter writer = new SpotBugsFilterWriter(BASE_NAME);
        writer.addClass(COMPANY_FQN);
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        // Act
        writer.writeIfNotEmpty(environment);

        // Assert
        assertThat(environment.recorded().writtenResources()).containsKey(EXPECTED_RESOURCE_PATH);
        assertThat(environment.recorded().writtenResources().get(EXPECTED_RESOURCE_PATH)).contains(FILTER_ROOT_OPEN)
            .contains(COMPANY_FQN.replace(".", "\\."));
    }
}
