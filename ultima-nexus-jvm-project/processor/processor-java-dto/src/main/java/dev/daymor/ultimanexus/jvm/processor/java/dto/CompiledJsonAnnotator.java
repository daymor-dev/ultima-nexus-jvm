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

package dev.daymor.ultimanexus.jvm.processor.java.dto;

import java.util.List;

import com.squareup.javapoet.AnnotationSpec;

import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;

/**
 * Decides whether generated DTO records carry DSL-JSON's
 * {@code @CompiledJson}, which makes DSL-JSON generate a reflection-free
 * converter for the record at compile time.
 *
 * <p>
 * The annotation is emitted only when DSL-JSON is on the compile classpath
 * of the application being built. An application serialising with Jackson
 * never sees the annotation and therefore never needs a DSL-JSON
 * dependency to compile the generated code; an application that adds
 * DSL-JSON gets compile-time converters for every generated DTO with no
 * further configuration.
 * </p>
 *
 * <p>
 * Without a generated converter DSL-JSON still serialises the record — it
 * silently falls back to reflective runtime analysis. The fallback is
 * correct but slow, and nothing about it fails, so a missing converter is
 * invisible at runtime. Emitting the annotation is what turns the
 * reflection-free path on.
 * </p>
 *
 * {@snippet :
 *
 * List<AnnotationSpec> annotations = CompiledJsonAnnotator.annotations(elementUtils);
 * // -> [@com.dslplatform.json.CompiledJson] when DSL-JSON is on the classpath, [] otherwise
 * }
 *
 * @author Malcolm Rozé
 * @see    DtoRecordGenerator
 * @since  0.9.0
 */
public final class CompiledJsonAnnotator {

    /** Fully qualified name of DSL-JSON's {@code @CompiledJson}. */
    private static final String COMPILED_JSON_FQN = "com.dslplatform.json.CompiledJson";

    private CompiledJsonAnnotator() {

        // Not instantiable
    }

    /**
     * Returns the {@code @CompiledJson} annotation to emit on generated
     * DTO records, or an empty list when DSL-JSON is absent from the
     * compile classpath.
     *
     * @param  environment the environment used to probe the compile
     *                     classpath
     * @return             the annotations to add to every generated DTO
     *                     record
     */
    public static List<AnnotationSpec> annotations(final SourceEnvironment environment) {

        if (environment.findType(COMPILED_JSON_FQN).isEmpty()) {

            return List.of();
        }
        return List.of(AnnotationSpec.builder(DtoClassNames.COMPILED_JSON).build());
    }
}
