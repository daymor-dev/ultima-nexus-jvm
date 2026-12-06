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

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceEnvironment;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link PmdFilterWriter}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class PmdFilterWriterTest {

    /** The processor-unique file stem. */
    private static final String BASE_NAME = "test-filter";

    /** A sample PMD rule reference. */
    private static final String RULE_REF = "category/java/errorprone.xml/MissingStaticMethodInNonInstantiatableClass";

    /** A second sample PMD rule reference. */
    private static final String BUILDER_RULE_REF = "category/java/errorprone.xml/AvoidFieldNameMatchingMethodName";

    /** Expected resource path. */
    private static final String EXPECTED_PATH = "META-INF/pmd-filters/test-filter.xml";

    /** A sample class name. */
    private static final String SPRING_REST_API = "SpringRestApi";

    /** A sample application class name. */
    private static final String MY_APP = "MyApp";

    /** The ruleset root element tag. */
    private static final String RULESET_TAG = "<ruleset";

    @Test
    void shouldStartEmpty() {

        final PmdFilterWriter writer = new PmdFilterWriter(BASE_NAME);
        assertThat(writer.isEmpty()).isTrue();
    }

    @Test
    void shouldRenderRulesetRootElement() {

        final PmdFilterWriter writer = new PmdFilterWriter(BASE_NAME);
        writer.addClassForRule(RULE_REF, SPRING_REST_API, null);
        final String xml = writer.buildXml();
        assertThat(xml).contains(RULESET_TAG).contains("</ruleset>");
    }

    @Test
    void shouldRenderSuppressionXpathForClassOnly() {

        final PmdFilterWriter writer = new PmdFilterWriter(BASE_NAME);
        writer.addClassForRule(RULE_REF, SPRING_REST_API, null);
        final String xml = writer.buildXml();
        assertThat(xml).contains("violationSuppressXPath").contains("//ClassDeclaration[@SimpleName='SpringRestApi']");
    }

    @Test
    void shouldRenderXpathForNestedBuilderClass() {

        final PmdFilterWriter writer = new PmdFilterWriter(BASE_NAME);
        writer.addClassForRule(BUILDER_RULE_REF, "CompanyEntity", "Builder");
        final String xml = writer.buildXml();
        assertThat(xml)
            .contains("//ClassDeclaration[@SimpleName='CompanyEntity']//ClassDeclaration[@SimpleName='Builder']");
    }

    @Test
    void shouldCombineMultipleClassesIntoSingleXpathUnion() {

        final PmdFilterWriter writer = new PmdFilterWriter(BASE_NAME);
        writer.addClassForRule(RULE_REF, "AppA", null);
        writer.addClassForRule(RULE_REF, "AppB", null);
        final String xml = writer.buildXml();
        assertThat(xml).contains(" | ");
    }

    @Test
    void shouldSkipFileCreationWhenEmpty() {

        final PmdFilterWriter writer = new PmdFilterWriter(BASE_NAME);
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();
        writer.writeIfNotEmpty(environment);
        assertThat(environment.recorded().writtenResources()).isEmpty();
    }

    @Test
    void shouldWriteXmlToTheFilterResource() {

        final PmdFilterWriter writer = new PmdFilterWriter(BASE_NAME);
        writer.addClassForRule(RULE_REF, MY_APP, null);
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        writer.writeIfNotEmpty(environment);

        assertThat(environment.recorded().writtenResources().get(EXPECTED_PATH)).contains(RULESET_TAG).contains(MY_APP);
    }
}
