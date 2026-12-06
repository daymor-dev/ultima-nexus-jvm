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

import javax.annotation.processing.ProcessingEnvironment;
import javax.lang.model.element.Element;
import javax.tools.Diagnostic;

import dev.daymor.ultimanexus.jvm.processor.source.SourceElement;

/**
 * Reports compiler diagnostics against the declaration they concern.
 *
 * <p>
 * A diagnostic is attached to the originating element when this backend can
 * unwrap it, so the message points at the user's declaration in their IDE
 * rather than at the build as a whole. The environment and its output share
 * one instance, so a failed write is reported exactly like any other error.
 * </p>
 *
 * {@snippet :
 *
 * new JavacDiagnostics(processingEnv).print(Diagnostic.Kind.ERROR, "No id property", type);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class JavacDiagnostics {

    /** The processing environment whose messager receives the diagnostics. */
    private final ProcessingEnvironment processingEnv;

    /**
     * Reports through a processing environment's messager, looked up when a
     * diagnostic is reported rather than when this is created.
     *
     * @param processingEnv the environment to report through
     */
    JavacDiagnostics(final ProcessingEnvironment processingEnv) {

        this.processingEnv = processingEnv;
    }

    /**
     * Reports a diagnostic against a declaration.
     *
     * @param kind    the diagnostic's severity
     * @param message the diagnostic text
     * @param element the declaration it concerns
     */
    void print(final Diagnostic.Kind kind, final String message, final SourceElement element) {

        final Element target = JavacElementQueries.unwrap(element);

        if (target == null) {

            processingEnv.getMessager().printMessage(kind, message);
        } else {

            processingEnv.getMessager().printMessage(kind, message, target);
        }
    }

    /**
     * Reports a diagnostic that concerns no single declaration.
     *
     * @param kind    the diagnostic's severity
     * @param message the diagnostic text
     */
    void print(final Diagnostic.Kind kind, final String message) {

        processingEnv.getMessager().printMessage(kind, message);
    }
}
