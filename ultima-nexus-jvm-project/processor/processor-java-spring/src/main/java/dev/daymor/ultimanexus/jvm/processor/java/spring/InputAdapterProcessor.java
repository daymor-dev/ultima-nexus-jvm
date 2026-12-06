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

package dev.daymor.ultimanexus.jvm.processor.java.spring;

import com.squareup.javapoet.JavaFile;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;

/**
 * Annotation processor for {@code @GenerateInputAdapter}.
 *
 * <p>
 * Generates a Spring {@code @Component} input adapter class for
 * each annotated type.
 * </p>
 *
 * {@snippet :
 * @GenerateEntity
 * @GenerateInputAdapter
 * public record Company(@Nullable UUID id, @Nullable String name) {}
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public class InputAdapterProcessor extends AbstractSpringLayerProcessor {

    @Override
    String annotationSimpleName() {

        return "GenerateInputAdapter";
    }

    @Override
    String layerSuffix() {

        return "InputAdapter";
    }

    @Override
    JavaFile generateFile(final EntityMetadata metadata) {

        return new InputAdapterClassGenerator(metadata, getClass().getCanonicalName()).generate();
    }
}
