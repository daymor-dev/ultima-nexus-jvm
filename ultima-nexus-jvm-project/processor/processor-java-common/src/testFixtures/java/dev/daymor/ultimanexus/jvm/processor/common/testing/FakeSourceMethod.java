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

import dev.daymor.ultimanexus.jvm.processor.source.SourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.source.SourceMethod;
import dev.daymor.ultimanexus.jvm.processor.source.SourceProperty;
import dev.daymor.ultimanexus.jvm.processor.source.SourceTypeRef;

/**
 * A {@link SourceMethod} assembled by a test rather than read from a compiler.
 *
 * <p>
 * Resolvers written against the neutral model are pure, so driving them with a
 * fake is both sufficient and far faster than invoking a compiler; the model's
 * own agreement with each compiler is proven in its backend's integration
 * tests.
 * </p>
 *
 * {@snippet :
 *
 * FakeSourceMethod method = FakeSourceMethod.of("redeem", "com.example.Voucher").asStatic();
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class FakeSourceMethod implements SourceMethod {

    /** The method name. */
    private final String name;

    /** The qualified name of the declared return type. */
    private final String returnTypeName;

    /** The annotations the method carries. */
    private final List<SourceAnnotation> declaredAnnotations = new ArrayList<>();

    /** The declared parameters. */
    private final List<SourceProperty> declaredParameters = new ArrayList<>();

    /** Whether the method is static. */
    private boolean staticMethod;

    /** Whether the method is public. */
    private boolean publicMethod = true;

    /** Whether the method is declared without a body. */
    private boolean abstractMethod;

    private FakeSourceMethod(final String name, final String returnTypeName) {

        this.name = name;
        this.returnTypeName = returnTypeName;
    }

    /**
     * Creates a public instance method.
     *
     * @param  name           the method name
     * @param  returnTypeName the qualified return-type name
     * @return                the fake method
     */
    public static FakeSourceMethod of(final String name, final String returnTypeName) {

        return new FakeSourceMethod(name, returnTypeName);
    }

    /**
     * Marks the method static.
     *
     * @return this fake, for chaining
     */
    public FakeSourceMethod asStatic() {

        staticMethod = true;
        return this;
    }

    /**
     * Marks the method non-public.
     *
     * @return this fake, for chaining
     */
    public FakeSourceMethod notPublic() {

        publicMethod = false;
        return this;
    }

    /**
     * Marks the method as declared without a body.
     *
     * @return this fake, for chaining
     */
    public FakeSourceMethod asAbstract() {

        abstractMethod = true;
        return this;
    }

    /**
     * Adds an annotation to the method.
     *
     * @param  annotation the annotation to add
     * @return            this fake, for chaining
     */
    public FakeSourceMethod withAnnotation(final SourceAnnotation annotation) {

        declaredAnnotations.add(annotation);
        return this;
    }

    /**
     * Adds a parameter to the method.
     *
     * @param  parameter the parameter to add
     * @return           this fake, for chaining
     */
    public FakeSourceMethod withParameter(final SourceProperty parameter) {

        declaredParameters.add(parameter);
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
    public SourceTypeRef returnType() {

        return new FakeSourceTypeRef(returnTypeName);
    }

    @Override
    public List<SourceProperty> parameters() {

        return List.copyOf(declaredParameters);
    }

    @Override
    public boolean isAbstract() {

        return abstractMethod;
    }

    @Override
    public boolean isStatic() {

        return staticMethod;
    }

    @Override
    public boolean isPublic() {

        return publicMethod;
    }
}
