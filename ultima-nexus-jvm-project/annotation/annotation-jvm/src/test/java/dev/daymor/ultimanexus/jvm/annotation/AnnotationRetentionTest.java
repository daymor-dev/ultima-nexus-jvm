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

package dev.daymor.ultimanexus.jvm.annotation;

import java.io.IOException;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.net.URISyntaxException;
import java.nio.file.FileSystem;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies that no framework annotation is erased from the class file it is
 * written in.
 *
 * <p>
 * An application declares its own bundle by writing framework annotations on
 * an annotation of its own, and that bundle is often declared in a shared
 * module and used from another one. The consuming module reads the bundle's
 * composition from its class file, so a framework annotation retained in
 * source only would vanish from every bundle compiled in another module. The
 * whole package is scanned, so an annotation added later is held to the same
 * rule without being listed anywhere.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class AnnotationRetentionTest {

    /** The suffix of a compiled class entry. */
    private static final String CLASS_SUFFIX = ".class";

    /** The package every framework annotation is declared in. */
    private static final String ANNOTATION_PACKAGE = GenerateStack.class.getPackageName();

    @Test
    @DisplayName("Should find the framework annotations when scanning their package")
    void shouldFindAnnotationTypesWhenScanningPackage() throws IOException, URISyntaxException {

        // Arrange / Act
        final List<Class<?>> annotationTypes = annotationTypes();

        // Assert
        assertThat(annotationTypes).contains(GenerateStack.class, ExposeRest.class);
    }

    @Test
    @DisplayName("Should retain every framework annotation in the class file")
    void shouldRetainEveryAnnotationWhenCompiledIntoAnotherModule() throws IOException, URISyntaxException {

        // Arrange
        final List<Class<?>> annotationTypes = annotationTypes();

        // Act
        final List<String> sourceRetained
            = annotationTypes.stream().filter(AnnotationRetentionTest::isSourceRetained).map(Class::getName).toList();

        // Assert
        assertThat(sourceRetained).isEmpty();
    }

    private static boolean isSourceRetained(final Class<?> annotationType) {

        final Retention retention = annotationType.getAnnotation(Retention.class);
        return retention != null && retention.value() == RetentionPolicy.SOURCE;
    }

    private static List<Class<?>> annotationTypes() throws IOException, URISyntaxException {

        final Path location = Path.of(GenerateStack.class.getProtectionDomain().getCodeSource().getLocation().toURI());

        if (Files.isDirectory(location)) {

            return annotationTypesUnder(location);
        }

        try (FileSystem jar = FileSystems.newFileSystem(location)) {

            return annotationTypesUnder(jar.getPath("/"));
        }
    }

    private static List<Class<?>> annotationTypesUnder(final Path root) throws IOException {

        final Path packageDir = root.resolve(ANNOTATION_PACKAGE.replace('.', '/'));

        try (Stream<Path> entries = Files.list(packageDir)) {

            return entries.map(entry -> packageDir.relativize(entry).toString())
                .filter(fileName -> fileName.endsWith(CLASS_SUFFIX))
                .map(fileName -> ANNOTATION_PACKAGE
                    + '.'
                    + fileName.substring(0, fileName.length() - CLASS_SUFFIX.length()))
                .map(AnnotationRetentionTest::load)
                .filter(Class::isAnnotation)
                .toList();
        }
    }

    private static Class<?> load(final String className) {

        try {

            return Class.forName(className);
        } catch (final ClassNotFoundException exception) {

            throw new IllegalStateException("Listed but not loadable: " + className, exception);
        }
    }
}
