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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test.builder;

import java.util.List;

import dev.daymor.ultimanexus.jvm.processor.common.EmbeddableTypeInfo;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.resolve.EmbeddableTypeResolver;
import dev.daymor.ultimanexus.jvm.processor.common.resolve.SourceValueObjectResolver;
import dev.daymor.ultimanexus.jvm.processor.common.resolve.ValueObjectResult;
import dev.daymor.ultimanexus.jvm.processor.common.spi.EntityGenerationExtensions;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.TestEntityMetadataResolver;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Resolves the embedded values a generated entity holds, exactly as the
 * stack processor resolves them for the entity itself.
 *
 * <p>
 * A {@code @ValueObject} group, an auto-embedded record, and a type embedded
 * directly each become one {@code @Embedded} field whose columns belong to the
 * entity's table. A test fixture that leaves such a field unset writes a
 * {@code NULL} into every one of those columns — which a required member
 * refuses — so the data builder needs the same list the entity was generated
 * from, not a second guess at it.
 * </p>
 *
 * {@snippet :
 *
 * List<EmbeddableTypeInfo> embeddables = EntityEmbeddables.of(source, metadata, environment, extensions);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class EntityEmbeddables {

    private EntityEmbeddables() {

        // Not instantiable
    }

    /**
     * Returns every embedded value the entity's generated class holds.
     *
     * @param  source      the annotated entity declaration.
     * @param  metadata    the entity metadata the suites are generated from.
     * @param  environment the host compiler services.
     * @param  extensions  the vendor extensions the entity generator
     *                     applies, which recognise a user-declared
     *                     embeddable.
     * @return             the embeddables, in the order the entity declares
     *                     them.
     */
    public static List<EmbeddableTypeInfo> of(
        final SourceType source, final EntityMetadata metadata, final SourceEnvironment environment,
        final EntityGenerationExtensions extensions) {

        final String entityPackage = metadata.entityTypeName().packageName();
        final ValueObjectResult valueObjects
            = SourceValueObjectResolver.resolve(source, metadata.properties(), entityPackage);

        if (valueObjects == null) {

            return EmbeddableTypeResolver.resolveAll(metadata.properties(), entityPackage, List.of(),
                TestEntityMetadataResolver.EXCLUDED_PACKAGES, environment, extensions);
        }
        return EmbeddableTypeResolver.resolveAll(valueObjects.rewrittenProperties(), entityPackage,
            valueObjects.embeddableTypes(), TestEntityMetadataResolver.EXCLUDED_PACKAGES, environment, extensions);
    }
}
