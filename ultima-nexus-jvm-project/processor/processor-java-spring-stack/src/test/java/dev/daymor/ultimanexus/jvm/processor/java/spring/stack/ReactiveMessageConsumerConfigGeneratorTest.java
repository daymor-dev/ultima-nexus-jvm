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
import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.action.ActionCatalog;
import dev.daymor.ultimanexus.jvm.processor.common.action.ActionDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.action.ActionEndpoint;
import dev.daymor.ultimanexus.jvm.processor.common.action.ActionShape;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.InputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.security.OwnershipConfig;
import dev.daymor.ultimanexus.jvm.processor.common.tenancy.TenantScope;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ReactiveMessageConsumerConfigGenerator}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ReactiveMessageConsumerConfigGeneratorTest {

    /** The reactive principal-binder provider a dispatcher or action bean receives. */
    private static final String BINDER_PROVIDER = "ObjectProvider<ReactiveInboundPrincipalBinder> principalBinder";

    /** The no-op fallback of an absent reactive principal binder. */
    private static final String BINDER_FALLBACK
        = "principalBinder.getIfAvailable(ReactiveInboundPrincipalBinder::noop)";

    /** The anonymous fallback of an absent configured principal. */
    private static final String ANONYMOUS_FALLBACK = "principal.getIfAvailable(MessagingPrincipal::anonymous)";

    /** The acting context a generated dispatcher is constructed with. */
    private static final String NEW_ACTING = "new ReactiveInboundActing(";

    /** The configured-principal provider an action function bean receives. */
    private static final String PRINCIPAL_PROVIDER = "ObjectProvider<MessagingPrincipal> principal";

    /** The action function bean of the sample action. */
    private static final String SHIP_BEAN = "accountShip";

    /** The generated reactive action dispatcher. */
    private static final String ACTION_DISPATCHER = "ReactiveActionCommandDispatcher";

    /** The assertion description of an absent action dispatcher. */
    private static final String NO_DISPATCHER = "no action dispatcher";

    /** Source package of the showcase entity. */
    private static final String PACKAGE_NAME = "com.example";

    /** Source simple name of the showcase entity. */
    private static final String ENTITY_NAME = "Account";

    /** The generated entity simple name. */
    private static final String ENTITY_SIMPLE = "AccountEntity";

    /** Canonical processor name written to {@code @Generated}. */
    private static final String PROCESSOR_NAME = "test.Processor";

    /** The request path the entity is exposed at. */
    private static final String PATH = "/accounts";

    /** The UUID id type the showcase entity is keyed by. */
    private static final ClassName UUID_TYPE = ClassName.get("java.util", "UUID");

    /** The String scalar type. */
    private static final ClassName STRING_TYPE = ClassName.get("java.lang", "String");

    /** The inheritance discriminator the builder requires but the entity does not use. */
    private static final String INHERITANCE_NONE = "NONE";

    @Test
    void shouldRegisterDispatcherBeanBoundToReactiveServiceWhenGenerating() {

        final String code = generate();

        assertThat(code).as("class").contains("class AccountReactiveMessageConsumers");
        assertThat(code).as("configuration").contains("@Configuration");
        assertThat(code).as("dispatcher bean")
            .contains("ReactiveMessageCommandDispatcher<UUID, AccountEntity> accountCommandDispatcher");
        assertThat(code).as("injects mapper").contains("InboundEventMessageMapper mapper");
        assertThat(code).as("injects reactive service").contains("AccountService service");
        assertThat(code).as("tenant binder provider").contains("ObjectProvider<InboundTenantBinder> tenantBinder");
        assertThat(code).as("bundles the reactive write ports")
            .contains("new ReactiveWritePorts<>(service, service, service)");
        assertThat(code).as("id parser").contains("UUID::fromString");
    }

    @Test
    void shouldRunSaveUpdateAndDeleteAsTheConfiguredPrincipalWhenGenerating() {

        final String code = generate();

        assertThat(code).as("crud dispatcher receives the binder provider").contains(BINDER_PROVIDER);
        assertThat(code).as("crud dispatcher receives the principal provider").contains(PRINCIPAL_PROVIDER);
        assertThat(code).as("the dispatcher runs every command through the acting context")
            .contains(NEW_ACTING)
            .contains(BINDER_FALLBACK)
            .contains(ANONYMOUS_FALLBACK);
    }

    @Test
    void shouldEmitFunctionBeansPerEnabledWriteOperationWhenGenerating() {

        final String code = generate();

        assertThat(code).as("save function bean")
            .contains("Function<Flux<Message<EventMessage>>, Mono<Void>> accountSave");
        assertThat(code).as("save delegates").contains("return dispatcher.saveFunction()");
        assertThat(code).as("update function bean")
            .contains("Function<Flux<Message<EventMessage>>, Mono<Void>> accountUpdate");
        assertThat(code).as("update delegates").contains("return dispatcher.updateFunction()");
        assertThat(code).as("delete function bean")
            .contains("Function<Flux<Message<EventMessage>>, Mono<Void>> accountDelete");
        assertThat(code).as("delete delegates").contains("return dispatcher.deleteFunction()");
    }

    @Test
    void shouldDriveScopeTakingPortsAsTheConfiguredPrincipalWhenEntityIsOwned() {

        final String code = generate(new OwnershipConfig(true, "owner", List.of(), true, "", ""));

        assertThat(code).as("bundles the scope-taking ports")
            .contains("new ReactiveOwnedWritePorts<>(service, service, service)");
        assertThat(code).as("acts as the principal in its scope")
            .contains(NEW_ACTING)
            .contains("InboundOwnershipScope.of(ownershipRegistry.policyFor(\"Account\").orElseThrow(),")
            .contains(ANONYMOUS_FALLBACK + ")");
        assertThat(code).as("injects the configured principal").contains(PRINCIPAL_PROVIDER);
        assertThat(code).as("no unscoped ports").doesNotContain("new ReactiveWritePorts");
    }

    @Test
    void shouldNotResolveScopeWhenEntityIsNotOwned() {

        final String code = generate();

        assertThat(code).as("no scope").doesNotContain("InboundOwnershipScope");
    }

    @Test
    void shouldEmitActionFunctionForMessagingCommandAction() {

        final String code = generate(OwnershipConfig.none(), ActionShape.SELF_MUTATION);

        assertThat(code).as("action function bean")
            .contains("Function<Flux<Message<EventMessage>>, Mono<Void>> accountShip");
        assertThat(code).as("reactive action dispatcher wired").contains("new ReactiveActionCommandDispatcher<>");
        assertThat(code).as("command type bound").contains("AccountShipCommand.class");
        assertThat(code).as("use case injected").contains("AccountShipUseCase useCase");
        assertThat(code).as("use case invoked").contains("useCase::invoke");
        assertThat(code).as("function bound with the action label").contains(".function(\"ship\")");
        assertThat(code).as("no blocking dispatcher").doesNotContain("new ActionCommandDispatcher");
    }

    @Test
    void shouldActAsTheConfiguredPrincipalWhenActionConsumerIsEmitted() {

        final String code = generate(OwnershipConfig.none(), ActionShape.SELF_MUTATION);

        assertThat(code).as("principal binder provider").contains(BINDER_PROVIDER);
        assertThat(code).as("configured principal provider").contains(PRINCIPAL_PROVIDER);
        assertThat(code).as("falls back to a no-op binder").contains(BINDER_FALLBACK);
        assertThat(code).as("falls back to the anonymous principal").contains(ANONYMOUS_FALLBACK);
    }

    @Test
    void shouldEmitActionFunctionForStaticFactoryAction() {

        final String code = generate(OwnershipConfig.none(), ActionShape.STATIC_FACTORY);

        assertThat(code).as("factory action function bean").contains(SHIP_BEAN);
    }

    @Test
    void shouldNotEmitActionFunctionForReadAction() {

        final String code = generate(OwnershipConfig.none(), ActionShape.QUERY);

        assertThat(code).as("query action absent").doesNotContain(SHIP_BEAN);
        assertThat(code).as(NO_DISPATCHER).doesNotContain(ACTION_DISPATCHER);
    }

    @Test
    void shouldNotEmitActionDispatcherWhenEntityDeclaresNoAction() {

        assertThat(generate()).as(NO_DISPATCHER).doesNotContain(ACTION_DISPATCHER);
    }

    private static String generate() {

        return generate(OwnershipConfig.none());
    }

    private static String generate(final OwnershipConfig ownership) {

        return new ReactiveMessageConsumerConfigGenerator(metadata(ownership), PROCESSOR_NAME).generate().toString();
    }

    private static String generate(final OwnershipConfig ownership, final ActionShape shape) {

        return new ReactiveMessageConsumerConfigGenerator(metadata(ownership, actions(shape)), PROCESSOR_NAME)
            .generate()
            .toString();
    }

    private static ActionCatalog actions(final ActionShape shape) {

        final String verb = "ship";
        final ActionEndpoint endpoint = new ActionEndpoint(verb, "POST", "", List.of(), false, "", "");
        return ActionCatalog
            .of(List.of(ActionDescriptor.of(verb, shape, List.of(), TypeName.get(String.class), endpoint)));
    }

    private static EntityMetadata metadata(final OwnershipConfig ownership) {

        return metadata(ownership, ActionCatalog.NONE);
    }

    private static EntityMetadata metadata(final OwnershipConfig ownership, final ActionCatalog actions) {

        final AdapterPlan plan
            = new AdapterPlan(EnumSet.of(InputAdapterKind.REACTIVE_MESSAGING), EnumSet.of(OutputAdapterKind.R2DBC),
                EnumSet.noneOf(CrudOperation.class), BulkDeliverySemantic.ATOMIC, null, null);
        final List<PropertyDescriptor> scalars
            = List.of(new PropertyDescriptor("reference", STRING_TYPE, List.of(), false, false, false, null));
        final TypeName idType = UUID_TYPE;
        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY_NAME, ClassName.get(PACKAGE_NAME, ENTITY_NAME),
                ClassName.get(PACKAGE_NAME, ENTITY_SIMPLE))
            .idTypeInfo(idType, idType)
            .propertyCatalog(scalars, List.of())
            .api(CrudOperationSet.all(), PATH)
            .persistence("account", SourceKind.RECORD,
                new PersistenceFlags(false, false, false, TenantScope.NONE, ownership),
                new InheritanceInfo(INHERITANCE_NONE, "dtype", ""), PersistenceConfig.EMPTY)
            .adapterPlan(plan)
            .actions(actions)
            .build();
    }
}
