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

import dev.daymor.ultimanexus.jvm.annotation.CrudOperation;
import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipCodegen;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipKind;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipMapping;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipPersistence;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.action.ActionCatalog;
import dev.daymor.ultimanexus.jvm.processor.common.action.ActionDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.action.ActionEndpoint;
import dev.daymor.ultimanexus.jvm.processor.common.action.ActionShape;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.InputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link MessageConsumerConfigGenerator}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class MessageConsumerConfigGeneratorTest {

    /** Source package of the showcase entity. */
    private static final String PACKAGE_NAME = "com.example";

    /** Source simple name of the showcase entity. */
    private static final String ENTITY_NAME = "Order";

    /** Canonical processor name written to {@code @Generated}. */
    private static final String PROCESSOR_NAME = "test.Processor";

    /** The UUID id type the showcase entity is keyed by. */
    private static final ClassName UUID_TYPE = ClassName.get("java.util", "UUID");

    /** The inheritance discriminator the builder requires but the entity does not use. */
    private static final String INHERITANCE_NONE = "NONE";

    /** The generated entity simple name. */
    private static final String ENTITY_SIMPLE = "OrderEntity";

    /** The entity REST path. */
    private static final String REST_PATH = "/orders";

    /** The persistence table-base name. */
    private static final String TABLE_BASE = "order";

    /** The inheritance discriminator column the builder requires. */
    private static final String DISCRIMINATOR = "dtype";

    /** The generated save-consumer bean name asserted present. */
    private static final String SAVE_CONSUMER = "orderSave";

    /** The generated update-consumer bean name asserted present then absent. */
    private static final String UPDATE_CONSUMER = "orderUpdate";

    /** The generated delete-consumer bean name asserted present then absent. */
    private static final String DELETE_CONSUMER = "orderDelete";

    /** The generated restore-consumer bean name asserted present then absent. */
    private static final String RESTORE_CONSUMER = "orderRestore";

    /** The dispatcher constructor argument list when only the save port is carried. */
    private static final String SAVE_ONLY_PORTS = "service, null, null";

    /** The AssertJ description asserting the save consumer is present. */
    private static final String SAVE_PRESENT = "save consumer present";

    /** The generated consumer-bean field-type prefix asserted before a bean name. */
    private static final String CONSUMER_FIELD = "Consumer<Message<EventMessage>> ";

    @Test
    void shouldEmitOneConsumerPerWriteOperationWhenAllEnabled() {

        final String code = new MessageConsumerConfigGenerator(metadata(CrudOperationSet.all()), BulkConfig.disabled(),
            PROCESSOR_NAME).generate().toString();

        assertThat(code).as("class").contains("class OrderMessageConsumers");
        assertThat(code).as("dispatcher bean")
            .contains("MessageCommandDispatcher<UUID, OrderEntity> orderCommandDispatcher");
        assertThat(code).as("uuid parser").contains("UUID::fromString");
        assertThat(code).as("save consumer").contains(CONSUMER_FIELD + SAVE_CONSUMER);
        assertThat(code).as("update consumer").contains(UPDATE_CONSUMER);
        assertThat(code).as("delete consumer").contains(DELETE_CONSUMER);
        assertThat(code).as("save delegates").contains("return dispatcher.saveConsumer()");
        assertThat(code).as("all three ports bound").contains("service, service, service");
        assertThat(code).as("the dispatcher's tenant binder also acts as the configured principal")
            .contains("ObjectProvider<InboundPrincipalBinder> principalBinder")
            .contains("tenantBinder.getIfAvailable(InboundTenantBinder::noop).actingAs(")
            .contains("principal.getIfAvailable(MessagingPrincipal::anonymous)");
    }

    @Test
    void shouldPassNullForDisabledOperationsWhenSaveOnly() {

        final CrudOperationSet saveOnly = CrudOperationSet.of("SAVE");

        final String code
            = new MessageConsumerConfigGenerator(metadata(saveOnly), BulkConfig.disabled(), PROCESSOR_NAME).generate()
                .toString();

        assertThat(code).as(SAVE_PRESENT).contains(SAVE_CONSUMER);
        assertThat(code).as("update consumer absent").doesNotContain(UPDATE_CONSUMER);
        assertThat(code).as("delete consumer absent").doesNotContain(DELETE_CONSUMER);
        assertThat(code).as("update + delete ports null").contains(SAVE_ONLY_PORTS);
    }

    @Test
    void shouldScopeConsumersToTheMessagingOperationSubsetWhenCoreEnablesMore() {

        final AdapterPlan saveOnlyMessaging = new AdapterPlan(EnumSet.of(InputAdapterKind.MESSAGING),
            EnumSet.of(OutputAdapterKind.JPA), EnumSet.of(CrudOperation.SAVE));

        final String code = new MessageConsumerConfigGenerator(metadata(CrudOperationSet.all(), saveOnlyMessaging),
            BulkConfig.disabled(), PROCESSOR_NAME).generate().toString();

        assertThat(code).as(SAVE_PRESENT).contains(SAVE_CONSUMER);
        assertThat(code).as("update consumer scoped out").doesNotContain(UPDATE_CONSUMER);
        assertThat(code).as("delete consumer scoped out").doesNotContain(DELETE_CONSUMER);
        assertThat(code).as("update + delete ports null despite core enabling them").contains(SAVE_ONLY_PORTS);
    }

    @Test
    void shouldEmitTheRestoreConsumerWhenEntityIsRestorable() {

        final String code
            = new MessageConsumerConfigGenerator(restorableMetadata(), BulkConfig.disabled(), PROCESSOR_NAME).generate()
                .toString();

        assertThat(code).as("restore consumer present").contains(RESTORE_CONSUMER);
        assertThat(code).as("restore delegates").contains("return dispatcher.restoreConsumer()");
        assertThat(code).as("all four ports bound").contains("service, service, service, service");
    }

    @Test
    void shouldNotEmitTheRestoreConsumerWhenEntityIsNotRestorable() {

        final String code = new MessageConsumerConfigGenerator(metadata(CrudOperationSet.all()), BulkConfig.disabled(),
            PROCESSOR_NAME).generate().toString();

        assertThat(code).as("restore consumer absent").doesNotContain(RESTORE_CONSUMER);
        assertThat(code).as("restore port null").contains("service, service, service, null");
    }

    private static EntityMetadata metadata(final CrudOperationSet ops) {

        return metadata(ops, AdapterPlan.DEFAULT, PersistenceFlags.NONE, PersistenceConfig.EMPTY);
    }

    private static EntityMetadata metadata(final CrudOperationSet ops, final AdapterPlan adapterPlan) {

        return metadata(ops, adapterPlan, PersistenceFlags.NONE, PersistenceConfig.EMPTY);
    }

    private static EntityMetadata metadata(
        final CrudOperationSet ops, final AdapterPlan adapterPlan, final PersistenceFlags flags,
        final PersistenceConfig config) {

        return metadata(ops, adapterPlan, flags, config, ActionCatalog.NONE);
    }

    private static EntityMetadata metadata(
        final CrudOperationSet ops, final AdapterPlan adapterPlan, final PersistenceFlags flags,
        final PersistenceConfig config, final ActionCatalog actions) {

        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY_NAME, ClassName.get(PACKAGE_NAME, ENTITY_NAME),
                ClassName.get(PACKAGE_NAME, ENTITY_SIMPLE))
            .idTypeInfo(UUID_TYPE, UUID_TYPE)
            .propertyCatalog(List.<PropertyDescriptor>of(), List.of())
            .api(ops, REST_PATH)
            .persistence(TABLE_BASE, SourceKind.RECORD, flags, new InheritanceInfo(INHERITANCE_NONE, DISCRIMINATOR, ""),
                config)
            .adapterPlan(adapterPlan)
            .actions(actions)
            .build();
    }

    private static EntityMetadata restorableMetadata() {

        final PersistenceFlags softDelete = PersistenceFlags.of(false, false, true);
        final PersistenceConfig restorable = new PersistenceConfig(false, false, false, List.of(), List.of(), true);
        return metadata(CrudOperationSet.all(), AdapterPlan.DEFAULT, softDelete, restorable);
    }

    @Test
    void shouldEmitThePatchConsumerWhenPatchEnabledWithJpaOutput() {

        final String code = new MessageConsumerConfigGenerator(metadata(CrudOperationSet.all()), BulkConfig.disabled(),
            PROCESSOR_NAME).generate().toString();

        assertThat(code).as("patch consumer present").contains("Consumer<Message<EventMessage>> orderPatch");
        assertThat(code).as("patch delegates").contains("return dispatcher.patchConsumer()");
        assertThat(code).as("patch applier injected").contains("OrderPatchApplier patchApplier");
        assertThat(code).as("patch port + applier bound")
            .contains("service, service, service, null, service), new PatchBinding<>(patchApplier");
    }

    @Test
    void shouldNotEmitThePatchConsumerWhenNoJpaOutput() {

        final AdapterPlan messagingOutput
            = new AdapterPlan(EnumSet.of(InputAdapterKind.MESSAGING), EnumSet.of(OutputAdapterKind.MESSAGING));

        final String code = new MessageConsumerConfigGenerator(metadata(CrudOperationSet.all(), messagingOutput),
            BulkConfig.disabled(), PROCESSOR_NAME).generate().toString();

        assertThat(code).as("patch consumer absent").doesNotContain("orderPatch");
        assertThat(code).as("patch applier not injected").doesNotContain("PatchApplier");
        assertThat(code).as("patch port null").contains("null)");
    }

    @Test
    void shouldEmitActionConsumerForMessagingCommandAction() {

        final String code = new MessageConsumerConfigGenerator(actionMetadata(ActionShape.SELF_MUTATION),
            BulkConfig.disabled(), PROCESSOR_NAME).generate().toString();

        assertThat(code).as("action consumer present").contains("Consumer<Message<EventMessage>> orderShip");
        assertThat(code).as("action dispatcher wired").contains("new ActionCommandDispatcher<>");
        assertThat(code).as("command type bound").contains("OrderShipCommand.class");
        assertThat(code).as("use case injected").contains("OrderShipUseCase useCase");
    }

    @Test
    void shouldNotEmitActionConsumerForReadAction() {

        final String code = new MessageConsumerConfigGenerator(actionMetadata(ActionShape.QUERY), BulkConfig.disabled(),
            PROCESSOR_NAME).generate().toString();

        assertThat(code).as("query action consumer absent").doesNotContain("orderShip");
        assertThat(code).as("no action dispatcher").doesNotContain("ActionCommandDispatcher");
    }

    private static EntityMetadata actionMetadata(final ActionShape shape) {

        final String shipVerb = "ship";
        final ActionEndpoint endpoint = new ActionEndpoint(shipVerb, "POST", "", List.of(), false, "", "");
        final ActionDescriptor ship
            = ActionDescriptor.of(shipVerb, shape, List.of(), TypeName.get(String.class), endpoint);
        return metadata(CrudOperationSet.all(), AdapterPlan.DEFAULT, PersistenceFlags.NONE, PersistenceConfig.EMPTY,
            ActionCatalog.of(List.of(ship)));
    }

    @Test
    void shouldEmitLinkAndUnlinkConsumersForManyToManyLinkRelationship() {

        final String code
            = new MessageConsumerConfigGenerator(linkMetadata(), BulkConfig.disabled(), PROCESSOR_NAME).generate()
                .toString();

        assertThat(code).as("link consumer present").contains("Consumer<Message<EventMessage>> orderTagsLink");
        assertThat(code).as("unlink consumer present").contains("Consumer<Message<EventMessage>> orderTagsUnlink");
        assertThat(code).as("link dispatcher wired").contains("new LinkCommandDispatcher<>");
        assertThat(code).as("link service injected").contains("OrderTagService service");
        assertThat(code).as("owner stub built").contains("OrderEntity.builder().id(ownerId).build()");
        assertThat(code).as("target stub built").contains("TagEntity.builder().id(targetId).build()");
        assertThat(code).as("composite key factory").contains("OrderTagId::new");
        assertThat(code).as("link dispatch method").contains(".linkConsumer()");
        assertThat(code).as("unlink dispatch method").contains(".unlinkConsumer()");
    }

    @Test
    void shouldNotEmitLinkConsumersForJoinTableRelationship() {

        final String code
            = new MessageConsumerConfigGenerator(joinTableLinkMetadata(), BulkConfig.disabled(), PROCESSOR_NAME)
                .generate()
                .toString();

        assertThat(code).as("no link consumer for join-table relationship").doesNotContain("orderTagsLink");
        assertThat(code).as("no link dispatcher").doesNotContain("LinkCommandDispatcher");
    }

    private static EntityMetadata linkMetadata() {

        return relationshipMetadata(false);
    }

    private static EntityMetadata joinTableLinkMetadata() {

        return relationshipMetadata(true);
    }

    private static EntityMetadata relationshipMetadata(final boolean joinTable) {

        final RelationshipDescriptor rel = new RelationshipDescriptor(
            new RelationshipKind(RelationshipDescriptor.Type.MANY_TO_MANY, ClassName.get(PACKAGE_NAME, "TagEntity"),
                ClassName.get(PACKAGE_NAME, "Tag")),
            new RelationshipMapping(false, "", "orders", false),
            new RelationshipPersistence(false, List.of(), "", joinTable),
            new RelationshipCodegen(false, false, false, true, false, false, true));
        final PropertyDescriptor tags
            = new PropertyDescriptor("tags", TypeName.OBJECT, List.of(), false, false, false, rel);

        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY_NAME, ClassName.get(PACKAGE_NAME, ENTITY_NAME),
                ClassName.get(PACKAGE_NAME, ENTITY_SIMPLE))
            .idTypeInfo(UUID_TYPE, UUID_TYPE)
            .propertyCatalog(List.of(tags), List.of())
            .api(CrudOperationSet.all(), REST_PATH)
            .persistence(TABLE_BASE, SourceKind.RECORD, PersistenceFlags.NONE,
                new InheritanceInfo(INHERITANCE_NONE, DISCRIMINATOR, ""), PersistenceConfig.EMPTY)
            .adapterPlan(AdapterPlan.DEFAULT)
            .build();
    }
}
