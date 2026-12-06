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

package dev.daymor.ultimanexus.jvm.processor.common.testing;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

import dev.daymor.ultimanexus.jvm.processor.source.SourceAnnotation;

/**
 * A {@link SourceAnnotation} whose attributes are supplied by a test.
 *
 * <p>
 * Only attributes explicitly added are reported as present, mirroring how a
 * real compiler exposes written-versus-defaulted attributes; that distinction
 * is what several resolvers key their behaviour on.
 * </p>
 *
 * {@snippet :
 *
 * SourceAnnotation cached = FakeSourceAnnotation.of("com.example.Cached").with("ttl", "PT5M");
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class FakeSourceAnnotation implements SourceAnnotation {

    /** The annotation's fully qualified name. */
    private final String annotationName;

    /** The attributes written at the declaration site, in order. */
    private final Map<String, Object> attributes = new LinkedHashMap<>();

    /** The annotations written on this annotation's own type. */
    private final List<SourceAnnotation> declaredMetas = new ArrayList<>();

    private FakeSourceAnnotation(final String annotationName) {

        this.annotationName = annotationName;
    }

    /**
     * Creates an annotation with no attributes.
     *
     * @param  annotationName the fully qualified annotation name
     * @return                the fake annotation
     */
    public static FakeSourceAnnotation of(final String annotationName) {

        return new FakeSourceAnnotation(annotationName);
    }

    /**
     * Adds an explicitly written attribute.
     *
     * @param  attribute the attribute name
     * @param  value     the attribute value
     * @return           this fake, for chaining
     */
    public FakeSourceAnnotation with(final String attribute, final Object value) {

        attributes.put(attribute, value);
        return this;
    }

    /**
     * Adds an annotation on this annotation's own type.
     *
     * @param  metaAnnotation the meta-annotation to add
     * @return                this fake, for chaining
     */
    public FakeSourceAnnotation withMeta(final SourceAnnotation metaAnnotation) {

        declaredMetas.add(metaAnnotation);
        return this;
    }

    @Override
    public String qualifiedName() {

        return annotationName;
    }

    @Override
    public boolean hasAttribute(final String attribute) {

        return attributes.containsKey(attribute);
    }

    @Override
    public Optional<String> stringValue(final String attribute) {

        return value(attribute).map(String::valueOf);
    }

    @Override
    public Optional<Boolean> booleanValue(final String attribute) {

        return value(attribute).filter(Boolean.class::isInstance).map(Boolean.class::cast);
    }

    @Override
    public Optional<Integer> intValue(final String attribute) {

        return value(attribute).filter(Number.class::isInstance).map(Number.class::cast).map(Number::intValue);
    }

    @Override
    public Optional<Long> longValue(final String attribute) {

        return value(attribute).filter(Number.class::isInstance).map(Number.class::cast).map(Number::longValue);
    }

    @Override
    public List<String> stringArrayValue(final String attribute) {

        return listOf(attribute, Object.class, String::valueOf);
    }

    @Override
    public List<String> enumArrayValue(final String attribute) {

        return listOf(attribute, Object.class, String::valueOf);
    }

    @Override
    public List<Integer> intArrayValue(final String attribute) {

        return listOf(attribute, Number.class, Number::intValue);
    }

    @Override
    public Optional<String> enumValue(final String attribute) {

        return value(attribute).map(String::valueOf);
    }

    @Override
    public Optional<String> classValue(final String attribute) {

        return value(attribute).map(String::valueOf);
    }

    @Override
    public List<String> classArrayValue(final String attribute) {

        return listOf(attribute, Object.class, String::valueOf);
    }

    @Override
    public Optional<SourceAnnotation> annotationValue(final String attribute) {

        return value(attribute).filter(SourceAnnotation.class::isInstance).map(SourceAnnotation.class::cast);
    }

    @Override
    public List<SourceAnnotation> annotationArrayValue(final String attribute) {

        return listOf(attribute, SourceAnnotation.class, Function.identity());
    }

    @Override
    public List<SourceAnnotation> metaAnnotations() {

        return List.copyOf(declaredMetas);
    }

    private Optional<Object> value(final String attribute) {

        return Optional.ofNullable(attributes.get(attribute));
    }

    // Reads a written attribute as a list, a single value counting as a list of one; entries of another type are
    // left out, as a compiler would never hand them to that accessor.
    private <T, R> List<R> listOf(final String attribute, final Class<T> type, final Function<? super T, R> read) {

        final Object raw = attributes.get(attribute);
        final List<?> entries;

        if (raw instanceof final List<?> values) {

            entries = values;
        } else if (raw == null) {

            entries = List.of();
        } else {

            entries = List.of(raw);
        }
        return entries.stream().filter(type::isInstance).map(type::cast).map(read).toList();
    }
}
