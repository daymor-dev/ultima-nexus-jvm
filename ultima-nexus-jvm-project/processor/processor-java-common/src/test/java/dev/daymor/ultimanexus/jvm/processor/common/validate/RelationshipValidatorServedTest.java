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

package dev.daymor.ultimanexus.jvm.processor.common.validate;

import java.util.List;

import com.squareup.javapoet.ClassName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipCodegen;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipKind;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipMapping;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipPersistence;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link RelationshipValidator#served}: the collection reads no
 * owning side serves leave the metadata, so nothing built from it offers an
 * endpoint that answers {@code 404}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class RelationshipValidatorServedTest {

    /** Test package name. */
    private static final String PACKAGE_NAME = "com.example";

    /** The related entity. */
    private static final ClassName TARGET = ClassName.get(PACKAGE_NAME, "TrackEntity");

    /** The related source type. */
    private static final ClassName TARGET_SOURCE = ClassName.get(PACKAGE_NAME, "Track");

    /** The collection field under test. */
    private static final String TRACKS = "tracks";

    /** The owning field the collection names in mappedBy. */
    private static final String ALBUM_FIELD = "album";

    /** The declaring type, whose collection no owning field points back to. */
    private static final FakeSourceType ALBUM
        = FakeSourceType.of(PACKAGE_NAME + ".Album", SourceShape.RECORD, List.of(), List.of());

    @Test
    void shouldTakeOffReadsNoOwningSideServes() {

        final PropertyDescriptor tracks = property(RelationshipDescriptor.Type.ONE_TO_MANY, ALBUM_FIELD, true);

        final PropertyDescriptor served = RelationshipValidator.served(List.of(tracks), ALBUM).getFirst();

        assertThat(served.relationship().find()).isFalse();
        assertThat(served.relationship().count()).isFalse();
        assertThat(served.fieldName()).isEqualTo(TRACKS);
    }

    @Test
    void shouldKeepTheOwningManyToManySidesReads() {

        final PropertyDescriptor tags = property(RelationshipDescriptor.Type.MANY_TO_MANY, "", true);

        final PropertyDescriptor served = RelationshipValidator.served(List.of(tags), ALBUM).getFirst();

        assertThat(served).as("the owning side holds the join table and serves the read itself").isSameAs(tags);
    }

    @Test
    void shouldKeepPropertiesDeclaringNoRead() {

        final PropertyDescriptor tracks = property(RelationshipDescriptor.Type.ONE_TO_MANY, ALBUM_FIELD, false);

        assertThat(RelationshipValidator.served(List.of(tracks), ALBUM)).containsExactly(tracks);
    }

    private static PropertyDescriptor property(
        final RelationshipDescriptor.Type type, final String mappedBy, final boolean reads) {

        final RelationshipDescriptor relationship
            = new RelationshipDescriptor(new RelationshipKind(type, TARGET, TARGET_SOURCE),
                new RelationshipMapping(!mappedBy.isEmpty(), mappedBy, ALBUM_FIELD, false),
                new RelationshipPersistence(false, List.of(), "", false),
                new RelationshipCodegen(reads, reads, false, false, false, false, true));
        return new PropertyDescriptor(TRACKS, TARGET_SOURCE, List.of(), false, false, false, relationship);
    }
}
