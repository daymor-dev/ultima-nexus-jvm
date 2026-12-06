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

package dev.daymor.ultimanexus.jvm.processor.source.javac;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import javax.lang.model.element.AnnotationMirror;
import javax.lang.model.element.AnnotationValue;

import dev.daymor.ultimanexus.jvm.processor.source.SourceAnnotation;

/**
 * {@link SourceAnnotation} backed by a Java {@link AnnotationMirror}.
 *
 * <p>
 * Only attributes written explicitly at the declaration site are visible: the
 * mirror's element values carry exactly those, which is what gives the
 * "explicit versus defaulted" distinction the contract promises.
 * </p>
 *
 * {@snippet :
 *
 * SourceAnnotation annotation = new JavacSourceAnnotation(mirror);
 *
 * Optional<String> role = annotation.stringValue("role");
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class JavacSourceAnnotation implements SourceAnnotation {

    /** The wrapped annotation mirror. */
    private final AnnotationMirror mirror;

    /**
     * Wraps an annotation mirror.
     *
     * @param mirror the mirror to wrap
     */
    public JavacSourceAnnotation(final AnnotationMirror mirror) {

        this.mirror = mirror;
    }

    @Override
    public String qualifiedName() {

        return mirror.getAnnotationType().toString();
    }

    @Override
    public boolean hasAttribute(final String attribute) {

        return JavacAnnotationValues.valueOf(mirror, attribute).isPresent();
    }

    @Override
    public Optional<String> stringValue(final String attribute) {

        return JavacAnnotationValues.scalar(mirror, attribute).map(String::valueOf);
    }

    @Override
    public Optional<Boolean> booleanValue(final String attribute) {

        return JavacAnnotationValues.scalar(mirror, attribute)
            .filter(Boolean.class::isInstance)
            .map(Boolean.class::cast);
    }

    @Override
    public Optional<Integer> intValue(final String attribute) {

        return JavacAnnotationValues.scalar(mirror, attribute)
            .filter(Number.class::isInstance)
            .map(Number.class::cast)
            .map(Number::intValue);
    }

    @Override
    public Optional<Long> longValue(final String attribute) {

        return JavacAnnotationValues.scalar(mirror, attribute)
            .filter(Number.class::isInstance)
            .map(Number.class::cast)
            .map(Number::longValue);
    }

    @Override
    public Optional<String> enumValue(final String attribute) {

        return JavacAnnotationValues.scalar(mirror, attribute)
            .map(String::valueOf)
            .map(JavacAnnotationValues::simpleName);
    }

    @Override
    public List<String> stringArrayValue(final String attribute) {

        return JavacAnnotationValues.array(mirror, attribute)
            .stream()
            .map(AnnotationValue::getValue)
            .map(String::valueOf)
            .toList();
    }

    @Override
    public List<String> enumArrayValue(final String attribute) {

        return JavacAnnotationValues.array(mirror, attribute)
            .stream()
            .map(AnnotationValue::getValue)
            .map(String::valueOf)
            .map(JavacAnnotationValues::simpleName)
            .toList();
    }

    @Override
    public List<Integer> intArrayValue(final String attribute) {

        return JavacAnnotationValues.array(mirror, attribute)
            .stream()
            .map(AnnotationValue::getValue)
            .filter(Number.class::isInstance)
            .map(Number.class::cast)
            .map(Number::intValue)
            .toList();
    }

    @Override
    public Optional<String> classValue(final String attribute) {

        return JavacAnnotationValues.scalar(mirror, attribute).map(String::valueOf);
    }

    @Override
    public List<String> classArrayValue(final String attribute) {

        return JavacAnnotationValues.array(mirror, attribute)
            .stream()
            .map(AnnotationValue::getValue)
            .map(String::valueOf)
            .toList();
    }

    @Override
    public Optional<SourceAnnotation> annotationValue(final String attribute) {

        return JavacAnnotationValues.scalar(mirror, attribute)
            .filter(AnnotationMirror.class::isInstance)
            .map(AnnotationMirror.class::cast)
            .map(JavacSourceAnnotation::new);
    }

    @Override
    public List<SourceAnnotation> annotationArrayValue(final String attribute) {

        final List<SourceAnnotation> nested = new ArrayList<>();

        for (final AnnotationValue value: JavacAnnotationValues.array(mirror, attribute)) {

            if (value.getValue() instanceof final AnnotationMirror nestedMirror) {

                nested.add(new JavacSourceAnnotation(nestedMirror));
            }
        }
        return List.copyOf(nested);
    }

    @Override
    public List<SourceAnnotation> metaAnnotations() {

        return mirror.getAnnotationType()
            .asElement()
            .getAnnotationMirrors()
            .stream()
            .map(AnnotationMirror.class::cast)
            .<SourceAnnotation>map(JavacSourceAnnotation::new)
            .toList();
    }
}
