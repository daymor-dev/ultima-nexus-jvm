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

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link MapperRelationshipPolicy} on a many-to-many collection.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class MapperRelationshipPolicyTest {

    @Test
    void shouldLeaveManyToManyMembersToTheAdapterInBothDirectionsOnJdbc() {

        final EntityMetadata metadata = CollectionAdapterFixtures.playlist(OutputAdapterKind.JDBC,
            RelationshipDescriptor.Type.MANY_TO_MANY, false, false, true);
        final PropertyDescriptor tracks = metadata.properties().get(0);

        assertThat(MapperRelationshipPolicy.isIgnored(metadata, tracks, false)).as("writing").isTrue();
        assertThat(MapperRelationshipPolicy.isIgnored(metadata, tracks, true)).as("reading").isTrue();
    }

    @Test
    void shouldStillReadTheCollectionBackThroughTheMapperOnR2dbc() {

        final EntityMetadata metadata = CollectionAdapterFixtures.playlist(OutputAdapterKind.R2DBC,
            RelationshipDescriptor.Type.MANY_TO_MANY, false, false, true);
        final PropertyDescriptor tracks = metadata.properties().get(0);

        assertThat(MapperRelationshipPolicy.isIgnored(metadata, tracks, true)).isFalse();
    }
}
