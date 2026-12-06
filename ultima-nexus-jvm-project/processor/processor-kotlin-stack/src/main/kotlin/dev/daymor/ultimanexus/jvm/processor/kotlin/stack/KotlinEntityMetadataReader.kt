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

package dev.daymor.ultimanexus.jvm.processor.kotlin.stack

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor
import dev.daymor.ultimanexus.jvm.processor.common.spi.EntityGenerationExtensions
import dev.daymor.ultimanexus.jvm.processor.java.jpa.EntityJpaDetections
import dev.daymor.ultimanexus.jvm.processor.java.spring.EntityMetadataReader
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment
import dev.daymor.ultimanexus.jvm.processor.source.SourceType

/**
 * Reads [EntityMetadata] from a Kotlin declaration.
 *
 * The metadata is the language-neutral intermediate representation every generator consumes, and the one
 * [EntityMetadataReader] every front end reads it through, so a Kotlin declaration that produces the same metadata as an
 * equivalent Java record produces the same generated stack by construction: identifier shapes, value objects,
 * embeddables, inheritance and every annotation the declaration carries are read in one place, not once per language.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
object KotlinEntityMetadataReader {

    /** The annotation the generated stack is configured through. */
    const val STACK_ANNOTATION: String = EntityMetadataReader.STACK_ANNOTATION

    /**
     * Reads the metadata for one annotated declaration, or returns `null` when it carries no resolvable identifier —
     * reporting why through [environment] so the failure surfaces at the declaration.
     *
     * @param  type        the annotated declaration.
     * @param  environment the diagnostic sink.
     * @param  extensions  the registered persistence extensions.
     * @param  detections  the backend detections resolved for the declaration.
     * @return             the metadata and the properties as declared, or `null` when it cannot be resolved.
     */
    fun read(
        type: SourceType,
        environment: SourceEnvironment,
        extensions: EntityGenerationExtensions = EntityGenerationExtensions.empty(),
        detections: EntityJpaDetections = EntityJpaDetections.empty(),
    ): KotlinEntity? {
        val entity =
            EntityMetadataReader(environment, extensions)
                .read(type, detections, EntityMetadataReader.stackDeclaration(type, environment))
                ?: return null
        return KotlinEntity(entity.metadata(), entity.declaredProperties())
    }
}

/**
 * One Kotlin declaration read for generation: its metadata, and its properties as declared, which the metadata keeps
 * only in the form the stack serves.
 *
 * @property metadata           the resolved metadata.
 * @property declaredProperties the properties as declared, for the checks that describe the declaration.
 */
data class KotlinEntity(val metadata: EntityMetadata, val declaredProperties: List<PropertyDescriptor>)
