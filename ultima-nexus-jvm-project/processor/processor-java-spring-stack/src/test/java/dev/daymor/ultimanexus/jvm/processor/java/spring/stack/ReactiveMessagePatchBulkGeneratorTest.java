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
import java.util.Set;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeName;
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
import dev.daymor.ultimanexus.jvm.processor.common.action.ActionCatalog;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.InputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkConfig;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkSafetyPolicies;
import dev.daymor.ultimanexus.jvm.processor.common.security.OwnershipConfig;
import dev.daymor.ultimanexus.jvm.processor.common.tenancy.TenantScope;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests proving {@link ReactiveMessageConsumerConfigGenerator} carries the entity's merge patch and body-driven
 * bulk operations over reactive messaging, as the peers of the blocking {@code patchConsumer} and bulk consumers.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ReactiveMessagePatchBulkGeneratorTest {

    /** The patch dispatcher bean of the sample entity. */
    private static final String PATCH_DISPATCHER
        = "ReactivePatchCommandDispatcher<UUID, AccountEntity> accountPatchCommandDispatcher";

    /** The bulk dispatcher bean of the sample entity. */
    private static final String BULK_DISPATCHER
        = "ReactiveBulkCommandDispatcher<UUID, AccountEntity> accountBulkCommandDispatcher";

    /** The function bean signature prefix of the sample entity's functions. */
    private static final String FUNCTION_BEAN = "Function<Flux<Message<EventMessage>>, Mono<Void>> account";

    /** The expression building the dispatchers' acting context. */
    private static final String ACTING = "new ReactiveInboundActing(";

    /** The owned entity's scope expression. */
    private static final String SCOPE = "InboundOwnershipScope.of(ownershipRegistry.policyFor(\"Account\")";

    /** Source package of the sample entity. */
    private static final String PACKAGE_NAME = "com.example";

    /** Source simple name of the sample entity. */
    private static final String ENTITY_NAME = "Account";

    /** The generated entity simple name. */
    private static final String ENTITY_SIMPLE = "AccountEntity";

    /** The inheritance discriminator the builder requires but the entity does not use. */
    private static final String INHERITANCE_NONE = "NONE";

    /** The assertion description of an acting context. */
    private static final String ACTING_CONTEXT = "acting context";

    /** The assertion description of an acting scope. */
    private static final String ACTS_IN_SCOPE = "acts in the principal's scope";

    /** The assertion description of an absent patch dispatcher. */
    private static final String NO_PATCH = "no patch dispatcher";

    /** The generated patch dispatcher class. */
    private static final String PATCH_DISPATCHER_CLASS = "ReactivePatchCommandDispatcher";

    /** The assertion description of the save-all function. */
    private static final String SAVE_ALL_FUNCTION = "save-all function";

    /** The save-all function bean signature. */
    private static final String SAVE_ALL_BEAN = FUNCTION_BEAN + "SaveAll(";

    /** The assertion description of an absent bulk dispatcher. */
    private static final String NO_BULK = "no bulk dispatcher";

    /** The generated bulk dispatcher class. */
    private static final String BULK_DISPATCHER_CLASS = "ReactiveBulkCommandDispatcher";

    /** The assertion description of the patch dispatcher bean. */
    private static final String PATCH_DISPATCHER_BEAN = "patch dispatcher bean";

    /** The assertion description of the bulk dispatcher bean. */
    private static final String BULK_DISPATCHER_BEAN = "bulk dispatcher bean";

    @Test
    void shouldEmitPatchDispatcherBoundToTheApplierAndPartialBodyWhenPatchIsExposed() {

        final String code = generate(OwnershipConfig.none(), allOperations(), BulkConfig.disabled());

        assertThat(code).as(PATCH_DISPATCHER_BEAN).contains(PATCH_DISPATCHER);
        assertThat(code).as("patch applier injected").contains("AccountPatchApplier patchApplier");
        assertThat(code).as("applier bound with its body type").contains("new PatchBinding<>(patchApplier, ");
        assertThat(code).as("patch use case is the reactive service").contains("UUID::fromString, service,");
        assertThat(code).as("patch function bean").contains(FUNCTION_BEAN + "Patch(");
        assertThat(code).as("patch function delegates").contains("return dispatcher.function()");
    }

    @Test
    void shouldActAsTheConfiguredPrincipalInTheMessageTenantWhenPatchIsEmitted() {

        final String code = generate(OwnershipConfig.none(), allOperations(), BulkConfig.disabled());

        assertThat(code).as(ACTING_CONTEXT).contains(ACTING);
        assertThat(code).as("tenant binder provider").contains("ObjectProvider<InboundTenantBinder> tenantBinder");
        assertThat(code).as("principal binder provider")
            .contains("ObjectProvider<ReactiveInboundPrincipalBinder> principalBinder");
        assertThat(code).as("configured principal provider").contains("ObjectProvider<MessagingPrincipal> principal");
        assertThat(code).as("falls back to a no-op tenant binder")
            .contains("tenantBinder.getIfAvailable(InboundTenantBinder::noop)");
        assertThat(code).as("falls back to a no-op principal binder")
            .contains("principalBinder.getIfAvailable(ReactiveInboundPrincipalBinder::noop)");
        assertThat(code).as("falls back to the anonymous principal")
            .contains("principal.getIfAvailable(MessagingPrincipal::anonymous)");
        assertThat(code).as("no scope for an entity that owns nothing").doesNotContain("InboundOwnershipScope");
    }

    @Test
    void shouldPatchInThePrincipalsScopeWhenEntityIsOwned() {

        final String code = generate(owned(), allOperations(), BulkConfig.disabled());

        assertThat(code).as(PATCH_DISPATCHER_BEAN).contains(PATCH_DISPATCHER);
        assertThat(code).as(ACTS_IN_SCOPE).contains(SCOPE);
        assertThat(code).as("ownership registry injected").contains("OwnershipRegistry ownershipRegistry");
    }

    @Test
    void shouldNotEmitPatchWhenEntityExposesNone() {

        final String code
            = generate(OwnershipConfig.none(), CrudOperationSet.of("SAVE", "UPDATE_BY_ID"), BulkConfig.disabled());

        assertThat(code).as(NO_PATCH).doesNotContain(PATCH_DISPATCHER_CLASS);
        assertThat(code).as("no patch function").doesNotContain("accountPatch");
    }

    @Test
    void shouldNotEmitPatchWhenMessagingInputDoesNotCarryIt() {

        final String code = generate(OwnershipConfig.none(), allOperations(), BulkConfig.disabled(),
            EnumSet.of(CrudOperation.SAVE), BulkDeliverySemantic.ATOMIC);

        assertThat(code).as(NO_PATCH).doesNotContain(PATCH_DISPATCHER_CLASS);
    }

    @Test
    void shouldEmitEveryEnabledBulkFunctionOverOneDispatcher() {

        final String code = generate(OwnershipConfig.none(), allOperations(),
            bulk(BulkOperation.SAVE_ALL, BulkOperation.UPDATE_ALL, BulkOperation.DELETE_ALL_BY_ID));

        assertThat(code).as(BULK_DISPATCHER_BEAN).contains(BULK_DISPATCHER);
        assertThat(code).as("bulk properties injected").contains("BulkProperties bulkProperties");
        assertThat(code).as("every port is the service").contains("new ReactiveBulkPorts<>(service, service, service)");
        assertThat(code).as("limits shared with the REST surface and the declared delivery")
            .contains("new BulkDispatchPolicy(bulkProperties.toBulkLimits(), BulkDeliverySemantic.ATOMIC)");
        assertThat(code).as(ACTING_CONTEXT).contains(ACTING);
        assertThat(code).as(SAVE_ALL_FUNCTION).contains(SAVE_ALL_BEAN).contains("return dispatcher.saveAllFunction()");
        assertThat(code).as("update-all function")
            .contains(FUNCTION_BEAN + "UpdateAll(")
            .contains("return dispatcher.updateAllFunction()");
        assertThat(code).as("delete-all function")
            .contains(FUNCTION_BEAN + "DeleteAll(")
            .contains("return dispatcher.deleteAllFunction()");
    }

    @Test
    void shouldDisableTheBulkPortsTheEntityDoesNotEnable() {

        final String code = generate(OwnershipConfig.none(), allOperations(), bulk(BulkOperation.SAVE_ALL));

        assertThat(code).as("only save-all is bound").contains("new ReactiveBulkPorts<>(service, null, null)");
        assertThat(code).as(SAVE_ALL_FUNCTION).contains(SAVE_ALL_BEAN);
        assertThat(code).as("no update-all function").doesNotContain("accountUpdateAll");
        assertThat(code).as("no delete-all function").doesNotContain("accountDeleteAll");
    }

    @Test
    void shouldDriveScopeTakingBulkPortsInThePrincipalsScopeWhenEntityIsOwned() {

        final String code = generate(owned(), allOperations(),
            bulk(BulkOperation.SAVE_ALL, BulkOperation.UPDATE_ALL, BulkOperation.DELETE_ALL_BY_ID));

        assertThat(code).as("scope-taking ports").contains("new ReactiveOwnedBulkPorts<>(service, service, service)");
        assertThat(code).as("no unscoped ports").doesNotContain("new ReactiveBulkPorts");
        assertThat(code).as(ACTS_IN_SCOPE).contains(SCOPE);
    }

    @Test
    void shouldNotEmitBulkWhenTheEntityEnablesNone() {

        final String code = generate(OwnershipConfig.none(), allOperations(), BulkConfig.disabled());

        assertThat(code).as(NO_BULK).doesNotContain(BULK_DISPATCHER_CLASS);
    }

    @Test
    void shouldNotEmitBulkWhenTheEntityOptsOutOfBulkDelivery() {

        final String code = generate(OwnershipConfig.none(), allOperations(), bulk(BulkOperation.SAVE_ALL),
            EnumSet.noneOf(CrudOperation.class), BulkDeliverySemantic.NONE);

        assertThat(code).as(NO_BULK).doesNotContain(BULK_DISPATCHER_CLASS);
    }

    @Test
    void shouldNotEmitBulkOperationTheServiceDoesNotBuild() {

        final String code = generate(OwnershipConfig.none(), CrudOperationSet.of("FIND_BY_ID"),
            bulk(BulkOperation.SAVE_ALL, BulkOperation.UPDATE_ALL, BulkOperation.DELETE_ALL_BY_ID));

        assertThat(code).as(NO_BULK).doesNotContain(BULK_DISPATCHER_CLASS);
    }

    @Test
    void shouldEmitNoRestoreFunctionBecauseTheReactiveStackHasNoSoftDelete() {

        final String code = generate(OwnershipConfig.none(), allOperations(), bulk(BulkOperation.SAVE_ALL));

        assertThat(code).as("no restore function").doesNotContain("Restore").doesNotContain("restore");
    }

    private static OwnershipConfig owned() {

        return new OwnershipConfig(true, "owner", List.of(), true, "", "");
    }

    private static CrudOperationSet allOperations() {

        return CrudOperationSet.all();
    }

    private static BulkConfig bulk(final BulkOperation... operations) {

        return new BulkConfig(EnumSet.copyOf(List.of(operations)), BulkStrategy.PARTIAL, -1, -1,
            BulkSafetyPolicies.inheritAll(), true, false);
    }

    private static
        String generate(final OwnershipConfig ownership, final CrudOperationSet operations, final BulkConfig bulk) {

        return generate(ownership, operations, bulk, EnumSet.noneOf(CrudOperation.class), BulkDeliverySemantic.ATOMIC);
    }

    private static String generate(
        final OwnershipConfig ownership, final CrudOperationSet operations, final BulkConfig bulk,
        final Set<CrudOperation> messagingOperations, final BulkDeliverySemantic delivery) {

        return new ReactiveMessageConsumerConfigGenerator(
            metadata(ownership, operations, messagingOperations, delivery), bulk, "test.Processor").generate()
            .toString();
    }

    private static EntityMetadata metadata(
        final OwnershipConfig ownership, final CrudOperationSet operations,
        final Set<CrudOperation> messagingOperations, final BulkDeliverySemantic delivery) {

        final AdapterPlan plan = new AdapterPlan(EnumSet.of(InputAdapterKind.REACTIVE_MESSAGING),
            EnumSet.of(OutputAdapterKind.R2DBC), messagingOperations, delivery, null, null);
        final ClassName stringType = ClassName.get(String.class);
        final List<PropertyDescriptor> scalars
            = List.of(new PropertyDescriptor("reference", stringType, List.of(), false, false, false, null));
        final TypeName idType = ClassName.get("java.util", "UUID");
        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY_NAME, ClassName.get(PACKAGE_NAME, ENTITY_NAME),
                ClassName.get(PACKAGE_NAME, ENTITY_SIMPLE))
            .idTypeInfo(idType, idType)
            .propertyCatalog(scalars, List.of())
            .api(operations, "/accounts")
            .persistence("account", SourceKind.RECORD,
                new PersistenceFlags(false, false, false, TenantScope.NONE, ownership),
                new InheritanceInfo(INHERITANCE_NONE, "dtype", ""), PersistenceConfig.EMPTY)
            .adapterPlan(plan)
            .actions(ActionCatalog.NONE)
            .build();
    }
}
