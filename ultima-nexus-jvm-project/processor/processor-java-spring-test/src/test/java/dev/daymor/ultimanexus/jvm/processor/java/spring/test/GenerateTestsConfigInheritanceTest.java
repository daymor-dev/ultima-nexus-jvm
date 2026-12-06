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

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the precedence {@link GenerateTestsConfig} applies when it resolves an entity's settings: an
 * attribute the entity writes, else the one its application's {@code @GenerateTests} writes, else the framework
 * default.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class GenerateTestsConfigInheritanceTest {

    /** The application class. */
    private static final String APPLICATION_FQN = "com.example.Shop";

    /** The entity under test. */
    private static final String ENTITY_FQN = "com.example.Order";

    /** The {@code @GenerateTests.profile} attribute. */
    private static final String PROFILE = "profile";

    /** The {@code @TestProfile.activeProfiles} attribute. */
    private static final String ACTIVE_PROFILES = "activeProfiles";

    /** The {@code @TestProfile.junitTags} attribute. */
    private static final String JUNIT_TAGS = "junitTags";

    /** The {@code @GenerateTests.performance} attribute. */
    private static final String PERFORMANCE = "performance";

    /** A Spring profile the application names. */
    private static final String APPLICATION_PROFILE = "integration";

    /** A Spring profile the entity names. */
    private static final String ENTITY_PROFILE = "entity";

    /** A JUnit tag the application names. */
    private static final String SLOW_TAG = "slow";

    @Test
    @DisplayName("Should give an entity with no profile of its own the application's active profiles")
    void shouldInheritApplicationActiveProfilesWhenEntityDeclaresNoProfile() {

        // Arrange
        final FakeSourceType application
            = application(generateTests().with(PROFILE, activeProfiles(APPLICATION_PROFILE)));
        final FakeSourceType entity = entity(generateTests());

        // Act
        final GenerateTestsConfig config = GenerateTestsConfig.resolve(entity, List.of(application, entity));

        // Assert
        assertThat(config.profile().activeProfiles()).containsExactly(APPLICATION_PROFILE);
    }

    @Test
    @DisplayName("Should let the entity's own active profiles override the application's")
    void shouldOverrideApplicationActiveProfilesWhenEntityDeclaresThem() {

        // Arrange
        final FakeSourceType application
            = application(generateTests().with(PROFILE, activeProfiles(APPLICATION_PROFILE)));
        final FakeSourceType entity = entity(generateTests().with(PROFILE, activeProfiles(ENTITY_PROFILE)));

        // Act
        final GenerateTestsConfig config = GenerateTestsConfig.resolve(entity, List.of(application, entity));

        // Assert
        assertThat(config.profile().activeProfiles()).containsExactly(ENTITY_PROFILE);
    }

    @Test
    @DisplayName("Should keep the application's profile members the entity's own profile leaves unwritten")
    void shouldMergeProfileMembersWhenEntityWritesOnlySome() {

        // Arrange
        final FakeSourceType application = application(generateTests().with(PROFILE,
            FakeSourceAnnotation.of(GenerateTestsConfig.PROFILE_ANNOTATION_FQN).with(JUNIT_TAGS, List.of(SLOW_TAG))));
        final FakeSourceType entity = entity(generateTests().with(PROFILE, activeProfiles(ENTITY_PROFILE)));

        // Act
        final GenerateTestsConfig config = GenerateTestsConfig.resolve(entity, List.of(application, entity));

        // Assert
        assertThat(config.profile().junitTags()).containsExactly(SLOW_TAG);
    }

    @Test
    @DisplayName("Should give an entity the application's tier flag when it leaves that flag unwritten")
    void shouldInheritApplicationPerformanceWhenEntityLeavesItUnwritten() {

        // Arrange
        final FakeSourceType application = application(generateTests().with(PERFORMANCE, true));
        final FakeSourceType entity = entity(generateTests());

        // Act
        final GenerateTestsConfig config = GenerateTestsConfig.resolve(entity, List.of(application, entity));

        // Assert
        assertThat(config.performance()).isTrue();
    }

    @Test
    @DisplayName("Should let the entity's written tier flag override the application's")
    void shouldOverrideApplicationPerformanceWhenEntityWritesIt() {

        // Arrange
        final FakeSourceType application = application(generateTests().with(PERFORMANCE, true));
        final FakeSourceType entity = entity(generateTests().with(PERFORMANCE, false));

        // Act
        final GenerateTestsConfig config = GenerateTestsConfig.resolve(entity, List.of(application, entity));

        // Assert
        assertThat(config.performance()).isFalse();
    }

    @Test
    @DisplayName("Should generate nothing for an entity without its own @GenerateTests")
    void shouldDisableEntityWhenOnlyApplicationCarriesGenerateTests() {

        // Arrange
        final FakeSourceType application = application(generateTests().with(PERFORMANCE, true));
        final FakeSourceType entity = FakeSourceType.of(ENTITY_FQN, SourceShape.RECORD, List.of(), List.of());

        // Act
        final GenerateTestsConfig config = GenerateTestsConfig.resolve(entity, List.of(application, entity));

        // Assert
        assertThat(config.anyEnabled()).isFalse();
    }

    @Test
    @DisplayName("Should stamp no profile when neither the entity nor an application declares one")
    void shouldStampNoProfileWhenNoProfileIsDeclared() {

        // Arrange
        final FakeSourceType entity = entity(generateTests());

        // Act
        final GenerateTestsConfig config = GenerateTestsConfig.resolve(entity, List.of(entity));

        // Assert
        assertThat(config.profile().activeProfiles()).isEmpty();
    }

    @Test
    @DisplayName("Should use the test profile when a declared profile leaves activeProfiles unwritten")
    void shouldUseDeclaredDefaultProfileWhenProfileLeavesActiveProfilesUnwritten() {

        // Arrange
        final FakeSourceType entity = entity(
            generateTests().with(PROFILE, FakeSourceAnnotation.of(GenerateTestsConfig.PROFILE_ANNOTATION_FQN)));

        // Act
        final GenerateTestsConfig config = GenerateTestsConfig.resolve(entity, List.of(entity));

        // Assert
        assertThat(config.profile().activeProfiles())
            .containsExactly(GenerateTestsConfig.TestProfileConfig.DEFAULT_ACTIVE_PROFILE);
    }

    @Test
    @DisplayName("Should stamp no profile when the entity writes an empty activeProfiles")
    void shouldStampNoProfileWhenEntityWritesEmptyActiveProfiles() {

        // Arrange
        final FakeSourceType application
            = application(generateTests().with(PROFILE, activeProfiles(APPLICATION_PROFILE)));
        final FakeSourceType entity = entity(generateTests().with(PROFILE,
            FakeSourceAnnotation.of(GenerateTestsConfig.PROFILE_ANNOTATION_FQN).with(ACTIVE_PROFILES, List.of())));

        // Act
        final GenerateTestsConfig config = GenerateTestsConfig.resolve(entity, List.of(application, entity));

        // Assert
        assertThat(config.profile().activeProfiles()).isEmpty();
    }

    @Test
    @DisplayName("Should resolve the application class from its own annotation alone")
    void shouldResolveApplicationFromItsOwnAnnotation() {

        // Arrange
        final FakeSourceType application
            = application(generateTests().with(PROFILE, activeProfiles(APPLICATION_PROFILE)));

        // Act
        final GenerateTestsConfig config = GenerateTestsConfig.resolve(application);

        // Assert
        assertThat(config.profile().activeProfiles()).containsExactly(APPLICATION_PROFILE);
    }

    private static FakeSourceAnnotation generateTests() {

        return FakeSourceAnnotation.of(GenerateTestsConfig.ANNOTATION_FQN);
    }

    private static FakeSourceAnnotation activeProfiles(final String profile) {

        return FakeSourceAnnotation.of(GenerateTestsConfig.PROFILE_ANNOTATION_FQN)
            .with(ACTIVE_PROFILES, List.of(profile));
    }

    private static FakeSourceType application(final FakeSourceAnnotation generateTests) {

        return FakeSourceType.of(APPLICATION_FQN, SourceShape.CONCRETE_CLASS, List.of(), List.of())
            .withAnnotation(FakeSourceAnnotation.of(GenerateApplicationLocator.GENERATE_APPLICATION_FQN))
            .withAnnotation(generateTests);
    }

    private static FakeSourceType entity(final FakeSourceAnnotation generateTests) {

        return FakeSourceType.of(ENTITY_FQN, SourceShape.RECORD, List.of(), List.of()).withAnnotation(generateTests);
    }
}
