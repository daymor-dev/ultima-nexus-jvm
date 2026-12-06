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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test.functional;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyCatalog;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.statemachine.StateMachineDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.statemachine.TransitionDescriptor;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies that generated request bodies respect what a create may and must
 * carry.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FtRequestBodyEmitterWriteContractTest {

    /** The probe's package. */
    private static final String PACKAGE = "com.example";

    /** The probe's simple name. */
    private static final String SIMPLE_NAME = "Order";

    /** The state field of the probe's state machine. */
    private static final String STATUS = "status";

    /** The state a new order starts in. */
    private static final String DRAFT = "DRAFT";

    /** The state a submitted order is in. */
    private static final String SUBMITTED = "SUBMITTED";

    /** A required string field. */
    private static final String REFERENCE = "reference";

    /** A required non-key UUID field. */
    private static final String CUSTOMER = "customerId";

    @Test
    void shouldNeverSendTheStateWhenBuildingCreateBody() {

        final String body = FtRequestBodyEmitter.bodyObject(metadata(), false);

        assertThat(body).contains("\"reference\":\"Sample Reference\"").doesNotContain(STATUS);
    }

    @Test
    void shouldSampleNonKeyUuidWhenBuildingCreateBody() {

        final String body = FtRequestBodyEmitter.bodyObject(metadata(), false);

        assertThat(body).contains("\"customerId\":\"00000000-0000-4000-8000-000000000001\"");
    }

    @Test
    void shouldLeaveOnlyTheOmittedFieldOutWhenBuildingBodyWithoutIt() {

        final String body = FtRequestBodyEmitter.bodyObjectWithout(metadata(), REFERENCE);

        assertThat(body).doesNotContain(REFERENCE).contains(CUSTOMER);
    }

    private static EntityMetadata metadata() {

        final ClassName status = ClassName.get(PACKAGE, "OrderStatus");
        final List<PropertyDescriptor> properties
            = List.of(property(REFERENCE, ClassName.get(String.class)), property(CUSTOMER, TypeName.get(UUID.class)),
                new PropertyDescriptor(STATUS, status, List.of(), true, false, false, null));

        return EntityMetadata.builder()
            .naming(PACKAGE, SIMPLE_NAME, ClassName.get(PACKAGE, SIMPLE_NAME), ClassName.get(PACKAGE, "OrderEntity"))
            .idTypeInfo(TypeName.get(UUID.class), TypeName.get(UUID.class))
            .propertyCatalog(new PropertyCatalog(properties, List.of(), Map.of(STATUS, List.of(SUBMITTED, DRAFT))))
            .api(CrudOperationSet.all(), "/orders")
            .persistence("orders", SourceKind.RECORD, PersistenceFlags.NONE, InheritanceInfo.NONE,
                PersistenceConfig.EMPTY)
            .stateMachine(new StateMachineDescriptor(STATUS, status, false,
                List.of(new TransitionDescriptor(DRAFT, "submit", SUBMITTED, "", null))))
            .build();
    }

    private static PropertyDescriptor property(final String name, final TypeName type) {

        return new PropertyDescriptor(name, type, List.of(), false, false, false, null);
    }
}
