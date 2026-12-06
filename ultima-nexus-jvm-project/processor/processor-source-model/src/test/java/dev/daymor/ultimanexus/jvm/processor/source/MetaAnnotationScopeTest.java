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

package dev.daymor.ultimanexus.jvm.processor.source;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link MetaAnnotationScope}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class MetaAnnotationScopeTest {

    /** The stack trigger a profile carries. */
    private static final String STACK = "dev.daymor.ultimanexus.jvm.annotation.GenerateStack";

    /** A transport selector a profile carries. */
    private static final String MESSAGING = "dev.daymor.ultimanexus.jvm.annotation.ExposeMessaging";

    /** The platform meta-annotation every profile declares. */
    private static final String RETENTION = "java.lang.annotation.Retention";

    /** An application profile. */
    private static final String TEAM_API = "com.acme.bundle.TeamApi";

    /** An application profile composing another. */
    private static final String AUDITED_TEAM_API = "com.acme.bundle.AuditedTeamApi";

    /** The destination the profile's messaging selector declares. */
    private static final String PROFILE_DESTINATION = "teams";

    /** The destination written directly on the declaration. */
    private static final String DIRECT_DESTINATION = "orders";

    /** The member a messaging selector declares its destination in. */
    private static final String DESTINATION = "destination";

    /** The destination of an annotation that declares none. */
    private static final String NO_DESTINATION = "";

    @Test
    void shouldDescendIntoApplicationAnnotationWhenDeclaredOutsideTheFramework() {

        final boolean composes = MetaAnnotationScope.composes("com.acme.bundle.TeamCrud");

        assertThat(composes).isTrue();
    }

    @Test
    void shouldDescendIntoFrameworkAnnotationWhenItIsBundle() {

        final boolean composes = MetaAnnotationScope.composes("dev.daymor.ultimanexus.jvm.annotation.CrudApi");

        assertThat(composes).isTrue();
    }

    @Test
    void shouldSkipJavaAnnotationWhenItDescribesAnnotations() {

        final boolean composes = MetaAnnotationScope.composes(RETENTION);

        assertThat(composes).isFalse();
    }

    @Test
    void shouldSkipKotlinAnnotationWhenItDescribesAnnotations() {

        final boolean composes = MetaAnnotationScope.composes("kotlin.annotation.Target");

        assertThat(composes).isFalse();
    }

    @Test
    void shouldCollectProfileConstituentsAfterDirectAnnotationsWhenExpanding() {

        final List<SourceAnnotation> direct = List
            .of(profile(TEAM_API, List.of(named(STACK), named(MESSAGING, PROFILE_DESTINATION), named(RETENTION))));

        final List<String> expanded
            = MetaAnnotationScope.expand(direct).stream().map(SourceAnnotation::qualifiedName).toList();

        assertThat(expanded).containsExactly(TEAM_API, STACK, MESSAGING);
    }

    @Test
    void shouldCollectNestedProfileConstituentsWhenProfileComposesAnother() {

        final SourceAnnotation teamApi = profile(TEAM_API, List.of(named(MESSAGING, PROFILE_DESTINATION)));
        final List<SourceAnnotation> direct = List.of(profile(AUDITED_TEAM_API, List.of(teamApi)));

        final List<String> expanded
            = MetaAnnotationScope.expand(direct).stream().map(SourceAnnotation::qualifiedName).toList();

        assertThat(expanded).containsExactly(AUDITED_TEAM_API, TEAM_API, MESSAGING);
    }

    @Test
    void shouldKeepDirectAnnotationWhenProfileCarriesTheSameOne() {

        final List<SourceAnnotation> direct = List.of(named(MESSAGING, DIRECT_DESTINATION),
            profile(TEAM_API, List.of(named(MESSAGING, PROFILE_DESTINATION))));

        final List<String> destinations = MetaAnnotationScope.expand(direct)
            .stream()
            .flatMap(annotation -> annotation.stringValue(DESTINATION).stream())
            .toList();

        assertThat(destinations).containsExactly(DIRECT_DESTINATION);
    }

    @Test
    void shouldTerminateWhenProfilesComposeEachOther() {

        final CyclicProfile first = new CyclicProfile(TEAM_API);
        final CyclicProfile second = new CyclicProfile(AUDITED_TEAM_API);
        first.carry(second);
        second.carry(first);

        final List<SourceAnnotation> expanded = MetaAnnotationScope.expand(List.of(first));

        assertThat(expanded).hasSize(2);
    }

    private static SourceAnnotation named(final String qualifiedName) {

        return new FakeAnnotation(qualifiedName, NO_DESTINATION, List.of());
    }

    private static SourceAnnotation named(final String qualifiedName, final String destination) {

        return new FakeAnnotation(qualifiedName, destination, List.of());
    }

    private static SourceAnnotation profile(final String qualifiedName, final List<SourceAnnotation> carried) {

        return new FakeAnnotation(qualifiedName, NO_DESTINATION, carried);
    }

    /**
     * Minimal annotation carrying a name, an optional destination and its meta-annotations.
     *
     * @param qualifiedName the annotation's fully qualified name
     * @param destination   the {@code destination} member, empty when not declared
     * @param metas         the annotations written on the annotation's type
     */
    private record FakeAnnotation(String qualifiedName, String destination, List<SourceAnnotation> metas)
        implements StubAnnotation {

        @Override
        public Optional<String> stringValue(final String attribute) {

            return Optional.of(destination).filter(value -> DESTINATION.equals(attribute) && !value.isEmpty());
        }

        @Override
        public List<SourceAnnotation> metaAnnotations() {

            return metas;
        }
    }

    /** A profile whose meta-annotation is set after construction, so two can carry each other. */
    private static final class CyclicProfile implements StubAnnotation {

        /** The profile's name. */
        private final String name;

        /** The profile this one carries. */
        private SourceAnnotation carried;

        CyclicProfile(final String name) {

            this.name = name;
            this.carried = this;
        }

        void carry(final SourceAnnotation profile) {

            carried = profile;
        }

        @Override
        public String qualifiedName() {

            return name;
        }

        @Override
        public Optional<String> stringValue(final String attribute) {

            return Optional.empty();
        }

        @Override
        public List<SourceAnnotation> metaAnnotations() {

            return List.of(carried);
        }
    }
}
