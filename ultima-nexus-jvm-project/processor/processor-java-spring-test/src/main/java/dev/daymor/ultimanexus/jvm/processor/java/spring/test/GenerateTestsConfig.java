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

import java.util.List;
import java.util.Objects;
import java.util.Optional;

import dev.daymor.ultimanexus.jvm.processor.source.SourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Resolved configuration extracted from an
 * {@code @GenerateTests} annotation on an entity record.
 *
 * <p>
 * A bare {@code @GenerateTests} resolves to {@link #defaults()} —
 * unit, integration, functional and data-builder generation are all
 * enabled; performance generation is opt-in. The nested
 * {@link TestProfileConfig} carries JUnit-tag, Spring-profile,
 * parallel-execution and JMH tuning knobs. An entity inherits every
 * setting its {@code @GenerateApplication} class's own
 * {@code @GenerateTests} writes, and overrides only the ones it
 * writes itself.
 * </p>
 *
 * {@snippet :
 * GenerateTestsConfig cfg = GenerateTestsConfig.resolve(entityElement, roundTypes);
 *
 * if (cfg.functional()) {
 *
 *     // emit {Entity}FT
 * }
 * }
 *
 * @param  unit              whether to emit unit tests
 * @param  integration       whether to emit integration tests
 * @param  functional        whether to emit functional tests
 * @param  dataBuilder       whether to emit the entity test-data
 *                           builder
 * @param  performance       whether to emit JMH performance tests
 * @param  frontendLogic     whether to emit frontend-logic unit tests
 * @param  frontendRender    whether to emit frontend-render tests
 * @param  frontendFullstack whether to emit the frontend full-stack
 *                           functional test
 * @param  profile           the resolved nested {@code @TestProfile}
 *                           configuration
 * @author                   Malcolm Rozé
 * @since                    0.9.0
 */
@SuppressWarnings("checkstyle:RecordComponentNumber")
public record GenerateTestsConfig(
    boolean unit, boolean integration, boolean functional, boolean dataBuilder, boolean performance,
    boolean frontendLogic, boolean frontendRender, boolean frontendFullstack, TestProfileConfig profile) {

    /** FQN of the {@code @GenerateTests} annotation. */
    public static final String ANNOTATION_FQN = "dev.daymor.ultimanexus.jvm.annotation.GenerateTests";

    /** FQN of the {@code @TestProfile} nested annotation. */
    public static final String PROFILE_ANNOTATION_FQN = "dev.daymor.ultimanexus.jvm.annotation.TestProfile";

    /** The {@code @GenerateTests.profile} attribute. */
    private static final String PROFILE_ATTR = "profile";

    /**
     * Returns the framework-default configuration (all suites
     * enabled except performance, default profile).
     *
     * @return the defaults
     */
    public static GenerateTestsConfig defaults() {

        return new GenerateTestsConfig(true, true, true, true, false, true, true, true, TestProfileConfig.defaults());
    }

    /**
     * Returns a fully-disabled configuration — no suite is emitted.
     * Used as the resolved value when no {@code @GenerateTests} is
     * present on the entity.
     *
     * @return the disabled configuration
     */
    public static GenerateTestsConfig disabled() {

        return new GenerateTestsConfig(false, false, false, false, false, false, false, false,
            TestProfileConfig.defaults());
    }

    /**
     * Returns {@code true} when any suite is enabled. Used as the
     * top-level emission gate.
     *
     * @return {@code true} when at least one suite will be emitted
     */
    public boolean anyEnabled() {

        return unit || integration || functional || dataBuilder || performance || anyFrontend();
    }

    /**
     * Returns {@code true} when any frontend test tier is enabled. The
     * frontend tiers additionally require {@code @GenerateFrontend} on
     * the entity — that structural gate is applied at emission time.
     *
     * @return {@code true} when at least one frontend suite would be
     *         emitted
     */
    public boolean anyFrontend() {

        return frontendLogic || frontendRender || frontendFullstack;
    }

    /**
     * Resolves the configuration a declaration's own {@code @GenerateTests}
     * states, over the framework defaults.
     *
     * <p>
     * Returns {@link #disabled()} when the annotation is absent. Every
     * attribute the declaration leaves unwritten takes the framework
     * default. This is the reading for the application class itself; an
     * entity reads through {@link #resolve(SourceType, List)} so the
     * application's settings reach it.
     * </p>
     *
     * {@snippet :
     *
     * GenerateTestsConfig applicationConfig = GenerateTestsConfig.resolve(applicationType);
     * }
     *
     * @param  element the annotated declaration
     * @return         the resolved configuration
     */
    public static GenerateTestsConfig resolve(final SourceType element) {

        Objects.requireNonNull(element, "element");
        return element.annotation(ANNOTATION_FQN)
            .map(annotation -> profiled(overlay(annotation, defaults()), declaresProfile(annotation)))
            .orElseGet(GenerateTestsConfig::disabled);
    }

    /**
     * Resolves an entity's configuration, inheriting the settings of the
     * application it belongs to.
     *
     * <p>
     * An entity generates suites only when it carries {@code @GenerateTests}
     * itself; otherwise {@link #disabled()} is returned. Each attribute —
     * every tier flag and every nested {@code @TestProfile} member — is
     * resolved by precedence: the value the entity writes, else the value the
     * {@code @GenerateTests} on its {@code @GenerateApplication} class writes,
     * else the framework default. Settings are merged attribute by attribute,
     * so an entity that names only {@code performance} still runs under the
     * application's {@code activeProfiles}.
     * </p>
     *
     * {@snippet :
     *
     * GenerateTestsConfig cfg = GenerateTestsConfig.resolve(entityType, roundTypes);
     *
     * List<String> profiles = cfg.profile().activeProfiles();
     * }
     *
     * @param  entity     the entity declaration
     * @param  roundTypes every hand-written root type of the current round,
     *                    searched for the application class
     * @return            the resolved configuration
     * @see               GenerateApplicationLocator
     */
    public static GenerateTestsConfig resolve(final SourceType entity, final List<? extends SourceType> roundTypes) {

        Objects.requireNonNull(entity, "entity");
        final Optional<SourceAnnotation> annotation = entity.annotation(ANNOTATION_FQN);

        if (annotation.isEmpty()) {

            return disabled();
        }
        final Optional<SourceAnnotation> application
            = GenerateApplicationLocator.locate(entity, roundTypes).flatMap(type -> type.annotation(ANNOTATION_FQN));
        final GenerateTestsConfig inherited
            = application.map(applicationAnnotation -> overlay(applicationAnnotation, defaults()))
                .orElseGet(GenerateTestsConfig::defaults);
        final boolean declared = declaresProfile(annotation.get())
            || application.map(GenerateTestsConfig::declaresProfile).orElse(Boolean.FALSE);
        return profiled(overlay(annotation.get(), inherited), declared);
    }

    // No profile is stamped unless one is declared: @ActiveProfiles replaces the profiles activated outside the
    // test (spring.profiles.active, SPRING_PROFILES_ACTIVE), so a default nobody asked for would silently switch
    // off the profile an application's test task activates.
    private static GenerateTestsConfig profiled(final GenerateTestsConfig resolved, final boolean declared) {

        if (declared) {

            return resolved;
        }
        return new GenerateTestsConfig(resolved.unit(), resolved.integration(), resolved.functional(),
            resolved.dataBuilder(), resolved.performance(), resolved.frontendLogic(), resolved.frontendRender(),
            resolved.frontendFullstack(), resolved.profile().withoutActiveProfiles());
    }

    private static boolean declaresProfile(final SourceAnnotation annotation) {

        return annotation.hasAttribute(PROFILE_ATTR);
    }

    private static GenerateTestsConfig overlay(final SourceAnnotation annotation, final GenerateTestsConfig inherited) {

        final TestProfileConfig profile = written(annotation, PROFILE_ATTR, annotation.annotationValue(PROFILE_ATTR))
            .map(nested -> TestProfileConfig.resolve(nested, inherited.profile()))
            .orElseGet(inherited::profile);
        return new GenerateTestsConfig(flag(annotation, "unit", inherited.unit()),
            flag(annotation, "integration", inherited.integration()),
            flag(annotation, "functional", inherited.functional()),
            flag(annotation, "dataBuilder", inherited.dataBuilder()),
            flag(annotation, "performance", inherited.performance()),
            flag(annotation, "frontendLogic", inherited.frontendLogic()),
            flag(annotation, "frontendRender", inherited.frontendRender()),
            flag(annotation, "frontendFullstack", inherited.frontendFullstack()), profile);
    }

    // Every read is gated on hasAttribute: a front end may report a defaulted value as present, and a
    // defaulted value must never mask the one inherited from the application.
    private static <
        T> Optional<T> written(final SourceAnnotation annotation, final String attribute, final Optional<T> value) {

        if (annotation.hasAttribute(attribute)) {

            return value;
        }
        return Optional.empty();
    }

    private static boolean flag(final SourceAnnotation annotation, final String attribute, final boolean inherited) {

        return written(annotation, attribute, annotation.booleanValue(attribute)).orElse(inherited);
    }

    private static int count(final SourceAnnotation annotation, final String attribute, final int inherited) {

        return written(annotation, attribute, annotation.intValue(attribute)).orElse(inherited);
    }

    private static
        List<String> names(final SourceAnnotation annotation, final String attribute, final List<String> inherited) {

        if (annotation.hasAttribute(attribute)) {

            return annotation.stringArrayValue(attribute);
        }
        return inherited;
    }

    /**
     * Resolved {@code @TestProfile} attributes.
     *
     * @param  junitTags                the JUnit 5 tags
     * @param  activeProfiles           the Spring profiles stamped via {@code @ActiveProfiles}
     * @param  parallel                 whether the suite is parallel-execution eligible
     * @param  reuseTestcontainer       whether the suite reuses the Testcontainers Postgres instance
     * @param  jmhForks                 the JMH fork count
     * @param  jmhWarmupIterations      the JMH warmup-iteration count
     * @param  jmhMeasurementIterations the JMH measurement-iteration count
     * @author                          Malcolm Rozé
     * @since                           0.9.0
     */
    public record TestProfileConfig(
        List<String> junitTags, List<String> activeProfiles, boolean parallel, boolean reuseTestcontainer, int jmhForks,
        int jmhWarmupIterations, int jmhMeasurementIterations) {

        /** Spring profile a generated suite runs under when no declaration names one. */
        public static final String DEFAULT_ACTIVE_PROFILE = "test";

        /** Default JMH fork count. */
        public static final int DEFAULT_JMH_FORKS = 1;

        /** Default JMH warmup-iteration count. */
        public static final int DEFAULT_JMH_WARMUP = 3;

        /** Default JMH measurement-iteration count. */
        public static final int DEFAULT_JMH_MEASUREMENT = 5;

        /**
         * Defensive-copy canonical constructor.
         *
         * @param junitTags                the JUnit 5 tags
         * @param activeProfiles           the Spring profiles stamped via {@code @ActiveProfiles}
         * @param parallel                 whether the suite is parallel-execution eligible
         * @param reuseTestcontainer       whether the suite reuses the Testcontainers Postgres instance
         * @param jmhForks                 the JMH fork count
         * @param jmhWarmupIterations      the JMH warmup-iteration count
         * @param jmhMeasurementIterations the JMH measurement-iteration count
         */
        public TestProfileConfig {

            junitTags = List.copyOf(junitTags);
            activeProfiles = List.copyOf(activeProfiles);
        }

        /**
         * Returns the framework defaults — the declared defaults of
         * {@code @TestProfile}, so a suite runs under the {@code test}
         * Spring profile unless a declaration says otherwise.
         *
         * {@snippet :
         *
         * TestProfileConfig profile = TestProfileConfig.defaults();
         * }
         *
         * @return the defaults
         */
        public static TestProfileConfig defaults() {

            return new TestProfileConfig(List.of(), List.of(DEFAULT_ACTIVE_PROFILE), false, true, DEFAULT_JMH_FORKS,
                DEFAULT_JMH_WARMUP, DEFAULT_JMH_MEASUREMENT);
        }

        /**
         * Returns this configuration with no Spring profile to stamp.
         *
         * {@snippet :
         *
         * TestProfileConfig unprofiled = TestProfileConfig.defaults().withoutActiveProfiles();
         * }
         *
         * @return the same settings, stamping no {@code @ActiveProfiles}
         */
        public TestProfileConfig withoutActiveProfiles() {

            return new TestProfileConfig(junitTags, List.of(), parallel, reuseTestcontainer, jmhForks,
                jmhWarmupIterations, jmhMeasurementIterations);
        }

        /**
         * Resolves a {@code @TestProfile} annotation over inherited values.
         *
         * <p>
         * Each member the annotation writes replaces the inherited value;
         * every other member keeps it. An explicitly empty
         * {@code activeProfiles} is a written value, so it stamps no
         * profile rather than inheriting one.
         * </p>
         *
         * {@snippet :
         *
         * TestProfileConfig profile = TestProfileConfig.resolve(profileAnnotation, TestProfileConfig.defaults());
         * }
         *
         * @param  annotation the nested {@code @TestProfile} annotation
         * @param  inherited  the values an unwritten member keeps
         * @return            the resolved configuration
         */
        public static TestProfileConfig resolve(final SourceAnnotation annotation, final TestProfileConfig inherited) {

            Objects.requireNonNull(annotation, "annotation");
            Objects.requireNonNull(inherited, "inherited");
            return new TestProfileConfig(names(annotation, "junitTags", inherited.junitTags()),
                names(annotation, "activeProfiles", inherited.activeProfiles()),
                flag(annotation, "parallel", inherited.parallel()),
                flag(annotation, "reuseTestcontainer", inherited.reuseTestcontainer()),
                count(annotation, "jmhForks", inherited.jmhForks()),
                count(annotation, "jmhWarmupIterations", inherited.jmhWarmupIterations()),
                count(annotation, "jmhMeasurementIterations", inherited.jmhMeasurementIterations()));
        }
    }
}
