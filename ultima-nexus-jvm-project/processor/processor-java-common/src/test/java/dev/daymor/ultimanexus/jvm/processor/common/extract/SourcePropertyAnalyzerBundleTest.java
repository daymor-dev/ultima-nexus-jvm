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

package dev.daymor.ultimanexus.jvm.processor.common.extract;

import java.util.List;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.spi.EntityGenerationExtensions;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for recognising an entity whose trigger is carried by a bundling
 * annotation rather than written directly.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class SourcePropertyAnalyzerBundleTest {

    /** The framework's annotation package. */
    private static final String ANNOTATION_PACKAGE = "dev.daymor.ultimanexus.jvm.annotation";

    /** The stack generation trigger. */
    private static final String TRIGGER = ANNOTATION_PACKAGE + ".GenerateStack";

    /** A framework annotation that bundles the trigger. */
    private static final String BUNDLE = ANNOTATION_PACKAGE + ".CrudApi";

    /** A framework annotation that bundles the bundle, one level further out. */
    private static final String NESTED_BUNDLE = ANNOTATION_PACKAGE + ".SecuredCrudApi";

    /** A framework annotation carrying no trigger. */
    private static final String UNRELATED = ANNOTATION_PACKAGE + ".Masked";

    /** The registered persistence extensions, none for these cases. */
    private static final EntityGenerationExtensions NO_EXTENSIONS = EntityGenerationExtensions.empty();

    @Test
    void shouldRecogniseTheEntityWhenTheTriggerIsWrittenDirectly() {

        assertThat(SourcePropertyAnalyzer.isEntityType(annotated(FakeSourceAnnotation.of(TRIGGER)), NO_EXTENSIONS))
            .isTrue();
    }

    @Test
    void shouldRecogniseTheEntityWhenTheTriggerIsCarriedByBundle() {

        final FakeSourceType type
            = annotated(FakeSourceAnnotation.of(BUNDLE).withMeta(FakeSourceAnnotation.of(TRIGGER)));

        assertThat(SourcePropertyAnalyzer.isEntityType(type, NO_EXTENSIONS))
            .as("a field typed by a bundle-annotated record is the relationship a direct one would be")
            .isTrue();
    }

    @Test
    void shouldRecogniseTheEntityWhenTheBundleItselfBundlesAnother() {

        final FakeSourceType type = annotated(FakeSourceAnnotation.of(NESTED_BUNDLE)
            .withMeta(FakeSourceAnnotation.of(BUNDLE).withMeta(FakeSourceAnnotation.of(TRIGGER))));

        assertThat(SourcePropertyAnalyzer.isEntityType(type, NO_EXTENSIONS))
            .as("@SecuredCrudApi reaches the trigger through @CrudApi, so the walk must not stop at one level")
            .isTrue();
    }

    @Test
    void shouldNotRecogniseTheEntityWhenNoTriggerIsCarried() {

        assertThat(SourcePropertyAnalyzer.isEntityType(annotated(FakeSourceAnnotation.of(UNRELATED)), NO_EXTENSIONS))
            .as("widening to bundles must not make every annotated type a relationship target")
            .isFalse();
    }

    private static FakeSourceType annotated(final FakeSourceAnnotation annotation) {

        return FakeSourceType.of("com.example.Region", SourceShape.RECORD, List.of(), List.of())
            .withAnnotation(annotation);
    }
}
