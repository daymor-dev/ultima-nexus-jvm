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
import java.util.UUID;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.DtoConfig;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests the {@code .proto} contract of an entity declaring a DTO topology:
 * its entity message publishes what the wire records carry, and nothing the
 * topology keeps off both.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class GrpcDtoContractTest {

    /** The read-only property the response alone carries. */
    private static final String STATUS = "status";

    /** The write-only property the request alone carries. */
    private static final String SECRET = "secret";

    /** A property the topology keeps off every record. */
    private static final String INTERNAL = "internalNote";

    private static PropertyDescriptor string(final String name) {

        return GrpcFixtures.propertyOf(name, ClassName.get(String.class));
    }

    private static PropertyDescriptor quantity() {

        return new PropertyDescriptor("quantity", TypeName.INT, List.of(), false, false, false, null);
    }

    private static String render() {

        final PropertyDescriptor customer
            = GrpcFixtures.relationshipProperty(RelationshipDescriptor.Type.MANY_TO_ONE, "");
        final EntityMetadata metadata = GrpcFixtures.topology(GrpcFixtures.fullPlan(), List
            .of(GrpcFixtures.scalarProperty(), quantity(), string(STATUS), string(SECRET), string(INTERNAL), customer),
            GrpcFixtures.splitTypology(), DtoConfig.DEFAULT);
        final GrpcWireShape wire = GrpcWireShape.of(
            new GrpcWireRecord(ClassName.get(GrpcFixtures.PACKAGE_NAME, "OrderRequest"),
                List.of(GrpcFixtures.scalarProperty(), quantity(), string(SECRET), customer)),
            new GrpcWireRecord(ClassName.get(GrpcFixtures.PACKAGE_NAME, "OrderResponse"),
                List.of(GrpcFixtures.propertyOf(GrpcWireShape.ID_COMPONENT, ClassName.get(UUID.class)),
                    GrpcFixtures.scalarProperty(), quantity(), string(STATUS), customer)));
        return new GrpcProtoRenderer(metadata, BulkConfig.disabled(), wire).render();
    }

    @Test
    void shouldPublishTheResponseFieldsThenTheWriteOnlyOnesInOrder() {

        final String proto = render();

        assertThat(proto).contains("""
                                   message Order {
                                     string id = 1;
                                     string reference = 2;
                                     int32 quantity = 3;
                                     string status = 4;
                                     string secret = 5;
                                   }
                                   """);
    }

    @Test
    void shouldPublishNeitherTheEntityOnlyFieldNorTheLinkIdentifier() {

        final String proto = render();

        // The response record carries the link as the related body, so a customer_id would always be empty.
        assertThat(proto).doesNotContain("internal_note").doesNotContain("customer_id");
    }
}
