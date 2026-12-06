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

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Accumulates per-rule class-name suppressions and writes a PMD
 * ruleset XML fragment that uses {@code violationSuppressXPath}
 * to exempt specific classes from specific rules.
 *
 * <p>
 * Each annotation processor owns its own fragment file, named by
 * passing a processor-specific suffix to the constructor. The file
 * is written under {@code META-INF/pmd-filters/} in the class
 * output so the PMD Gradle plugin can discover and merge it with
 * the base ruleset at analysis time.
 * </p>
 *
 * {@snippet :
 * PmdFilterWriter writer = new PmdFilterWriter("generate-crud");
 * writer.addClassForRule("category/java/errorprone.xml/AvoidFieldNameMatchingMethodName", "com.example.CompanyEntity",
 *     "Builder");
 * writer.addClassForRule("category/java/errorprone.xml/MissingStaticMethodInNonInstantiatableClass",
 *     "com.example.SpringRestApi", null);
 * writer.writeIfNotEmpty(environment);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class PmdFilterWriter {

    /**
     * The fixed resource directory for generated PMD filter files.
     */
    public static final String FILTER_RESOURCE_DIR = "META-INF/pmd-filters";

    /** XML header. */
    private static final String XML_HEADER = "<?xml version=\"1.0\"?>";

    /** Line separator. */
    private static final String NL = System.lineSeparator();

    /** XPath class declaration prefix. */
    private static final String CLASS_DECL_XPATH = "//ClassDeclaration[@SimpleName='";

    /** The processor-unique file stem. */
    private final String resourceBaseName;

    /**
     * Per-rule accumulator: rule reference → set of XPath
     * conditions (one per class/nested-class combination).
     */
    private final Map<String, Set<String>> ruleConditions = new LinkedHashMap<>();

    /**
     * Creates a new writer that produces
     * {@code META-INF/pmd-filters/<baseName>.xml}.
     *
     * @param baseName the processor-unique file stem
     */
    public PmdFilterWriter(final String baseName) {

        if (baseName.isBlank()) {

            throw new IllegalArgumentException("baseName must not be blank");
        }
        this.resourceBaseName = baseName;
    }

    /**
     * Registers a class to be exempted from a specific PMD rule.
     *
     * @param ruleRef         the PMD rule reference (e.g.
     *                        {@code "category/java/errorprone.xml/AvoidFieldNameMatchingMethodName"})
     * @param classSimpleName the simple name of the class to exempt
     *                        (e.g. {@code "CompanyEntity"})
     * @param nestedClassName optional simple name of a nested class
     *                        within the exempted class (e.g.
     *                        {@code "Builder"}); pass {@code null}
     *                        to exempt the class itself
     */
    public void addClassForRule(final String ruleRef, final String classSimpleName, final String nestedClassName) {

        final String xpath;

        if (nestedClassName == null || nestedClassName.isBlank()) {

            xpath = CLASS_DECL_XPATH + classSimpleName + "']";
        } else {

            xpath = CLASS_DECL_XPATH + classSimpleName + "']" + CLASS_DECL_XPATH + nestedClassName + "']";
        }
        ruleConditions.computeIfAbsent(ruleRef, k -> new TreeSet<>()).add(xpath);
    }

    /**
     * Convenience overload resolving the simple name from a
     * {@link javax.lang.model.element.TypeElement}.
     *
     * @param ruleRef         the PMD rule reference
     * @param type            the source type
     * @param nestedClassName optional nested class name
     */
    public void addClassForRule(final String ruleRef, final SourceType type, final String nestedClassName) {

        addClassForRule(ruleRef, type.simpleName(), nestedClassName);
    }

    /**
     * Returns {@code true} when no rules have been registered.
     *
     * @return whether the accumulator is empty
     */
    public boolean isEmpty() {

        return ruleConditions.isEmpty();
    }

    /**
     * Writes the accumulated entries to the filer. Silently does
     * nothing when empty. I/O errors are swallowed.
     *
     * @param environment the host compiler services
     */
    public void writeIfNotEmpty(final SourceEnvironment environment) {

        if (ruleConditions.isEmpty()) {

            return;
        }
        environment.output().writeAggregateResource(FILTER_RESOURCE_DIR + "/" + resourceBaseName + ".xml", buildXml());
    }

    /**
     * Builds the PMD ruleset fragment XML.
     *
     * @return the XML document text
     */
    String buildXml() {

        final String header = XML_HEADER
            + NL
            + "<ruleset name=\"Generated PMD Suppressions\""
            + NL
            + "         xmlns=\"http://pmd.sourceforge.net/ruleset/2.0.0\""
            + NL
            + "         xmlns:xsi=\"http://www.w3.org/2001/XMLSchema-instance\""
            + NL
            + "         xsi:schemaLocation=\"http://pmd.sourceforge.net/ruleset/2.0.0"
            + " https://pmd.sourceforge.io/ruleset_2_0_0.xsd\">"
            + NL;
        final String footer = "</ruleset>" + NL;
        final StringBuilder sb = new StringBuilder(512);
        sb.append(header);

        for (final Map.Entry<String, Set<String>> entry: ruleConditions.entrySet()) {

            sb.append(formatRule(entry.getKey(), entry.getValue()));
        }
        sb.append(footer);
        return sb.toString();
    }

    /**
     * Formats a single rule element with a combined
     * {@code violationSuppressXPath}.
     *
     * @param  ruleRef         the PMD rule reference
     * @param  xpathConditions the XPath conditions to combine
     * @return                 the formatted rule XML element
     */
    private static String formatRule(final String ruleRef, final Set<String> xpathConditions) {

        final String combined = String.join(" | ", xpathConditions);
        return "    <rule ref=\""
            + ruleRef
            + "\">"
            + NL
            + "        <properties>"
            + NL
            + "            <property name=\"violationSuppressXPath\""
            + NL
            + "                      value=\""
            + combined
            + "\"/>"
            + NL
            + "        </properties>"
            + NL
            + "    </rule>"
            + NL;
    }
}
