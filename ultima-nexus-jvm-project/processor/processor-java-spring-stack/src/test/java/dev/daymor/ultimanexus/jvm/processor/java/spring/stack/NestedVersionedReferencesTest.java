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

import java.util.List;

import com.squareup.javapoet.ClassName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.DtoTypology;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.InverseReads;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipCodegen;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipKind;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipMapping;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipPersistence;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.VersionedTarget;
import dev.daymor.ultimanexus.jvm.processor.java.dto.NestedVersionedReference;
import dev.daymor.ultimanexus.jvm.processor.java.dto.NestedVersionedReference.Handling;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link NestedVersionedReferences}: an entity mapper converts every versioned entity reachable from the
 * entity, not only the ones it relates to directly.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class NestedVersionedReferencesTest {

    /** Source package of the entities. */
    private static final String PACKAGE_NAME = "com.example";

    /** The owning entity's simple name. */
    private static final String OWNER_NAME = "Note";

    /** The suffix of a generated entity. */
    private static final String ENTITY_SUFFIX = "Entity";

    /** The suffix of a generated model. */
    private static final String MODEL_SUFFIX = "Model";

    /** The simple name of the id type. */
    private static final String UUID_NAME = "UUID";

    /** The package of the id type. */
    private static final String UTIL_PACKAGE = "java.util";

    /** The versioned entity reached two relationships away. */
    private static final VersionedTarget TAG = target("Tag");

    /** The versioned entity reached directly. */
    private static final VersionedTarget TRACK = target("Track");

    @Test
    void shouldRecordEveryVersionedEntityReachableFromRelationshipWhenOwnerIsRead() {

        final List<NestedVersionedReference> references
            = NestedVersionedReferences.inEntity(owner(List.of(TRACK, TAG)));

        assertThat(references).extracting(NestedVersionedReference::targetType)
            .containsExactly(TRACK.modelType(), TAG.modelType());
        assertThat(references).extracting(NestedVersionedReference::handling).containsOnly(Handling.RECORD);
    }

    @Test
    void shouldLeaveOutTheOwnersOwnTypeWhenAnotherEntityLeadsBackToIt() {

        final VersionedTarget self = target(OWNER_NAME);

        final List<NestedVersionedReference> references = NestedVersionedReferences.inEntity(owner(List.of(self, TAG)));

        assertThat(references).extracting(NestedVersionedReference::targetType).containsExactly(TAG.modelType());
    }

    @Test
    void shouldRecordNothingWhenTheRelationshipReachesNoVersionedEntity() {

        assertThat(NestedVersionedReferences.inEntity(owner(List.of()))).isEmpty();
    }

    private static VersionedTarget target(final String name) {

        return new VersionedTarget(ClassName.get(PACKAGE_NAME, name), ClassName.get(PACKAGE_NAME, name + ENTITY_SUFFIX),
            ClassName.get(PACKAGE_NAME, name + MODEL_SUFFIX));
    }

    private static EntityMetadata owner(final List<VersionedTarget> reach) {

        final ClassName type = ClassName.get(PACKAGE_NAME, OWNER_NAME + ENTITY_SUFFIX);
        final ClassName model = ClassName.get(PACKAGE_NAME, OWNER_NAME + MODEL_SUFFIX);
        final DtoTypology typology = DtoTypology.split(ClassName.get(PACKAGE_NAME, "NoteRequest"),
            ClassName.get(PACKAGE_NAME, "NoteResponse"), null, model, ClassName.get(PACKAGE_NAME, "NoteDtoMapper"),
            ClassName.get(PACKAGE_NAME, "NoteEntityMapper"));
        final RelationshipDescriptor relationship = new RelationshipDescriptor(
            new RelationshipKind(RelationshipDescriptor.Type.MANY_TO_ONE, TRACK.entityType(), TRACK.sourceType(),
                ClassName.get(PACKAGE_NAME, "TrackEntityMapper"), TRACK.modelType(), InverseReads.NONE),
            new RelationshipMapping(false, "", "notes", false, true, reach),
            new RelationshipPersistence(false, List.of(), "", false), RelationshipCodegen.NONE);
        final PropertyDescriptor track
            = new PropertyDescriptor("track", TRACK.modelType(), List.of(), false, false, false, relationship);
        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, OWNER_NAME, type, type, typology)
            .idTypeInfo(ClassName.get(UTIL_PACKAGE, UUID_NAME), ClassName.get(UTIL_PACKAGE, UUID_NAME))
            .propertyCatalog(List.of(track), List.of())
            .api(CrudOperationSet.all(), "/notes")
            .persistence("note", SourceKind.CONCRETE_CLASS, PersistenceFlags.NONE,
                new InheritanceInfo("NONE", "dtype", ""), PersistenceConfig.EMPTY)
            .build();
    }
}
