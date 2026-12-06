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

import java.util.List;
import java.util.function.Predicate;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;

import dev.daymor.ultimanexus.jvm.processor.source.SourceAnnotation;

/**
 * Builds marker specs from the annotations declared on a fake element.
 *
 * <p>
 * Attributes are not reproduced: a fake declares annotations by name, so the
 * name and the package-exclusion behaviour are all a test can meaningfully
 * assert here. A test that needs attributes reproduced verbatim belongs against
 * a real compiler.
 * </p>
 *
 * {@snippet :
 *
 * List<AnnotationSpec> specs = FakeAnnotationSpecs.copy(annotations, name -> !name.startsWith("lombok"));
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class FakeAnnotationSpecs {

    private FakeAnnotationSpecs() {

        // Not instantiable
    }

    /**
     * Builds one marker spec per declared annotation the predicate accepts.
     *
     * @param  annotations the declared annotations
     * @param  propagated  decides whether an annotation is copied
     * @return             the marker specs
     */
    static List<AnnotationSpec> copy(final List<SourceAnnotation> annotations, final Predicate<String> propagated) {

        return annotations.stream()
            .map(SourceAnnotation::qualifiedName)
            .filter(propagated)
            .map(qualifiedName -> AnnotationSpec.builder(ClassName.bestGuess(qualifiedName)).build())
            .toList();
    }
}
