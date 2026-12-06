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

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Accumulates fully-qualified class names and writes a SpotBugs
 * filter XML file exempting them (and any nested classes) from
 * {@code EI_EXPOSE_REP} and {@code EI_EXPOSE_REP2} findings.
 *
 * <p>
 * Java records with mutable-collection components (e.g. a
 * {@code Set<Tag>} relationship field) inherently trip these two
 * SpotBugs patterns on their auto-generated canonical constructor
 * and accessors. For records that are source-level templates
 * consumed by the Ultima Nexus annotation processors, the findings
 * are meaningless — the record is never instantiated at runtime;
 * the generated entity is. The same applies to the Lombok-generated
 * {@code $Builder} inner classes of JPA entity classes, where
 * mutable collections are required by Hibernate's dirty-tracking.
 * </p>
 *
 * <p>
 * Each annotation processor owns its own filter file, named by
 * passing a processor-specific suffix to the constructor. The file
 * is written under {@code META-INF/spotbugs-filters/} in the class
 * output so the SpotBugs Gradle plugin can discover and merge it
 * with the base filter at analysis time.
 * </p>
 *
 * {@snippet :
 * SpotBugsFilterWriter writer = new SpotBugsFilterWriter("generate-crud");
 * writer.addClass("com.example.Company");
 * writer.addClass("com.example.MyApp$Department");
 * writer.writeIfNotEmpty(environment);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class SpotBugsFilterWriter {

    /**
     * The fixed resource directory containing generated filter
     * files, relative to the class output.
     */
    public static final String FILTER_RESOURCE_DIR = "META-INF/spotbugs-filters";

    /**
     * The XML 1.0 header written at the top of every generated
     * filter file.
     */
    private static final String XML_HEADER = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>";

    /** Opening tag of the FindBugsFilter root element. */
    private static final String FILTER_OPEN = "<FindBugsFilter>";

    /** Closing tag of the FindBugsFilter root element. */
    private static final String FILTER_CLOSE = "</FindBugsFilter>";

    /** Line separator used in the generated file. */
    private static final String NL = System.lineSeparator();

    /** XML fragment opening a Match block. */
    private static final String MATCH_OPEN = "    <Match>";

    /** XML fragment closing a Match block. */
    private static final String MATCH_CLOSE = "    </Match>";

    /** XML fragment opening an Or block (8-space indent). */
    private static final String OR_OPEN = "        <Or>";

    /** XML fragment closing an Or block (8-space indent). */
    private static final String OR_CLOSE = "        </Or>";

    /** XML lead-in for a Class name matcher (8-space indent). */
    private static final String CLASS_LEAD_IN = "        <Class name=\"~";

    /** XML tail for a class regex pattern, suffixed with the nested-class clause. */
    private static final String CLASS_REGEX_TAIL = "(\\$.*)?\"/>";

    /** XML close marker for a self-closing tag. */
    private static final String TAG_CLOSE = "\"/>";

    /** Threshold for emitting a single bug-pattern match (no Or wrapper). */
    private static final int SINGLE_BUG_PATTERN_COUNT = 1;

    /**
     * The bug patterns every registered class is exempted from. Held in a
     * {@link LinkedHashSet} rather than {@code Set.of} because the emitted XML
     * lists them in iteration order, and the iteration order of a
     * {@code Set.of} is unspecified and varies between JVM runs — which made
     * the generated filter differ from one build to the next.
     */
    private static final Set<String> DEFAULT_BUG_PATTERNS
        = Collections.unmodifiableSet(new LinkedHashSet<>(List.of("EI_EXPOSE_REP", "EI_EXPOSE_REP2")));

    /**
     * The base name for the resource file (without extension),
     * unique per processor.
     */
    private final String resourceBaseName;

    /**
     * The set of fully-qualified class names accumulated for this
     * filter file (covering {@code EI_EXPOSE_REP} /
     * {@code EI_EXPOSE_REP2}). Stored in a {@link TreeSet} to
     * produce deterministic output order.
     */
    private final Set<String> classNames = new TreeSet<>();

    /**
     * Auxiliary map of {@code (className → bug-pattern set)}
     * exemptions registered via
     * {@link #addClassWithBugPattern(String, String)}. Lets
     * processors exempt vendor-specific patterns (e.g.
     * {@code ST_WRITE_TO_STATIC_FROM_INSTANCE_METHOD} on a
     * generated static-holder bean) without polluting the
     * default {@code EI_EXPOSE_REP} set. Iteration order is
     * deterministic via {@link LinkedHashMap} and an inner
     * {@link TreeSet}.
     */
    private final Map<String, Set<String>> classExtraPatterns = new LinkedHashMap<>();

    /**
     * Creates a new writer that produces
     * {@code META-INF/spotbugs-filters/<baseName>.xml}.
     *
     * @param baseName the processor-unique file stem (e.g.
     *                 {@code "generate-crud"}); must not be blank
     */
    public SpotBugsFilterWriter(final String baseName) {

        if (baseName.isBlank()) {

            throw new IllegalArgumentException("baseName must not be blank");
        }
        this.resourceBaseName = baseName;
    }

    /**
     * Registers a fully-qualified class name to be exempted. The
     * emitted filter entry covers the class itself and every
     * nested class under it via a regex.
     *
     * <p>
     * Calls with {@code null} or blank names are silently ignored
     * so callers can pass element metadata directly without extra
     * guards.
     * </p>
     *
     * @param fullyQualifiedName the class FQN (e.g.
     *                           {@code com.example.Outer$Inner})
     */
    public void addClass(final String fullyQualifiedName) {

        if (fullyQualifiedName == null || fullyQualifiedName.isBlank()) {

            return;
        }
        classNames.add(fullyQualifiedName);
    }

    /**
     * Convenience overload that resolves a type's binary name — the
     * {@code Outer$Inner} form SpotBugs' {@code <Class>} matcher expects — and
     * registers it.
     *
     * <p>
     * A type the compiler could not resolve has no binary name and is silently
     * ignored, so callers can register declarations without pre-checking them.
     * </p>
     *
     * @param type the type to register
     */
    public void addClass(final SourceType type) {

        addClass(type.binaryName());
    }

    /**
     * Registers a class FQN with one or more vendor-specific
     * SpotBugs bug patterns to exempt — independent of the
     * default {@code EI_EXPOSE_REP} / {@code EI_EXPOSE_REP2}
     * pair. Useful for generated patterns the default match
     * does not cover, e.g. the {@code holder = this} static-
     * holder pattern in generated Spring resolver beans which
     * trips {@code ST_WRITE_TO_STATIC_FROM_INSTANCE_METHOD}.
     *
     * @param fullyQualifiedName the class FQN
     * @param bugPattern         the SpotBugs bug pattern (e.g.
     *                           {@code ST_WRITE_TO_STATIC_FROM_INSTANCE_METHOD})
     */
    public void addClassWithBugPattern(final String fullyQualifiedName, final String bugPattern) {

        if (fullyQualifiedName == null || fullyQualifiedName.isBlank() || bugPattern == null || bugPattern.isBlank()) {

            return;
        }
        classExtraPatterns.computeIfAbsent(fullyQualifiedName, key -> new LinkedHashSet<>()).add(bugPattern);
    }

    /**
     * Returns {@code true} when no class names have been registered.
     *
     * @return whether the accumulated set is empty
     */
    public boolean isEmpty() {

        return classNames.isEmpty() && classExtraPatterns.isEmpty();
    }

    /**
     * Writes the accumulated entries to the filer if at least one
     * class has been registered. Silently does nothing when the set
     * is empty.
     *
     * <p>
     * I/O errors are swallowed: the filter file is advisory
     * tooling output and must never fail the build. A missing or
     * incomplete filter only re-exposes the underlying SpotBugs
     * findings, which is obvious and self-correcting on the next
     * successful build.
     * </p>
     *
     * @param environment the host compiler services
     */
    public void writeIfNotEmpty(final SourceEnvironment environment) {

        if (isEmpty()) {

            return;
        }
        environment.output().writeAggregateResource(FILTER_RESOURCE_DIR + "/" + resourceBaseName + ".xml", buildXml());
    }

    /**
     * Builds the full filter XML document from the current
     * accumulated set.
     *
     * @return the XML document text
     */
    String buildXml() {

        final String header = XML_HEADER + NL + FILTER_OPEN + NL;
        final String footer = FILTER_CLOSE + NL;
        final StringBuilder sb = new StringBuilder(256);
        sb.append(header);

        for (final String fqn: classNames) {

            sb.append(formatMatch(fqn));
        }

        for (final Map.Entry<String, Set<String>> entry: classExtraPatterns.entrySet()) {

            sb.append(formatCustomMatch(entry.getKey(), entry.getValue()));
        }
        sb.append(footer);
        return sb.toString();
    }

    /**
     * Formats a single {@code <Match>} element exempting the given
     * class and every nested class under it from
     * {@code EI_EXPOSE_REP} and {@code EI_EXPOSE_REP2}.
     *
     * @param  fqn the fully-qualified class name
     * @return     the formatted Match XML fragment
     */
    private static String formatMatch(final String fqn) {

        return formatCustomMatch(fqn, DEFAULT_BUG_PATTERNS);
    }

    private static String formatCustomMatch(final String fqn, final Set<String> bugPatterns) {

        return MATCH_OPEN
            + NL
            + bugPredicateBlock(bugPatterns)
            + CLASS_LEAD_IN
            + escapeRegex(fqn)
            + CLASS_REGEX_TAIL
            + NL
            + MATCH_CLOSE
            + NL;
    }

    private static String bugPredicateBlock(final Set<String> bugPatterns) {

        if (bugPatterns.size() == SINGLE_BUG_PATTERN_COUNT) {

            return bugTag("        ", bugPatterns.iterator().next());
        }
        final StringBuilder sb = new StringBuilder(96);
        sb.append(OR_OPEN).append(NL);

        for (final String pattern: bugPatterns) {

            sb.append(bugTag("            ", pattern));
        }
        sb.append(OR_CLOSE).append(NL);
        return sb.toString();
    }

    private static String bugTag(final String indent, final String pattern) {

        return indent + "<Bug pattern=\"" + pattern + TAG_CLOSE + NL;
    }

    /**
     * Escapes the four regex meta-characters that legitimately
     * appear in fully-qualified Java class names ({@code .} and
     * {@code $}). Nothing else can occur in a binary class name,
     * so full regex escaping is unnecessary.
     *
     * @param  fqn the fully-qualified class name
     * @return     the regex-escaped form
     */
    private static String escapeRegex(final String fqn) {

        return fqn.replace(".", "\\.").replace("$", "\\$");
    }
}
