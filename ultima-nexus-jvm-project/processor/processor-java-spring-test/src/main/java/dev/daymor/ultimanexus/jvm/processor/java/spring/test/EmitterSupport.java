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

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;

/**
 * Shared JavaPoet helpers used by every emitter in the
 * {@code @GenerateTests} processor.
 *
 * <p>
 * Centralises the {@code @Generated} annotation stamping, JUnit
 * tag annotation building, and the {@code @Execution(CONCURRENT)}
 * opt-in. Emitters MUST go through these helpers rather than
 * emitting the annotations inline so the generated suites stay
 * structurally identical.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class EmitterSupport {

    /** The annotation {@code value} attribute name — shared across {@code @Generated}, {@code @DisplayName} etc. */
    public static final String VALUE_ATTR = "value";

    /**
     * JUnit {@code @Tag} stamped on every emitted test class so
     * downstream Gradle build files can exclude the generated suite
     * from a default test run (and opt back in via
     * {@code -PincludeGeneratedTests=true}). Entities with
     * validation, required relationships or custom serialisers
     * typically need a hand-authored subclass that supplies
     * entity-specific JSON / persistence template methods, so the
     * generated body is a sensible default rather than a guaranteed
     * pass.
     */
    public static final String GENERATED_TAG = "generated";

    /** Indent used for every generated source file. */
    public static final String INDENT = "    ";

    /**
     * The prefix the framework mounts the REST API under by default
     * ({@code ultima-nexus.web.api-prefix}). The generated functional and
     * performance tests drive the API over its real HTTP route, which the
     * framework serves under this prefix, so the tests target
     * {@code /api/<entity>} while the frontend and the OpenAPI document keep
     * their own roots. A generated test targets the default prefix; an
     * application that overrides {@code ultima-nexus.web.api-prefix} overrides
     * the generated base path in a hand-authored subclass.
     */
    public static final String API_PREFIX = "/api";

    private EmitterSupport() {

        // Not instantiable
    }

    /**
     * The four test tiers a generated suite can belong to. Each tier
     * carries a distinct JUnit tag so a consumer's Gradle build can
     * route the generated class to the matching test task — unit
     * classes to {@code test}, integration slices to
     * {@code integrationTest}, functional suites to
     * {@code functionalTest} — instead of running every generated
     * tier in a single task.
     */
    public enum TestTier {

        /** Pure-logic unit tests (no Spring context). */
        UNIT("generated-unit"),

        /** Single-layer slice tests (e.g. {@code @DataJpaTest}). */
        INTEGRATION("generated-integration"),

        /** Full-context end-to-end functional tests. */
        FUNCTIONAL("generated-functional"),

        /** JMH performance benchmarks. */
        PERFORMANCE("generated-performance");

        /** The JUnit {@code @Tag} value identifying this tier. */
        private final String tagValue;

        TestTier(final String value) {

            this.tagValue = value;
        }

        /**
         * The JUnit {@code @Tag} value identifying this tier.
         *
         * @return the tier tag
         */
        public String tag() {

            return tagValue;
        }
    }

    /**
     * Builds the {@code @Generated(value = "{processorName}")}
     * annotation stamped on every emitted class.
     *
     * @param  processorName the canonical name of the owning
     *                       processor
     * @return               the annotation spec
     */
    public static AnnotationSpec generatedAnnotation(final String processorName) {

        return AnnotationSpec.builder(ProcessorClassNames.GENERATED).addMember(VALUE_ATTR, "$S", processorName).build();
    }

    /**
     * Returns the entity's REST path mounted under the framework's API prefix —
     * the route the generated HTTP tests target.
     *
     * <p>
     * The entity metadata carries the bare REST path ({@code /notes}); the running
     * application serves it under the API prefix ({@code /api/notes}), so a
     * generated functional or performance test that drives the API over HTTP must
     * target the prefixed path.
     * </p>
     *
     * @param  restPath the entity's bare REST path
     * @return          the REST path under the API prefix
     */
    public static String apiPath(final String restPath) {

        return API_PREFIX + restPath;
    }

    /**
     * Stamps the {@link GenerateTestsConfig.TestProfileConfig}
     * tag and parallel-execution annotations onto the type spec
     * being built.
     *
     * <p>
     * Every generated class carries the umbrella {@code @Tag("generated")}
     * plus a tier-specific tag ({@code generated-unit},
     * {@code generated-integration}, {@code generated-functional},
     * {@code generated-performance}) so a consumer's build can route the
     * class to the matching test task.
     * </p>
     *
     * @param builder the class builder
     * @param tier    the test tier this class belongs to
     * @param profile the resolved profile
     */
    public static void applyProfile(
        final TypeSpec.Builder builder, final TestTier tier, final GenerateTestsConfig.TestProfileConfig profile) {

        builder.addAnnotation(
            AnnotationSpec.builder(SpringTestClassNames.JUNIT_TAG).addMember(VALUE_ATTR, "$S", GENERATED_TAG).build());
        builder.addAnnotation(
            AnnotationSpec.builder(SpringTestClassNames.JUNIT_TAG).addMember(VALUE_ATTR, "$S", tier.tag()).build());

        for (final String tag: profile.junitTags()) {

            if (GENERATED_TAG.equals(tag)) {

                continue;
            }
            builder.addAnnotation(
                AnnotationSpec.builder(SpringTestClassNames.JUNIT_TAG).addMember(VALUE_ATTR, "$S", tag).build());
        }

        if (profile.parallel()) {

            builder.addAnnotation(AnnotationSpec.builder(SpringTestClassNames.JUNIT_EXECUTION)
                .addMember(VALUE_ATTR, "$T.CONCURRENT", SpringTestClassNames.JUNIT_EXECUTION_MODE)
                .build());
        }

        if (!profile.activeProfiles().isEmpty()) {

            final AnnotationSpec.Builder activeProfiles = AnnotationSpec.builder(SpringTestClassNames.ACTIVE_PROFILES);

            for (final String springProfile: profile.activeProfiles()) {

                activeProfiles.addMember(VALUE_ATTR, "$S", springProfile);
            }
            builder.addAnnotation(activeProfiles.build());
        }
    }

    /**
     * Builds the standard {@code @BeforeEach setUp()} method calling
     * {@code cleanDatabase()} — the framework FT pattern.
     *
     * @return the method spec
     */
    public static MethodSpec cleanDatabaseBeforeEach() {

        return MethodSpec.methodBuilder("setUp")
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(SpringTestClassNames.JUNIT_BEFORE_EACH)
            .addStatement("cleanDatabase()")
            .build();
    }
}
