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

import java.util.List;
import java.util.Optional;

import javax.lang.model.element.Name;
import javax.lang.model.element.TypeElement;
import javax.lang.model.type.DeclaredType;
import javax.lang.model.type.TypeMirror;

import com.squareup.javapoet.TypeName;

import dev.daymor.ultimanexus.jvm.processor.source.SourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceTypeRef;

/**
 * {@link SourceTypeRef} backed by a Java {@link TypeMirror}.
 *
 * {@snippet :
 *
 * SourceTypeRef ref = new JavacSourceTypeRef(mirror);
 *
 * TypeName emitted = ref.typeName();
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class JavacSourceTypeRef implements SourceTypeRef {

    /** The wrapped type mirror. */
    private final TypeMirror mirror;

    /**
     * Wraps a type mirror.
     *
     * @param mirror the mirror to wrap
     */
    public JavacSourceTypeRef(final TypeMirror mirror) {

        this.mirror = mirror;
    }

    @Override
    public TypeName typeName() {

        return TypeName.get(mirror);
    }

    @Override
    public String qualifiedName() {

        if (mirror instanceof final DeclaredType declared
            && declared.asElement() instanceof final TypeElement typeElement) {

            final Name qualified = typeElement.getQualifiedName();

            // javac leaves the name unset on a declaration it could not resolve — an
            // unresolved import, a type erased by an earlier error — and the mirror's own
            // rendering is the best remaining description of it.
            if (qualified != null) {

                return qualified.toString();
            }
        }
        return mirror.toString();
    }

    @Override
    public List<SourceTypeRef> typeArguments() {

        if (mirror instanceof final DeclaredType declared) {

            return declared.getTypeArguments().stream().<SourceTypeRef>map(JavacSourceTypeRef::new).toList();
        }
        return List.of();
    }

    @Override
    public Optional<SourceType> declaration() {

        if (mirror instanceof final DeclaredType declared
            && declared.asElement() instanceof final TypeElement typeElement) {

            return Optional.of(new JavacSourceType(typeElement));
        }
        return Optional.empty();
    }
}
