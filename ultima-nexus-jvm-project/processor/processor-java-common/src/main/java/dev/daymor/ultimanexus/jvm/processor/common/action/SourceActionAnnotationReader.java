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

package dev.daymor.ultimanexus.jvm.processor.common.action;

import java.util.List;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.source.SourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.source.SourceMethod;

/**
 * Reads the action annotation from a language-neutral method declaration.
 *
 * <p>
 * The neutral peer of the element-based reader alongside it: the same
 * attributes, read through the source model, so action discovery works the same
 * for every input language.
 * </p>
 *
 * {@snippet :
 *
 * SourceActionAnnotationReader reader = SourceActionAnnotationReader.of(method);
 *
 * boolean bulk = reader.bool("bulk");
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class SourceActionAnnotationReader implements ActionAttributes {

    /** The action annotation's fully qualified name. */
    private static final String ACTION_FQN = "dev.daymor.ultimanexus.jvm.annotation.Action";

    /** The resolved annotation, or {@code null} when the method carries none. */
    @Nullable
    private final SourceAnnotation annotation;

    private SourceActionAnnotationReader(@Nullable final SourceAnnotation annotation) {

        this.annotation = annotation;
    }

    /**
     * Reads the action annotation from a method.
     *
     * @param  method the declaration to read
     * @return        a reader over the method's action annotation
     */
    static SourceActionAnnotationReader of(final SourceMethod method) {

        return new SourceActionAnnotationReader(method.annotation(ACTION_FQN).orElse(null));
    }

    /**
     * Indicates whether the method carries the action annotation.
     *
     * @param  method the declaration to test
     * @return        {@code true} when the annotation is present
     */
    static boolean isPresent(final SourceMethod method) {

        return method.hasAnnotation(ACTION_FQN);
    }

    /**
     * Reads a {@code String} attribute.
     *
     * @param  name the attribute name
     * @return      the value, or the empty string when absent
     */
    @Override
    public String string(final String name) {

        if (annotation == null) {

            return "";
        }
        return annotation.stringValue(name).orElse("");
    }

    /**
     * Reads a {@code boolean} attribute.
     *
     * @param  name the attribute name
     * @return      the value, or {@code false} when absent
     */
    @Override
    public boolean bool(final String name) {

        return annotation != null && annotation.booleanValue(name).orElse(Boolean.FALSE);
    }

    /**
     * Reads a {@code String[]} attribute.
     *
     * @param  name the attribute name
     * @return      the values, empty when absent
     */
    @Override
    public List<String> stringArray(final String name) {

        if (annotation == null) {

            return List.of();
        }
        return annotation.stringArrayValue(name);
    }
}
