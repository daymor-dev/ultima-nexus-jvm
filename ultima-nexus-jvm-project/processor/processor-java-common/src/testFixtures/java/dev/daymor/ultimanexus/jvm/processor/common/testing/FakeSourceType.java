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
import com.squareup.javapoet.ClassName;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.source.SourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.source.SourceMethod;
import dev.daymor.ultimanexus.jvm.processor.source.SourceProperty;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceTypeRef;

/**
 * A {@link SourceType} assembled by a test rather than read from a compiler.
 *
 * {@snippet :
 *
 * FakeSourceType type = FakeSourceType.of("com.example.Voucher", SourceShape.RECORD, List.of("code"), List.of(method));
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SuppressWarnings("PMD.TooManyMethods")
public final class FakeSourceType implements SourceType {

    /** The type's qualified name. */
    private final String declaredName;

    /** The declaration shape. */
    private final SourceShape declaredShape;

    /** The type's properties, in declaration order. */
    private final List<SourceProperty> declaredProperties;

    /** The type's declared methods. */
    private final List<SourceMethod> declaredMethods;

    /** The annotations the type carries. */
    private final List<SourceAnnotation> declaredAnnotations = new ArrayList<>();

    /** The formal type-parameter names, in declaration order. */
    private final List<String> declaredTypeParameterNames = new ArrayList<>();

    /** The enum constant names {@link #enumConstantNames()} reports. */
    private final List<String> declaredEnumConstantNames = new ArrayList<>();

    /** The interfaces the type implements. */
    private final List<SourceTypeRef> declaredInterfaces = new ArrayList<>();

    /** The types declared inside this one, which a reader may have to descend into. */
    private final List<SourceType> declaredNestedTypes = new ArrayList<>();

    /** The type this one is declared inside, set when a test nests it. */
    private @Nullable SourceType declaredEnclosing;

    /** The superclass the type extends, when the test supplied one. */
    private @Nullable SourceTypeRef declaredSuperclass;

    private FakeSourceType(
        final String declaredName, final SourceShape declaredShape, final List<SourceProperty> declaredProperties,
        final List<SourceMethod> declaredMethods) {

        this.declaredName = declaredName;
        this.declaredShape = declaredShape;
        this.declaredProperties = List.copyOf(declaredProperties);
        this.declaredMethods = List.copyOf(declaredMethods);
    }

    /**
     * Creates a type from already-built properties, so a test can annotate
     * individual properties before handing them over.
     *
     * @param  declaredName       the qualified type name
     * @param  declaredShape      the declaration shape
     * @param  declaredProperties the properties, in declaration order
     * @param  declaredMethods    the declared methods
     * @return                    the fake type
     */
    public static FakeSourceType withProperties(
        final String declaredName, final SourceShape declaredShape,
        final List<? extends SourceProperty> declaredProperties, final List<? extends SourceMethod> declaredMethods) {

        return new FakeSourceType(declaredName, declaredShape, List.copyOf(declaredProperties),
            List.copyOf(declaredMethods));
    }

    /**
     * Creates a type whose declaredProperties are named by the given strings.
     *
     * @param  declaredName    the qualified type name
     * @param  declaredShape   the declaration shape
     * @param  propertyNames   the property names, in declaration order
     * @param  declaredMethods the declared methods
     * @return                 the fake type
     */
    public static FakeSourceType of(
        final String declaredName, final SourceShape declaredShape, final List<String> propertyNames,
        final List<? extends SourceMethod> declaredMethods) {

        final List<SourceProperty> declaredProperties = new ArrayList<>();

        for (final String propertyName: propertyNames) {

            declaredProperties.add(FakeSourceProperty.of(propertyName, "java.lang.String"));
        }
        return new FakeSourceType(declaredName, declaredShape, declaredProperties, List.copyOf(declaredMethods));
    }

    /**
     * Adds an annotation to the type.
     *
     * @param  annotation the annotation to add
     * @return            this fake, for chaining
     */
    public FakeSourceType withAnnotation(final SourceAnnotation annotation) {

        declaredAnnotations.add(annotation);
        return this;
    }

    /**
     * Adds a nested type to this one, so a reader that must descend into the
     * declarations enclosed by an application class can be exercised. A nested fake reports this type as its
     * {@linkplain #enclosingType() enclosing type}, so a reader that must climb out of an entity can be exercised
     * as well.
     *
     * @param  nested the type declared inside this one
     * @return        this fake, for chaining
     */
    public FakeSourceType withNestedType(final SourceType nested) {

        declaredNestedTypes.add(nested);

        if (nested instanceof final FakeSourceType fake) {

            fake.declaredEnclosing = this;
        }
        return this;
    }

    @Override
    public String simpleName() {

        return declaredName.substring(declaredName.lastIndexOf('.') + 1);
    }

    @Override
    public String qualifiedName() {

        return declaredName;
    }

    @Override
    public String packageName() {

        final int lastDot = declaredName.lastIndexOf('.');

        if (lastDot < 0) {

            return "";
        }
        return declaredName.substring(0, lastDot);
    }

    @Override
    public ClassName className() {

        return ClassName.get(packageName(), simpleName());
    }

    @Override
    public SourceShape shape() {

        return declaredShape;
    }

    @Override
    public List<SourceProperty> properties() {

        return declaredProperties;
    }

    @Override
    public List<SourceMethod> methods() {

        return declaredMethods;
    }

    @Override
    public List<SourceTypeRef> interfaces() {

        return List.copyOf(declaredInterfaces);
    }

    /**
     * Declares the interfaces this type implements.
     *
     * @param  interfaceRefs the implemented interfaces, in declaration order
     * @return               this fake, for chaining
     */
    public FakeSourceType withInterfaces(final List<? extends SourceTypeRef> interfaceRefs) {

        declaredInterfaces.clear();
        declaredInterfaces.addAll(interfaceRefs);
        return this;
    }

    @Override
    public Optional<SourceTypeRef> superclass() {

        return Optional.ofNullable(declaredSuperclass);
    }

    /**
     * Declares the superclass this type extends.
     *
     * @param  superclassRef the extended superclass
     * @return               this fake, for chaining
     */
    public FakeSourceType withSuperclass(final SourceTypeRef superclassRef) {

        declaredSuperclass = superclassRef;
        return this;
    }

    @Override
    public Optional<SourceType> enclosingType() {

        return Optional.ofNullable(declaredEnclosing);
    }

    @Override
    public List<SourceType> nestedTypes() {

        return List.copyOf(declaredNestedTypes);
    }

    @Override
    public List<String> typeParameterNames() {

        return List.copyOf(declaredTypeParameterNames);
    }

    @Override
    public List<String> enumConstantNames() {

        return List.copyOf(declaredEnumConstantNames);
    }

    /**
     * Declares the enum constant names, so a test can exercise a reader
     * that needs a sample value for an enum-typed field.
     *
     * @param  names the constant names in declaration order
     * @return       this fake, for chaining
     */
    public FakeSourceType withEnumConstants(final List<String> names) {

        declaredEnumConstantNames.clear();
        declaredEnumConstantNames.addAll(names);
        return this;
    }

    /**
     * Declares the formal type-parameter names, so a test can exercise
     * generic-hierarchy resolution.
     *
     * @param  names the formal type-parameter names, in declaration order
     * @return       this fake, for chaining
     */
    public FakeSourceType withTypeParameters(final List<String> names) {

        declaredTypeParameterNames.clear();
        declaredTypeParameterNames.addAll(names);
        return this;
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
    public Optional<SourceAnnotation> annotation(final String annotationName) {

        return declaredAnnotations.stream().filter(found -> found.qualifiedName().equals(annotationName)).findFirst();
    }
}
