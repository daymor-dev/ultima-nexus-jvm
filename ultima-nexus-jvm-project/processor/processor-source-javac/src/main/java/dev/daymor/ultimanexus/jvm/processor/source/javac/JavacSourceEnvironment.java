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
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import javax.annotation.processing.ProcessingEnvironment;
import javax.lang.model.element.Element;
import javax.lang.model.element.PackageElement;
import javax.lang.model.element.TypeElement;
import javax.tools.Diagnostic;

import dev.daymor.ultimanexus.jvm.processor.source.SourceElement;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.SourceOutput;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * {@link SourceEnvironment} backed by a Java {@link ProcessingEnvironment}.
 *
 * <p>
 * Diagnostics are attached to the originating element when the caller passes
 * one this backend can unwrap, so an error still points at the user's
 * declaration in their IDE rather than at the build as a whole.
 * </p>
 *
 * {@snippet :
 *
 * SourceEnvironment environment = new JavacSourceEnvironment(processingEnv);
 *
 * environment.output().write(javaFile, type);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class JavacSourceEnvironment implements SourceEnvironment {

    /** The wrapped processing environment. */
    private final ProcessingEnvironment processingEnv;

    /** Where diagnostics are reported. */
    private final JavacDiagnostics diagnostics;

    /** The reads about one source element. */
    private final JavacElementQueries queries;

    /**
     * Wraps a processing environment.
     *
     * @param processingEnv the environment to wrap
     */
    public JavacSourceEnvironment(final ProcessingEnvironment processingEnv) {

        this.processingEnv = processingEnv;
        this.diagnostics = new JavacDiagnostics(processingEnv);
        this.queries = new JavacElementQueries(processingEnv.getElementUtils());
    }

    @Override
    public void error(final String message, final SourceElement element) {

        diagnostics.print(Diagnostic.Kind.ERROR, message, element);
    }

    @Override
    public void note(final String message, final SourceElement element) {

        diagnostics.print(Diagnostic.Kind.NOTE, message, element);
    }

    /**
     * Returns a writer over the compiler's filer.
     *
     * <p>
     * The writer holds no state of its own — the filer does — so each call
     * builds one rather than sharing an instance a caller could hold on to.
     * </p>
     *
     * @return the output of this compilation
     */
    @Override
    public SourceOutput output() {

        return new JavacSourceOutput(processingEnv.getFiler(), diagnostics);
    }

    @Override
    public Optional<String> docComment(final SourceElement element) {

        return queries.docComment(element);
    }

    @Override
    public boolean declaresConstructor(final SourceType type) {

        return queries.declaresConstructor(type);
    }

    @Override
    public Optional<SourceType> findType(final String qualifiedName) {

        return Optional.ofNullable(processingEnv.getElementUtils().getTypeElement(qualifiedName))
            .map(JavacSourceType::new);
    }

    @Override
    public List<SourceType> typesInPackage(final String packageName) {

        final PackageElement packageElement = processingEnv.getElementUtils().getPackageElement(packageName);

        if (packageElement == null) {

            return List.of();
        }

        final List<SourceType> types = new ArrayList<>();

        for (final Element enclosed: packageElement.getEnclosedElements()) {

            if (enclosed instanceof final TypeElement type) {

                types.add(new JavacSourceType(type));
            }
        }
        return Collections.unmodifiableList(types);
    }

    @Override
    public Map<String, String> options() {

        return processingEnv.getOptions();
    }
}
