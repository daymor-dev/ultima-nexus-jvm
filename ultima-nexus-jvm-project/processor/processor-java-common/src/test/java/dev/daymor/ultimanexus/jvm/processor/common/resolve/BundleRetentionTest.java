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

import org.assertj.core.api.InstanceOfAssertFactories;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link BundleRetention}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class BundleRetentionTest {

    /** The Java retention meta-annotation. */
    private static final String JAVA_RETENTION = "java.lang.annotation.Retention";

    /** The attribute a retention meta-annotation declares its policy in. */
    private static final String VALUE = "value";

    /** The source-only retention policy. */
    private static final String SOURCE = "SOURCE";

    /** The stack trigger an application bundle carries. */
    private static final String STACK = "dev.daymor.ultimanexus.jvm.annotation.GenerateStack";

    /** An application-declared bundle. */
    private static final String TEAM_CRUD = "com.acme.bundle.TeamCrud";

    @Test
    void shouldReportErasureWhenApplicationBundleIsSourceRetained() {

        final FakeSourceType bundle
            = declaration(TEAM_CRUD).withAnnotation(FakeSourceAnnotation.of(JAVA_RETENTION).with(VALUE, SOURCE))
                .withAnnotation(FakeSourceAnnotation.of(STACK));

        assertThat(BundleRetention.isErased(bundle)).isTrue();
    }

    @Test
    void shouldReportErasureWhenKotlinBundleIsSourceRetained() {

        final FakeSourceType bundle = declaration(TEAM_CRUD)
            .withAnnotation(FakeSourceAnnotation.of("kotlin.annotation.Retention").with(VALUE, SOURCE))
            .withAnnotation(FakeSourceAnnotation.of(STACK));

        assertThat(BundleRetention.isErased(bundle)).isTrue();
    }

    @Test
    void shouldReportErasureWhenBundleComposesFrameworkThroughAnotherBundle() {

        final FakeSourceType bundle
            = declaration(TEAM_CRUD).withAnnotation(FakeSourceAnnotation.of(JAVA_RETENTION).with(VALUE, SOURCE))
                .withAnnotation(
                    FakeSourceAnnotation.of("com.acme.bundle.BaseCrud").withMeta(FakeSourceAnnotation.of(STACK)));

        assertThat(BundleRetention.isErased(bundle)).isTrue();
    }

    @Test
    void shouldAcceptBundleWhenClassRetained() {

        final FakeSourceType bundle
            = declaration(TEAM_CRUD).withAnnotation(FakeSourceAnnotation.of(JAVA_RETENTION).with(VALUE, "CLASS"))
                .withAnnotation(FakeSourceAnnotation.of(STACK));

        assertThat(BundleRetention.isErased(bundle)).isFalse();
    }

    @Test
    void shouldAcceptBundleWhenNoRetentionIsDeclared() {

        final FakeSourceType bundle = declaration(TEAM_CRUD).withAnnotation(FakeSourceAnnotation.of(STACK));

        assertThat(BundleRetention.isErased(bundle)).isFalse();
    }

    @Test
    void shouldAcceptSourceAnnotationWhenItComposesNoFrameworkAnnotation() {

        final FakeSourceType marker = declaration("com.acme.Marker")
            .withAnnotation(FakeSourceAnnotation.of(JAVA_RETENTION).with(VALUE, SOURCE));

        assertThat(BundleRetention.isErased(marker)).isFalse();
    }

    @Test
    void shouldLeaveFrameworkAnnotationWhenItIsSourceRetained() {

        final FakeSourceType framework = declaration("dev.daymor.ultimanexus.jvm.annotation.ReadOnlyApi")
            .withAnnotation(FakeSourceAnnotation.of(JAVA_RETENTION).with(VALUE, SOURCE))
            .withAnnotation(FakeSourceAnnotation.of(STACK));

        assertThat(BundleRetention.isErased(framework)).isFalse();
    }

    @Test
    void shouldReportErrorNamingTheBundleAndTheFixWhenBundleIsErased() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();
        final FakeSourceType bundle
            = declaration(TEAM_CRUD).withAnnotation(FakeSourceAnnotation.of(JAVA_RETENTION).with(VALUE, SOURCE))
                .withAnnotation(FakeSourceAnnotation.of(STACK));

        BundleRetention.report(List.of(bundle), environment);

        assertThat(environment.recorded().errors()).singleElement(InstanceOfAssertFactories.STRING)
            .startsWith("@TeamCrud ")
            .contains("@Retention(RetentionPolicy.CLASS)");
    }

    @Test
    void shouldReportNothingWhenBundleIsClassRetained() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        BundleRetention.report(List.of(declaration(TEAM_CRUD).withAnnotation(FakeSourceAnnotation.of(STACK))),
            environment);

        assertThat(environment.recorded().errors()).isEmpty();
    }

    private static FakeSourceType declaration(final String qualifiedName) {

        return FakeSourceType.of(qualifiedName, SourceShape.INTERFACE, List.of(), List.of());
    }
}
