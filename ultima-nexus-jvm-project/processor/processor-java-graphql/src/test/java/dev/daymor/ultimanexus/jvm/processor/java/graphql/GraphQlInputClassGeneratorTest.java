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

package dev.daymor.ultimanexus.jvm.processor.java.graphql;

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

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link GraphQlInputClassGenerator}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class GraphQlInputClassGeneratorTest {

    /** Source package of the showcase entity. */
    private static final String PACKAGE_NAME = "com.example";

    /** Source simple name of the showcase entity. */
    private static final String ENTITY_NAME = "Order";

    /** The UUID type both the key and a data field use. */
    private static final ClassName UUID_TYPE = ClassName.get("java.util", "UUID");

    @Test
    void shouldTypeEachComponentLikeTheEntityFieldWhenGenerated() {

        final String code = generate(List.of(property("trackingId", UUID_TYPE),
            enumProperty("status", ClassName.get(PACKAGE_NAME, "OrderStatus"))));

        // A typed component is what makes the engine convert the string the schema carries.
        assertThat(code).contains("private final UUID trackingId;")
            .contains("private final OrderStatus status;")
            .contains("public UUID trackingId()");
    }

    @Test
    void shouldTakeEveryComponentAsNullableConstructorParameterWhenGenerated() {

        final String code = generate(List.of(property("placedOn", ClassName.get("java.time", "LocalDate"))));

        // An omitted input field arrives as null, and the binder fills the class through this constructor.
        assertThat(code).contains("public OrderGraphQlInput(@Nullable final LocalDate placedOn)");
    }

    @Test
    void shouldBoxPrimitiveFieldsWhenGenerated() {

        final String code = generate(List.of(property("quantity", TypeName.INT)));

        assertThat(code).contains("private final Integer quantity;");
    }

    @Test
    void shouldNotApplyWhenNoMutationIsPublished() {

        final GraphQlDirective readsOnly
            = new GraphQlDirective("", EnumSet.of(GraphQlOperation.FIND_BY_ID, GraphQlOperation.FIND_ALL), true);

        assertThat(GraphQlInputClassGenerator.applies(metadata(List.of(), readsOnly))).isFalse();
    }

    private static PropertyDescriptor property(final String name, final TypeName type) {

        return new PropertyDescriptor(name, type, List.of(), false, false, false, null);
    }

    private static PropertyDescriptor enumProperty(final String name, final TypeName type) {

        return new PropertyDescriptor(name, type, List.of(), true, false, false, null);
    }

    private static String generate(final List<PropertyDescriptor> properties) {

        return new GraphQlInputClassGenerator(
            metadata(properties, new GraphQlDirective("", EnumSet.noneOf(GraphQlOperation.class), true)),
            "test.Processor").generate().toString();
    }

    private static
        EntityMetadata metadata(final List<PropertyDescriptor> properties, final GraphQlDirective directive) {

        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY_NAME, ClassName.get(PACKAGE_NAME, ENTITY_NAME),
                ClassName.get(PACKAGE_NAME, ENTITY_NAME + "Entity"))
            .idTypeInfo(UUID_TYPE, UUID_TYPE)
            .propertyCatalog(properties, List.of())
            .api(CrudOperationSet.all(), "/orders")
            .persistence("orders", SourceKind.RECORD, PersistenceFlags.NONE, new InheritanceInfo("NONE", "dtype", ""),
                PersistenceConfig.EMPTY)
            .adapterPlan(new AdapterPlan(EnumSet.of(InputAdapterKind.GRAPHQL), EnumSet.of(OutputAdapterKind.JPA),
                EnumSet.noneOf(CrudOperation.class), BulkDeliverySemantic.ATOMIC, null, null, null, null, null, null,
                null, directive))
            .build();
    }
}
