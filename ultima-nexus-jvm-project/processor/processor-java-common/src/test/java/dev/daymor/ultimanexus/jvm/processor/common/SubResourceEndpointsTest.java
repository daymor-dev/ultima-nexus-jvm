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

package dev.daymor.ultimanexus.jvm.processor.common;

import java.util.List;

import com.squareup.javapoet.ClassName;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies which endpoints a relationship owes under another entity's path.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class SubResourceEndpointsTest {

    /** The package every fixture type lives in. */
    private static final String PACKAGE = "com.example";

    /** The collection the parent declares its inverse reads on. */
    private static final String TRACKS = "tracks";

    /** A stack generating both a filtered page and a count. */
    private static final QuerySurfaces BOTH = new QuerySurfaces(true, true);

    @Test
    @DisplayName("Should owe the parent's reads to a child that declared nothing itself")
    void shouldOweTheInverseSidesReadsToThePlainToOne() {

        final SubResourceEndpoints endpoints
            = SubResourceEndpoints.forToOne(toOne(false, new InverseReads(TRACKS, true, true)), BOTH, true);

        assertThat(endpoints).isEqualTo(new SubResourceEndpoints(true, true, false));
    }

    @Test
    @DisplayName("Should owe a create only to SUB_RESOURCE, never to a read")
    void shouldOweCreateOnlyToSubResource() {

        assertThat(SubResourceEndpoints.forToOne(toOne(true, InverseReads.NONE), BOTH, true).create()).isTrue();
        assertThat(
            SubResourceEndpoints.forToOne(toOne(false, new InverseReads(TRACKS, true, false)), BOTH, true).create())
            .isFalse();
    }

    @Test
    @DisplayName("Should owe nothing the child cannot serve")
    void shouldOweNothingTheSurfacesCannotServe() {

        final SubResourceEndpoints endpoints = SubResourceEndpoints
            .forToOne(toOne(false, new InverseReads(TRACKS, true, true)), new QuerySurfaces(false, false), true);

        assertThat(endpoints.any()).isFalse();
    }

    private static RelationshipDescriptor toOne(final boolean subResource, final InverseReads inverse) {

        return new RelationshipDescriptor(
            new RelationshipKind(RelationshipDescriptor.Type.MANY_TO_ONE, ClassName.get(PACKAGE, "AlbumEntity"),
                ClassName.get(PACKAGE, "Album")).withInverseReads(inverse),
            new RelationshipMapping(false, "", "album", false),
            new RelationshipPersistence(false, List.of(), "", false),
            new RelationshipCodegen(true, false, false, false, subResource, false, true));
    }
}
