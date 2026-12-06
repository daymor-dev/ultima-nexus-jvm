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

import java.util.EnumSet;
import java.util.List;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.BulkDeliverySemantic;
import dev.daymor.ultimanexus.jvm.annotation.CrudOperation;
import dev.daymor.ultimanexus.jvm.annotation.GraphQlOperation;
import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.GraphQlDirective;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.InputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for how {@link GraphQlControllerClassGenerator} binds a
 * mutation's payload.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class GraphQlMutationBindingTest {

    /** Source package of the showcase entity. */
    private static final String PACKAGE_NAME = "com.example";

    /** Source simple name of the showcase entity. */
    private static final String ENTITY_NAME = "Order";

    /** The UUID type both the key and a data field use. */
    private static final ClassName UUID_TYPE = ClassName.get("java.util", "UUID");

    /** A data field typed as a UUID, which the schema publishes as a string. */
    private static final String TRACKING_ID = "trackingId";

    @Test
    void shouldCopyEachBoundFieldWhenCreating() {

        final String code
            = generate(new PropertyDescriptor(TRACKING_ID, UUID_TYPE, List.of(), false, false, false, null));

        // The value arrives already converted by the binder; casting the raw map value used to fail at runtime.
        assertThat(code).contains("builder.trackingId(input.trackingId())").doesNotContain("(UUID) input");
    }

    @Test
    void shouldLeaveAnOmittedPrimitiveFieldUnsetWhenMutating() {

        final String code
            = generate(new PropertyDescriptor("quantity", TypeName.INT, List.of(), false, false, false, null));

        assertThat(code).contains("if (input.quantity() != null)");
    }

    private static String generate(final PropertyDescriptor property) {

        final AdapterPlan plan = new AdapterPlan(EnumSet.of(InputAdapterKind.GRAPHQL),
            EnumSet.of(OutputAdapterKind.JPA), EnumSet.noneOf(CrudOperation.class), BulkDeliverySemantic.ATOMIC, null,
            null, null, null, null, null, null, new GraphQlDirective("", EnumSet.noneOf(GraphQlOperation.class), true));
        final EntityMetadata metadata = EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY_NAME, ClassName.get(PACKAGE_NAME, ENTITY_NAME),
                ClassName.get(PACKAGE_NAME, ENTITY_NAME + "Entity"))
            .idTypeInfo(UUID_TYPE, UUID_TYPE)
            .propertyCatalog(List.of(property), List.of())
            .api(CrudOperationSet.all(), "/orders")
            .persistence("orders", SourceKind.RECORD, PersistenceFlags.NONE, new InheritanceInfo("NONE", "dtype", ""),
                PersistenceConfig.EMPTY)
            .adapterPlan(plan)
            .build();

        return new GraphQlControllerClassGenerator(metadata, QueryConfig.disabled(), "test.Processor").generate()
            .toString();
    }
}
