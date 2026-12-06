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
import java.util.function.Predicate;

import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.Modifier;
import javax.lang.model.element.VariableElement;

import com.squareup.javapoet.AnnotationSpec;

import dev.daymor.ultimanexus.jvm.processor.source.SourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.source.SourceMethod;
import dev.daymor.ultimanexus.jvm.processor.source.SourceProperty;
import dev.daymor.ultimanexus.jvm.processor.source.SourceTypeRef;

/**
 * {@link SourceMethod} backed by a Java {@link ExecutableElement}.
 *
 * {@snippet :
 *
 * SourceMethod method = new JavacSourceMethod(executableElement);
 *
 * boolean action = method.hasAnnotation("dev.daymor.ultimanexus.jvm.annotation.Action");
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class JavacSourceMethod implements SourceMethod {

    /** The wrapped executable element. */
    private final ExecutableElement method;

    /**
     * Wraps an executable element.
     *
     * @param method the method to wrap
     */
    public JavacSourceMethod(final ExecutableElement method) {

        this.method = method;
    }

    /**
     * Returns the wrapped element, so a diagnostic can be attached to the
     * method the user actually wrote.
     *
     * @return the wrapped executable element
     */
    public ExecutableElement executableElement() {

        return method;
    }

    @Override
    public String simpleName() {

        return method.getSimpleName().toString();
    }

    @Override
    public List<SourceAnnotation> annotations() {

        return JavacAnnotationLookup.declared(method);
    }

    @Override
    public Optional<SourceAnnotation> annotation(final String qualifiedName) {

        return JavacAnnotationLookup.find(method, qualifiedName);
    }

    @Override
    public SourceTypeRef returnType() {

        return new JavacSourceTypeRef(method.getReturnType());
    }

    @Override
    public List<SourceProperty> parameters() {

        return method.getParameters()
            .stream()
            .map(VariableElement.class::cast)
            .<SourceProperty>map(parameter -> new JavacSourceProperty(parameter, parameter.asType(),
                parameter.getSimpleName().toString()))
            .toList();
    }

    @Override
    public boolean isAbstract() {

        return method.getModifiers().contains(Modifier.ABSTRACT);
    }

    @Override
    public boolean isStatic() {

        return method.getModifiers().contains(Modifier.STATIC);
    }

    @Override
    public boolean isPublic() {

        return method.getModifiers().contains(Modifier.PUBLIC);
    }

    @Override
    public List<AnnotationSpec> annotationSpecs(final Predicate<String> propagated) {

        return JavacAnnotationSpecs.copy(method, propagated);
    }
}
