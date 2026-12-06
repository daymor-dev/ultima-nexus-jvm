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
import java.io.StringWriter;

import javax.annotation.processing.Filer;
import javax.annotation.processing.FilerException;
import javax.annotation.processing.Messager;
import javax.annotation.processing.ProcessingEnvironment;
import javax.tools.Diagnostic;
import javax.tools.FileObject;
import javax.tools.StandardLocation;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;

/**
 * Unit tests for {@link JavacSourceEnvironment} covering the aggregate-resource
 * write, whose contract is that it never fails the build.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
class JavacSourceEnvironmentTest {

    /** An arbitrary aggregate-resource path. */
    private static final String PATH = "META-INF/schema-docs/schema.mmd";

    /** The rendered content written through the environment. */
    private static final String CONTENT = "Table company {}";

    /** The wrapped processing environment. */
    @Mock
    private ProcessingEnvironment processingEnv;

    /** The filer the environment writes through. */
    @Mock
    private Filer filer;

    @Test
    void shouldWriteAggregateResourceThroughTheFiler() throws IOException {

        // Arrange
        final StringWriter buffer = new StringWriter();
        final FileObject resource = mock(FileObject.class);
        given(processingEnv.getFiler()).willReturn(filer);
        given(filer.createResource(StandardLocation.CLASS_OUTPUT, "", PATH)).willReturn(resource);
        given(resource.openWriter()).willReturn(buffer);

        // Act
        new JavacSourceEnvironment(processingEnv).output().writeAggregateResource(PATH, CONTENT);

        // Assert
        assertThat(buffer).hasToString(CONTENT);
    }

    @Test
    void shouldSwallowIoErrorWhenWritingAggregateResource() throws IOException {

        // Arrange
        final Messager messager = mock(Messager.class);
        given(processingEnv.getFiler()).willReturn(filer);
        willThrow(new IOException("disk full")).given(filer).createResource(any(), any(), any());

        // Act — must neither propagate nor report a diagnostic
        new JavacSourceEnvironment(processingEnv).output().writeAggregateResource(PATH, "content");

        // Assert
        then(messager).should(never()).printMessage(any(), any());
    }

    @Test
    void shouldReportErrorWhenRequiredAggregateResourceCannotBeWritten() throws IOException {

        // Arrange
        final Messager messager = mock(Messager.class);
        given(processingEnv.getFiler()).willReturn(filer);
        given(processingEnv.getMessager()).willReturn(messager);
        willThrow(new FilerException("Attempt to reopen a file for path " + PATH)).given(filer)
            .createResource(any(), any(), any());

        // Act
        new JavacSourceEnvironment(processingEnv).output().writeRequiredAggregateResource(PATH, CONTENT);

        // Assert
        then(messager).should().printMessage(eq(Diagnostic.Kind.ERROR), contains(PATH));
    }
}
