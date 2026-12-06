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

package dev.daymor.ultimanexus.jvm.processor.common.security;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import dev.daymor.ultimanexus.jvm.processor.common.security.OwnershipConfig.ReadGrantConfig;
import dev.daymor.ultimanexus.jvm.processor.source.SourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Reads {@code @OwnedBy} off a language-neutral type.
 *
 * <p>
 * Language-neutral so one reader serves both the Java and the Kotlin
 * processor: an owner predicate the two stacks disagreed about would be a
 * security hole on whichever side read it wrong.
 * </p>
 *
 * {@snippet :
 *
 * OwnershipConfig ownership = SourceOwnershipConfigReader.read(sourceType);
 * }
 *
 * @author Malcolm Rozé
 * @see    OwnershipConfig
 * @since  0.9.0
 */
public final class SourceOwnershipConfigReader {

    /** The {@code @OwnedBy} annotation FQN. */
    private static final String OWNED_BY_FQN = "dev.daymor.ultimanexus.jvm.annotation.OwnedBy";

    /** The {@code @OwnedThrough} annotation FQN. */
    private static final String OWNED_THROUGH_FQN = "dev.daymor.ultimanexus.jvm.annotation.OwnedThrough";

    /** The owner-path attribute name. */
    private static final String VALUE_ATTR = "value";

    /** The shared-roles attribute name. */
    private static final String SHARED_ROLES_ATTR = "sharedRoles";

    /** The shared-readable attribute name. */
    private static final String SHARED_READABLE_ATTR = "sharedReadable";

    /** The published-property attribute name. */
    private static final String PUBLISHED_PROPERTY_ATTR = "publishedProperty";

    /** The attribute naming the second subject. */
    private static final String ALSO_READABLE_BY_ATTR = "alsoReadableBy";

    /** The attribute holding the read grants. */
    private static final String READABLE_VIA_ATTR = "readableVia";

    private SourceOwnershipConfigReader() {

        // Not instantiable
    }

    /**
     * Reads the row-ownership configuration declared on the type.
     *
     * @param  type the annotated type.
     * @return      the resolved configuration, or
     *              {@link OwnershipConfig#none()} when the annotation is
     *              absent or names no property.
     */
    public static OwnershipConfig read(final SourceType type) {

        final Optional<SourceAnnotation> annotation = type.annotation(OWNED_BY_FQN);

        if (annotation.isEmpty()) {

            return readThrough(type);
        }
        final SourceAnnotation ownedBy = annotation.get();
        final String ownerPath = ownedBy.stringValue(VALUE_ATTR).orElse("").trim();

        if (ownerPath.isEmpty()) {

            return OwnershipConfig.none();
        }

        return new OwnershipConfig(true, ownerPath, ownedBy.stringArrayValue(SHARED_ROLES_ATTR),
            ownedBy.booleanValue(SHARED_READABLE_ATTR).orElse(Boolean.TRUE),
            ownedBy.stringValue(PUBLISHED_PROPERTY_ATTR).orElse("").trim(), "",
            ownedBy.stringValue(ALSO_READABLE_BY_ATTR).orElse("").trim(), readGrants(ownedBy));
    }

    private static List<ReadGrantConfig> readGrants(final SourceAnnotation ownedBy) {

        final List<ReadGrantConfig> grants = new ArrayList<>();

        for (final SourceAnnotation grant: ownedBy.annotationArrayValue(READABLE_VIA_ATTR)) {

            grants.add(new ReadGrantConfig(grant.classValue("entity").orElse(""),
                grant.stringValue("targetProperty").orElse("").trim(),
                grant.stringValue("subjectProperty").orElse("").trim(),
                grant.stringValue("whenProperty").orElse("").trim(), grant.stringArrayValue("whenValues"),
                grant.stringArrayValue("previewValues"), grant.stringArrayValue("previewFields")));
        }
        return grants;
    }

    private static OwnershipConfig readThrough(final SourceType type) {

        final String through = type.annotation(OWNED_THROUGH_FQN)
            .flatMap(annotation -> annotation.stringValue(VALUE_ATTR))
            .orElse("")
            .trim();

        if (through.isEmpty()) {

            return OwnershipConfig.none();
        }

        return OwnershipConfig.throughParent(through);
    }

    /**
     * Whether the type declares both {@code @OwnedBy} and {@code @OwnedThrough}.
     *
     * <p>
     * The two answer the same question from opposite ends — whose row this is —
     * so declaring both has no meaning and is refused by the processor.
     * </p>
     *
     * {@snippet :
     *
     * boolean contradictory = SourceOwnershipConfigReader.declaresBoth(sourceType);
     * }
     *
     * @param  type the source type.
     * @return      {@code true} when both annotations are present.
     */
    public static boolean declaresBoth(final SourceType type) {

        return type.annotation(OWNED_BY_FQN).isPresent() && type.annotation(OWNED_THROUGH_FQN).isPresent();
    }
}
