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

package dev.daymor.ultimanexus.jvm.processor.java.grpc;

import java.util.List;

import com.squareup.javapoet.ClassName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies how {@link GrpcProtoRenderer} maps one property onto a
 * protobuf field — its type, its name, and its number.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class GrpcProtoFieldRenderingTest {

    /** The rendered identifier field of the entity message. */
    private static final String ID_FIELD_LINE = "  string id = 1;";

    /** The prefix of a rendered string field. */
    private static final String STRING_FIELD = "  string ";

    @Test
    void shouldNumberEachFieldOnceInDeclarationOrderWhenRendered() {

        final String proto = renderWith(List.of(GrpcFixtures.scalarProperty()));

        // Stable, never-reused numbers are what keep an older client readable against a newer server.
        assertThat(proto).contains(ID_FIELD_LINE).contains(STRING_FIELD + GrpcFixtures.SCALAR_FIELD + " = 2;");
    }

    @Test
    void shouldCarryTextualTypeAsStringWhenItHasNoProtobufScalar() {

        final PropertyDescriptor issued = GrpcFixtures.propertyOf("issuedAt", ClassName.get("java.time", "Instant"));

        final String proto = renderWith(List.of(issued));

        // proto3 has no temporal scalar, so the value crosses as its canonical text.
        assertThat(proto).contains(STRING_FIELD + "issued_at = 2;");
    }

    @Test
    void shouldMapNumericTypeOntoItsSizedProtobufScalarWhenRendered() {

        final String proto = renderWith(List.of(GrpcFixtures.propertyOf("quantity", ClassName.get(Long.class))));

        assertThat(proto).contains("  int64 quantity = 2;");
    }

    @Test
    void shouldRenameFieldToSnakeCaseWhenRendered() {

        final String proto = renderWith(List.of(GrpcFixtures.propertyOf("customerName", ClassName.get(String.class))));

        assertThat(proto).contains(STRING_FIELD + "customer_name = 2;");
    }

    @Test
    void shouldPublishTheLinkAsAnIdentifierFieldWhenPropertyIsToOne() {

        final String proto
            = renderWith(List.of(GrpcFixtures.relationshipProperty(RelationshipDescriptor.Type.MANY_TO_ONE, "")));

        // protobuf has no lazy reference, so the association travels as the target's key.
        assertThat(proto).contains(STRING_FIELD + GrpcFixtures.RELATION_FIELD + "_id = 2;");
    }

    @Test
    void shouldOmitCollectionWhenItWouldEmbedTheWholeGraph() {

        final String proto
            = renderWith(List.of(GrpcFixtures.relationshipProperty(RelationshipDescriptor.Type.ONE_TO_MANY, "order")));

        assertThat(proto).doesNotContain(GrpcFixtures.RELATION_FIELD);
    }

    private static String renderWith(final List<PropertyDescriptor> properties) {

        return new GrpcProtoRenderer(GrpcFixtures.metadata(GrpcFixtures.fullPlan(), properties)).render();
    }
}
