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
import java.util.function.Predicate;

import com.squareup.javapoet.AnnotationSpec;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the {@link SourceElement} default annotation-presence check.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class SourceElementTest {

    /** A representative annotation name used across the cases. */
    private static final String SECURED = "dev.daymor.ultimanexus.jvm.annotation.Secured";

    @Test
    void shouldReportAnnotationPresentWhenLookupResolves() {

        final SourceElement element = new FakeElement(Optional.of(new FakeAnnotation(SECURED)));

        final boolean present = element.hasAnnotation(SECURED);

        assertThat(present).isTrue();
    }

    @Test
    void shouldReportAnnotationAbsentWhenLookupIsEmpty() {

        final SourceElement element = new FakeElement(Optional.empty());

        final boolean present = element.hasAnnotation(SECURED);

        assertThat(present).isFalse();
    }

    /**
     * Minimal {@link SourceElement} whose lookup result is fixed by the test.
     *
     * @param resolved the annotation the lookup resolves to
     */
    private record FakeElement(Optional<SourceAnnotation> resolved) implements SourceElement {

        @Override
        public String simpleName() {

            return "Fake";
        }

        @Override
        public List<SourceAnnotation> annotations() {

            return resolved.map(List::of).orElseGet(List::of);
        }

        @Override
        public Optional<SourceAnnotation> annotation(final String qualifiedName) {

            return resolved.filter(annotation -> annotation.qualifiedName().equals(qualifiedName));
        }

        @Override
        public List<AnnotationSpec> annotationSpecs(final Predicate<String> propagated) {

            return List.of();
        }
    }

    /**
     * Minimal {@link SourceAnnotation} carrying only its name.
     *
     * @param qualifiedName the annotation's fully qualified name
     */
    private record FakeAnnotation(String qualifiedName) implements SourceAnnotation {

        @Override
        public boolean hasAttribute(final String attribute) {

            return false;
        }

        @Override
        public Optional<String> stringValue(final String attribute) {

            return Optional.empty();
        }

        @Override
        public Optional<Boolean> booleanValue(final String attribute) {

            return Optional.empty();
        }

        @Override
        public Optional<Integer> intValue(final String attribute) {

            return Optional.empty();
        }

        @Override
        public Optional<String> enumValue(final String attribute) {

            return Optional.empty();
        }

        @Override
        public Optional<Long> longValue(final String attribute) {

            return Optional.empty();
        }

        @Override
        public List<String> stringArrayValue(final String attribute) {

            return List.of();
        }

        @Override
        public List<String> enumArrayValue(final String attribute) {

            return List.of();
        }

        @Override
        public List<Integer> intArrayValue(final String attribute) {

            return List.of();
        }

        @Override
        public Optional<String> classValue(final String attribute) {

            return Optional.empty();
        }

        @Override
        public List<String> classArrayValue(final String attribute) {

            return List.of();
        }

        @Override
        public Optional<SourceAnnotation> annotationValue(final String attribute) {

            return Optional.empty();
        }

        @Override
        public List<SourceAnnotation> annotationArrayValue(final String attribute) {

            return List.of();
        }

        @Override
        public List<SourceAnnotation> metaAnnotations() {

            return List.of();
        }
    }
}
