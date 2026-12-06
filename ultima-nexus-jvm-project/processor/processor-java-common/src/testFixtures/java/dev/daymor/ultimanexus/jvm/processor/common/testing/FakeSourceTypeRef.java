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

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeVariableName;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.source.SourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceTypeRef;

/**
 * A {@link SourceTypeRef} identified only by its qualified name.
 *
 * {@snippet :
 *
 * SourceTypeRef ref = new FakeSourceTypeRef("com.example.Voucher");
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class FakeSourceTypeRef implements SourceTypeRef {

    /** The name denoting the absence of a return type. */
    private static final String VOID_NAME = "void";

    /** The qualified name this reference points at. */
    private final String declaredName;

    /** The type arguments written at this use site. */
    private final List<SourceTypeRef> declaredArguments = new ArrayList<>();

    /** The declaration this reference resolves to, when the test supplied one. */
    private @Nullable SourceType resolvedDeclaration;

    /** Whether this reference denotes a type variable rather than a class. */
    private boolean typeVariable;

    /**
     * Creates a reference to a named type.
     *
     * @param declaredName the qualified type name, or {@code void}
     */
    public FakeSourceTypeRef(final String declaredName) {

        this.declaredName = declaredName;
    }

    /**
     * Marks this reference as denoting a type variable, so hierarchy
     * resolution treats it as needing substitution.
     *
     * @return this fake, for chaining
     */
    public FakeSourceTypeRef asTypeVariable() {

        typeVariable = true;
        return this;
    }

    /**
     * Adds the type arguments written at this use site.
     *
     * @param  arguments the type arguments, in declaration order
     * @return           this fake, for chaining
     */
    public FakeSourceTypeRef withTypeArguments(final List<? extends SourceTypeRef> arguments) {

        declaredArguments.clear();
        declaredArguments.addAll(arguments);
        return this;
    }

    /**
     * Links this reference to the declaration it resolves to.
     *
     * @param  declaration the referenced declaration
     * @return             this fake, for chaining
     */
    public FakeSourceTypeRef resolvingTo(final SourceType declaration) {

        resolvedDeclaration = declaration;
        return this;
    }

    @Override
    public TypeName typeName() {

        if (typeVariable) {

            return TypeVariableName.get(declaredName);
        }

        if (VOID_NAME.equals(declaredName)) {

            return TypeName.VOID;
        }
        return classNameOf(declaredName);
    }

    private static ClassName classNameOf(final String qualifiedName) {

        final int lastDot = qualifiedName.lastIndexOf('.');

        if (lastDot < 0) {

            return ClassName.get("", qualifiedName);
        }
        return ClassName.get(qualifiedName.substring(0, lastDot), qualifiedName.substring(lastDot + 1));
    }

    @Override
    public String qualifiedName() {

        return declaredName;
    }

    @Override
    public List<SourceTypeRef> typeArguments() {

        return List.copyOf(declaredArguments);
    }

    @Override
    public Optional<SourceType> declaration() {

        return Optional.ofNullable(resolvedDeclaration);
    }
}
