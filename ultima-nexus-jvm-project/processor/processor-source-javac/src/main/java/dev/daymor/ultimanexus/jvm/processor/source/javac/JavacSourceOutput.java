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

import java.io.IOException;
import java.io.Writer;

import javax.annotation.processing.Filer;
import javax.tools.Diagnostic;
import javax.tools.FileObject;
import javax.tools.JavaFileObject;
import javax.tools.StandardLocation;

import com.squareup.javapoet.JavaFile;

import dev.daymor.ultimanexus.jvm.processor.source.SourceElement;
import dev.daymor.ultimanexus.jvm.processor.source.SourceOutput;

/**
 * {@link SourceOutput} backed by a Java annotation-processing {@link Filer}.
 *
 * {@snippet :
 *
 * SourceOutput output = new JavacSourceEnvironment(processingEnv).output();
 *
 * output.write(javaFile, type);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class JavacSourceOutput implements SourceOutput {

    /** Prefix for a failed-generation diagnostic. */
    private static final String GENERATE_FAILED = "Failed to generate: ";

    /** Where generated files are created. */
    private final Filer filer;

    /** Where a failed write is reported. */
    private final JavacDiagnostics diagnostics;

    /**
     * Writes through a filer, reporting failures through the given diagnostics.
     *
     * @param filer       where generated files are created
     * @param diagnostics where a failed write is reported
     */
    JavacSourceOutput(final Filer filer, final JavacDiagnostics diagnostics) {

        this.filer = filer;
        this.diagnostics = diagnostics;
    }

    @Override
    public void write(final JavaFile javaFile, final SourceElement origin) {

        try {

            javaFile.writeTo(filer);
        } catch (final IOException e) {

            failed(e, origin);
        }
    }

    @Override
    public void writeSource(final String qualifiedName, final String source, final SourceElement origin) {

        try {

            final JavaFileObject file = filer.createSourceFile(qualifiedName);

            try (Writer writer = file.openWriter()) {

                writer.write(source);
            }
        } catch (final IOException e) {

            failed(e, origin);
        }
    }

    @Override
    public void writeResource(final String path, final String content, final SourceElement origin) {

        try {

            writeClassOutputResource(path, content);
        } catch (final IOException e) {

            failed(e, origin);
        }
    }

    @Override
    public boolean writeResourceOnce(final String path, final String content, final SourceElement origin) {

        try {

            writeClassOutputResource(path, content);
            return true;
        } catch (final IOException alreadyWritten) {

            // The filer refuses a second write to the same path, which is exactly the signal that another
            // declaration already contributed this shared resource. The content is fixed, so nothing to reconcile.
            return false;
        }
    }

    @Override
    public void writeAggregateResource(final String path, final String content) {

        try {

            writeClassOutputResource(path, content);
        } catch (final IOException ignored) {

            // Best-effort by contract: advisory build output must never fail the build.
        }
    }

    @Override
    public void writeRequiredAggregateResource(final String path, final String content) {

        try {

            writeClassOutputResource(path, content);
        } catch (final IOException e) {

            diagnostics.print(Diagnostic.Kind.ERROR, GENERATE_FAILED + path + ": " + e.getMessage());
        }
    }

    private void writeClassOutputResource(final String path, final String content) throws IOException {

        final FileObject file = filer.createResource(StandardLocation.CLASS_OUTPUT, "", path);

        try (Writer writer = file.openWriter()) {

            writer.write(content);
        }
    }

    private void failed(final IOException failure, final SourceElement origin) {

        diagnostics.print(Diagnostic.Kind.ERROR, GENERATE_FAILED + failure.getMessage(), origin);
    }
}
