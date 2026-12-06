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
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.BulkDeliverySemantic;
import dev.daymor.ultimanexus.jvm.annotation.BulkOperation;
import dev.daymor.ultimanexus.jvm.annotation.BulkStrategy;
import dev.daymor.ultimanexus.jvm.annotation.CrudOperation;
import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.InputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkConfig;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkSafetyPolicies;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the body-driven bulk message consumers emitted by
 * {@link MessageConsumerConfigGenerator} through
 * {@link MessageBulkConsumerEmitter}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class MessageConsumerBulkTest {

    /** Source package of the showcase entity. */
    private static final String PACKAGE_NAME = "com.example";

    /** Source simple name of the showcase entity. */
    private static final String ENTITY_NAME = "Order";

    /** The generated entity simple name. */
    private static final String ENTITY_SIMPLE = "OrderEntity";

    /** Canonical processor name written to {@code @Generated}. */
    private static final String PROCESSOR_NAME = "test.Processor";

    /** The UUID id type the showcase entity is keyed by. */
    private static final ClassName UUID_TYPE = ClassName.get("java.util", "UUID");

    /** The generated bulk dispatcher type asserted present then absent. */
    private static final String BULK_DISPATCHER = "BulkCommandDispatcher";

    /** The AssertJ description asserting the bulk dispatcher is absent. */
    private static final String NO_BULK_DISPATCHER = "no bulk dispatcher";

    /** The generated save-all consumer bean name asserted present then absent. */
    private static final String SAVE_ALL_CONSUMER = "orderSaveAll";

    @Test
    void shouldEmitBulkConsumersWithSemanticWhenBulkEnabledWithJpaOutput() {

        final String code = generate(BulkDeliverySemantic.ATOMIC, OutputAdapterKind.JPA);

        assertThat(code).as("save-all consumer present")
            .contains("Consumer<Message<EventMessage>> " + SAVE_ALL_CONSUMER);
        assertThat(code).as("delete-all consumer present").contains("Consumer<Message<EventMessage>> orderDeleteAll");
        assertThat(code).as("bulk dispatcher wired").contains(BULK_DISPATCHER + "<UUID, OrderEntity>");
        assertThat(code).as("bulk properties injected").contains("BulkProperties bulkProperties");
        assertThat(code).as("limits resolved from bulk config").contains("bulkProperties.toBulkLimits()");
        assertThat(code).as("delivery semantic bound").contains("BulkDeliverySemantic.ATOMIC");
        assertThat(code).as("save-all delegates").contains("return dispatcher.saveAllConsumer()");
    }

    @Test
    void shouldNotEmitBulkConsumersWhenBulkDeliveryIsNone() {

        final String code = generate(BulkDeliverySemantic.NONE, OutputAdapterKind.JPA);

        assertThat(code).as("no bulk consumer when delivery is NONE").doesNotContain(SAVE_ALL_CONSUMER);
        assertThat(code).as(NO_BULK_DISPATCHER).doesNotContain(BULK_DISPATCHER);
    }

    @Test
    void shouldNotEmitBulkConsumersWhenNoJpaOutput() {

        final String code = generate(BulkDeliverySemantic.ATOMIC, OutputAdapterKind.MESSAGING);

        assertThat(code).as("no bulk consumer without a JPA output").doesNotContain(SAVE_ALL_CONSUMER);
        assertThat(code).as(NO_BULK_DISPATCHER).doesNotContain(BULK_DISPATCHER);
    }

    private static String generate(final BulkDeliverySemantic semantic, final OutputAdapterKind output) {

        final AdapterPlan plan = new AdapterPlan(EnumSet.of(InputAdapterKind.MESSAGING), EnumSet.of(output),
            EnumSet.noneOf(CrudOperation.class), semantic);
        return new MessageConsumerConfigGenerator(metadata(plan), bulkConfig(), PROCESSOR_NAME).generate().toString();
    }

    private static EntityMetadata metadata(final AdapterPlan adapterPlan) {

        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY_NAME, ClassName.get(PACKAGE_NAME, ENTITY_NAME),
                ClassName.get(PACKAGE_NAME, ENTITY_SIMPLE))
            .idTypeInfo(UUID_TYPE, UUID_TYPE)
            .propertyCatalog(List.<PropertyDescriptor>of(), List.of())
            .api(CrudOperationSet.all(), "/orders")
            .persistence("order", SourceKind.RECORD, PersistenceFlags.NONE, new InheritanceInfo("NONE", "dtype", ""),
                PersistenceConfig.EMPTY)
            .adapterPlan(adapterPlan)
            .build();
    }

    private static BulkConfig bulkConfig() {

        return new BulkConfig(
            EnumSet.of(BulkOperation.SAVE_ALL, BulkOperation.UPDATE_ALL, BulkOperation.DELETE_ALL_BY_ID),
            BulkStrategy.PARTIAL, -1, -1, BulkSafetyPolicies.inheritAll(), true, false);
    }
}
