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

package dev.daymor.ultimanexus.jvm.processor.java.spring.stack;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.kmp.KotlinTypeNames;

/**
 * Generates the Kotlin model of an entity's preview: the multiplatform peer of the {@code {Entity}Preview} record.
 *
 * <p>
 * The model holds the identifier and the preview fields and nothing else, each nullable with a default so a body
 * missing a field still decodes.
 * </p>
 *
 * {@snippet :
 *
 * KmpPreviewGenerator preview = new KmpPreviewGenerator(metadata);
 *
 * String source = preview.generate();
 * }
 *
 * @author Malcolm Rozé
 * @see    OwnershipPreviewGenerator
 * @since  0.9.0
 */
public final class KmpPreviewGenerator {

    /** The generated file's name suffix. */
    private static final String FILE_SUFFIX = "Preview.kt";

    /** Ends a property with its default. */
    private static final String NULL_DEFAULT = " = null,";

    /** The entity metadata driving the generation. */
    private final EntityMetadata metadata;

    /**
     * Creates the generator of one entity's preview model.
     *
     * @param entityMetadata the owned entity.
     */
    public KmpPreviewGenerator(final EntityMetadata entityMetadata) {

        this.metadata = Objects.requireNonNull(entityMetadata, "entityMetadata");
    }

    /**
     * The package of the model, next to the entity's response model.
     *
     * @return the package.
     */
    public String packageName() {

        return OwnershipPreviewGenerator.previewType(metadata).packageName();
    }

    /**
     * The file the model is written to.
     *
     * @return the file name.
     */
    public String fileName() {

        return metadata.entitySimpleName() + FILE_SUFFIX;
    }

    /**
     * Renders the Kotlin source.
     *
     * @return the source.
     */
    public String generate() {

        final List<String> properties = new ArrayList<>();
        properties.add("    val id: " + KotlinTypeNames.renderNullable(metadata.idType()) + NULL_DEFAULT);

        for (final PropertyDescriptor property: OwnershipPreviewGenerator.previewedProperties(metadata,
            metadata.ownership().previewFields())) {

            properties.add("    val "
                + property.fieldName()
                + ": "
                + KotlinTypeNames.renderNullable(property.type())
                + NULL_DEFAULT);
        }
        return "package "
            + packageName()
            + "\n\nimport kotlinx.serialization.Serializable\n\n"
            + "/** What the server returns for a `"
            + metadata.entitySimpleName()
            + "` the caller may only preview. */\n"
            + "@Serializable\npublic data class "
            + OwnershipPreviewGenerator.previewType(metadata).simpleName()
            + "(\n"
            + String.join("\n", properties)
            + "\n)\n";
    }
}
