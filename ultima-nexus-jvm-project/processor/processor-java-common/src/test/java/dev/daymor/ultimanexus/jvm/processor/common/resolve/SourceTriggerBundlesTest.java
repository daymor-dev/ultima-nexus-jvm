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

package dev.daymor.ultimanexus.jvm.processor.common.resolve;

import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link SourceTriggerBundles}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class SourceTriggerBundlesTest {

    /** The framework annotation package the discovery reads. */
    private static final String ANNOTATION_PACKAGE = "dev.daymor.ultimanexus.jvm.annotation";

    /** The trigger the bundles carry. */
    private static final String TRIGGER = ANNOTATION_PACKAGE + ".GenerateStack";

    /** A bundling annotation that carries the trigger. */
    private static final String BUNDLE = ANNOTATION_PACKAGE + ".CrudApi";

    /** A framework annotation that carries no trigger. */
    private static final String UNRELATED = ANNOTATION_PACKAGE + ".Masked";

    /** A bundle an application declares in its own package. */
    private static final String TEAM_CRUD = "com.acme.bundle.TeamCrud";

    /** An application bundle composed of another application bundle. */
    private static final String AUDITED_TEAM_CRUD = "com.acme.bundle.AuditedTeamCrud";

    private static FakeSourceType annotationDeclaration(final String qualifiedName) {

        return FakeSourceType.of(qualifiedName, SourceShape.INTERFACE, List.of(), List.of());
    }

    @Test
    void shouldDiscoverBundleWhenItCarriesTheTriggerDirectly() {

        final FakeSourceEnvironment environment = FakeSourceEnvironment.builder()
            .withType(annotationDeclaration(BUNDLE).withAnnotation(FakeSourceAnnotation.of(TRIGGER)))
            .withType(annotationDeclaration(UNRELATED))
            .build();

        final Set<String> bundles = SourceTriggerBundles.carrying(environment, TRIGGER);

        assertThat(bundles).containsExactly(BUNDLE);
    }

    @Test
    void shouldExcludeTheTriggerItselfFromTheBundles() {

        final FakeSourceEnvironment environment = FakeSourceEnvironment.builder()
            .withType(annotationDeclaration(TRIGGER).withAnnotation(FakeSourceAnnotation.of(TRIGGER)))
            .build();

        final Set<String> bundles = SourceTriggerBundles.carrying(environment, TRIGGER);

        assertThat(bundles).isEmpty();
    }

    @Test
    void shouldDiscoverBundleWhenAnotherBundleCarriesIt() {

        final String composed = ANNOTATION_PACKAGE + ".ReadOnlyApi";

        final FakeSourceEnvironment environment = FakeSourceEnvironment.builder()
            .withType(annotationDeclaration(BUNDLE).withAnnotation(FakeSourceAnnotation.of(TRIGGER)))
            .withType(annotationDeclaration(composed)
                .withAnnotation(FakeSourceAnnotation.of(BUNDLE).withMeta(FakeSourceAnnotation.of(TRIGGER))))
            .build();

        final Set<String> bundles = SourceTriggerBundles.carrying(environment, TRIGGER);

        assertThat(bundles).containsExactlyInAnyOrder(BUNDLE, composed);
    }

    @Test
    void shouldReturnNoBundlesWhenThePackageCannotBeEnumerated() {

        final Set<String> bundles = SourceTriggerBundles.carrying(new FakeSourceEnvironment(), TRIGGER);

        assertThat(bundles).isEmpty();
    }

    @Test
    void shouldReportTriggerWhenTheDeclarationUsesBundle() {

        final FakeSourceType declaration
            = pallet().withAnnotation(FakeSourceAnnotation.of(BUNDLE).withMeta(FakeSourceAnnotation.of(TRIGGER)));

        assertThat(SourceTriggerBundles.carries(declaration, TRIGGER)).isTrue();
    }

    @Test
    void shouldListTheBundleWrittenOnTheDeclaration() {

        final FakeSourceType declaration
            = pallet().withAnnotation(FakeSourceAnnotation.of(BUNDLE).withMeta(FakeSourceAnnotation.of(TRIGGER)))
                .withAnnotation(FakeSourceAnnotation.of(UNRELATED));

        assertThat(SourceTriggerBundles.bundlesOn(declaration, TRIGGER)).extracting(SourceAnnotation::qualifiedName)
            .containsExactly(BUNDLE);
    }

    @Test
    void shouldListNoBundleWhenTheTriggerIsWrittenDirectly() {

        final FakeSourceType declaration = pallet().withAnnotation(FakeSourceAnnotation.of(TRIGGER));

        assertThat(SourceTriggerBundles.bundlesOn(declaration, TRIGGER)).isEmpty();
    }

    @Test
    void shouldReportTriggerWhenApplicationBundleCarriesIt() {

        final FakeSourceType declaration
            = pallet().withAnnotation(FakeSourceAnnotation.of(TEAM_CRUD).withMeta(FakeSourceAnnotation.of(TRIGGER)));

        assertThat(SourceTriggerBundles.carries(declaration, TRIGGER)).isTrue();
    }

    @Test
    void shouldListApplicationBundleWhenItIsComposedOfAnotherApplicationBundle() {

        final FakeSourceAnnotation inner
            = FakeSourceAnnotation.of(TEAM_CRUD).withMeta(FakeSourceAnnotation.of(TRIGGER));
        final FakeSourceType declaration
            = pallet().withAnnotation(FakeSourceAnnotation.of(AUDITED_TEAM_CRUD).withMeta(inner));

        assertThat(SourceTriggerBundles.bundlesOn(declaration, TRIGGER)).extracting(SourceAnnotation::qualifiedName)
            .containsExactly(AUDITED_TEAM_CRUD);
    }

    @Test
    void shouldTerminateWhenApplicationBundlesComposeEachOther() {

        final FakeSourceAnnotation first = FakeSourceAnnotation.of(TEAM_CRUD);
        final FakeSourceAnnotation second = FakeSourceAnnotation.of(AUDITED_TEAM_CRUD).withMeta(first);
        first.withMeta(second);

        assertThat(SourceTriggerBundles.carries(pallet().withAnnotation(first), TRIGGER)).isFalse();
    }

    @Test
    void shouldIgnoreTriggerWhenOnlyPlatformAnnotationCarriesIt() {

        final FakeSourceType declaration = pallet().withAnnotation(
            FakeSourceAnnotation.of("java.lang.annotation.Documented").withMeta(FakeSourceAnnotation.of(TRIGGER)));

        assertThat(SourceTriggerBundles.carries(declaration, TRIGGER)).isFalse();
    }

    private static FakeSourceType pallet() {

        return FakeSourceType.of("com.example.Pallet", SourceShape.RECORD, List.of(), List.of());
    }
}
