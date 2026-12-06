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

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeName;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipCodegen;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipKind;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipMapping;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipPersistence;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;

/**
 * Entities for the tests of the offline bundle: a versioned entity with a to-many relationship, and a plain one.
 */
final class OfflineBundleFixtures {

    /** The package of the ticket fixture. */
    static final String SUPPORT_PACKAGE = "com.example.support";

    /** The package of the play-event fixture. */
    static final String MUSIC_PACKAGE = "com.example.music";

    /** The linked, versioned entity. */
    static final String TICKET = "Ticket";

    /** The append-only entity. */
    static final String PLAY_EVENT = "PlayEvent";

    /** The id type of the fixtures. */
    private static final TypeName UUID_TYPE = ClassName.get("java.util", "UUID");

    private OfflineBundleFixtures() {

        // Not instantiable
    }

    /**
     * Builds the fixture entity.
     *
     * @param  entityName  the entity's simple name.
     * @param  packageName the entity's package.
     * @param  versioned   whether the entity carries a version.
     * @param  linkable    whether the entity has a to-many relationship the client links.
     * @return             the metadata.
     */
    static EntityMetadata metadata(
        final String entityName, final String packageName, final boolean versioned, final boolean linkable) {

        final List<PropertyDescriptor> properties = new ArrayList<>();
        properties
            .add(new PropertyDescriptor("name", ClassName.get(String.class), List.of(), false, false, false, null));

        if (versioned) {

            properties.add(
                new PropertyDescriptor("version", ClassName.get(Long.class), List.of(), false, false, false, null));
        }

        if (linkable) {

            properties.add(labels(packageName));
        }

        return EntityMetadata.builder()
            .naming(packageName, entityName, ClassName.get(packageName, entityName),
                ClassName.get(packageName, entityName + "Entity"))
            .idTypeInfo(UUID_TYPE, UUID_TYPE)
            .propertyCatalog(properties, List.of())
            .api(CrudOperationSet.all(), "things")
            .persistence("thing", SourceKind.RECORD, PersistenceFlags.of(versioned, false, false),
                new InheritanceInfo("NONE", "dtype", ""), PersistenceConfig.EMPTY)
            .build();
    }

    private static PropertyDescriptor labels(final String packageName) {

        final RelationshipDescriptor descriptor = new RelationshipDescriptor(
            new RelationshipKind(RelationshipDescriptor.Type.MANY_TO_MANY, ClassName.get(packageName, "LabelEntity"),
                ClassName.get(packageName, "Label")),
            new RelationshipMapping(false, "", "tickets", false),
            new RelationshipPersistence(false, List.of(), "", false),
            new RelationshipCodegen(true, false, false, true, false, false, true));

        return new PropertyDescriptor("labels", TypeName.OBJECT, List.of(), false, false, false, descriptor);
    }
}
