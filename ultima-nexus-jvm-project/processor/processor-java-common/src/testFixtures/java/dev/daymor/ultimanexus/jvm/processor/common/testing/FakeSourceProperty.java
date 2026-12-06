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
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

import com.squareup.javapoet.AnnotationSpec;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.source.SourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.source.SourceProperty;
import dev.daymor.ultimanexus.jvm.processor.source.SourceTypeRef;

/**
 * A {@link SourceProperty} assembled by a test rather than read from a
 * compiler.
 *
 * {@snippet :
 *
 * SourceProperty property = FakeSourceProperty.of("code", "java.lang.String");
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class FakeSourceProperty implements SourceProperty {

    /** The property name. */
    private final String name;

    /** The qualified name of the declared type. */
    private final String typeName;

    /** The annotations the property carries. */
    private final List<SourceAnnotation> declaredAnnotations = new ArrayList<>();

    /** Whether the property admits null. */
    private boolean nullable;

    /** An explicit type reference, when the bare name is not enough. */
    @Nullable
    private SourceTypeRef typeRef;

    private FakeSourceProperty(final String name, final String typeName) {

        this.name = name;
        this.typeName = typeName;
    }

    /**
     * Creates a non-null property.
     *
     * @param  name     the property name
     * @param  typeName the qualified type name
     * @return          the fake property
     */
    public static FakeSourceProperty of(final String name, final String typeName) {

        return new FakeSourceProperty(name, typeName);
    }

    /**
     * Marks the property nullable.
     *
     * @return this fake, for chaining
     */
    public FakeSourceProperty asNullable() {

        nullable = true;
        return this;
    }

    /**
     * Gives the property an explicit type reference.
     *
     * <p>
     * A relationship is inferred from the type's resolved declaration, so a
     * probe that exercises inference supplies a reference that resolves rather
     * than the bare type name.
     * </p>
     *
     * @param  reference the type reference the property is declared with
     * @return           this fake, for chaining
     */
    public FakeSourceProperty ofType(final SourceTypeRef reference) {

        typeRef = reference;
        return this;
    }

    /**
     * Adds an annotation to the property.
     *
     * @param  annotation the annotation to add
     * @return            this fake, for chaining
     */
    public FakeSourceProperty withAnnotation(final SourceAnnotation annotation) {

        declaredAnnotations.add(annotation);
        return this;
    }

    @Override
    public String simpleName() {

        return name;
    }

    @Override
    public List<SourceAnnotation> annotations() {

        return List.copyOf(declaredAnnotations);
    }

    @Override
    public List<AnnotationSpec> annotationSpecs(final Predicate<String> propagated) {

        return FakeAnnotationSpecs.copy(declaredAnnotations, propagated);
    }

    @Override
    public Optional<SourceAnnotation> annotation(final String qualifiedName) {

        return declaredAnnotations.stream().filter(found -> found.qualifiedName().equals(qualifiedName)).findFirst();
    }

    @Override
    public SourceTypeRef type() {

        if (typeRef == null) {

            return new FakeSourceTypeRef(typeName);
        }
        return typeRef;
    }

    @Override
    public boolean isNullable() {

        return nullable;
    }

    @Override
    public boolean isTransient() {

        return false;
    }
}
