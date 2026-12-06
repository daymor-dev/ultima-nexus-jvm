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
 * Annotation processor for {@code @GenerateOutputPort}.
 *
 * <p>
 * Generates a Spring {@code @Component} output port class for
 * each annotated type.
 * </p>
 *
 * {@snippet :
 * @GenerateEntity
 * @GenerateOutputPort
 * public record Company(@Nullable UUID id, @Nullable String name) {}
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public class OutputPortProcessor extends AbstractSpringLayerProcessor {

    @Override
    String annotationSimpleName() {

        return "GenerateOutputPort";
    }

    @Override
    String layerSuffix() {

        return "OutputPort";
    }

    @Override
    JavaFile generateFile(final EntityMetadata metadata) {

        // @GenerateOutputPort is only ever placed on a user-supplied custom base
        // type, so no composed port interface is generated (the base type is the
        // port) and the generator yields exactly the single adapter file.
        return new OutputPortClassGenerator(metadata, getClass().getCanonicalName()).generate().getFirst();
    }
}
