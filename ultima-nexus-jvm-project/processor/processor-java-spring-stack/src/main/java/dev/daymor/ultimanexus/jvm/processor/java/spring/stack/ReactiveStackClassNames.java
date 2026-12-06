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

import com.squareup.javapoet.ClassName;

/**
 * Centralises the reactive service-interface and reactive controller-
 * interface {@link ClassName} constants the {@link ReactiveServiceClassGenerator}
 * and {@link ReactiveControllerClassGenerator} emit into generated source.
 *
 * <p>
 * Following the framework's import rule for code generators, every
 * {@code (package, simple-name)} pair the reactive service and controller
 * generators emit lives here as a named constant rather than an inline
 * string, so the generated source stays free of fully-qualified type names
 * and its dependencies on the reactive WebFlux service and REST base
 * interfaces are visible to tooling.
 * </p>
 *
 * {@snippet :
 *
 * builder.addSuperinterface(ReactiveStackClassNames.REACTIVE_SERVICE_SAVE);
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactiveServiceClassGenerator
 * @see    ReactiveControllerClassGenerator
 * @since  0.9.0
 */
@SuppressWarnings("PMD.LongVariable")
final class ReactiveStackClassNames {

    /** The reactive WebFlux service-interface package. */
    private static final String SERVICE_PACKAGE = "dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.service";

    /** The reactive WebFlux REST-controller-interface package. */
    private static final String REST_PACKAGE = "dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.rest";

    /** The reactive WebFlux bulk-controller-interface package. */
    private static final String BULK_PACKAGE = "dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.bulk";

    /** The reactive input-port package. */
    private static final String INPUT_PORT_PACKAGE = "dev.daymor.ultimanexus.jvm.application.port.input.reactive";

    /** The reactive message-driven input runtime package. */
    private static final String MESSAGING_PACKAGE
        = "dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.messaging";

    /** The HTTP-contract package. */
    private static final String HTTP_CONTRACT_PACKAGE = "dev.daymor.ultimanexus.jvm.application.contract.http";

    /** The event-contract package. */
    private static final String EVENT_CONTRACT_PACKAGE = "dev.daymor.ultimanexus.jvm.application.contract.event";

    /** The neutral security-contract package. */
    private static final String SECURITY_CONTRACT_PACKAGE = "dev.daymor.ultimanexus.jvm.application.contract.security";

    /** The package the reactive security seams live in. */
    private static final String SECURITY_REACTIVE_PACKAGE
        = "dev.daymor.ultimanexus.jvm.infrastructure.spring.security.reactive";

    /** The reactive dispatcher answering a lookup by business key. */
    static final ClassName REACTIVE_MESSAGE_LOOKUP_DISPATCHER
        = ClassName.get(MESSAGING_PACKAGE, "ReactiveMessageLookupDispatcher");

    /** The reactive message-command dispatcher driving the reactive write use cases. */
    static final ClassName REACTIVE_MESSAGE_COMMAND_DISPATCHER
        = ClassName.get(MESSAGING_PACKAGE, "ReactiveMessageCommandDispatcher");

    /** The reactive action dispatcher driving one business-action use case from inbound messages. */
    static final ClassName REACTIVE_ACTION_COMMAND_DISPATCHER
        = ClassName.get(MESSAGING_PACKAGE, "ReactiveActionCommandDispatcher");

    /** Makes the configured principal the acting one for a reactive unit of work. */
    static final ClassName REACTIVE_INBOUND_PRINCIPAL_BINDER
        = ClassName.get(EVENT_CONTRACT_PACKAGE, "ReactiveInboundPrincipalBinder");

    /** The reactive patch dispatcher driving the merge-patch use case from inbound messages. */
    static final ClassName REACTIVE_PATCH_COMMAND_DISPATCHER
        = ClassName.get(MESSAGING_PACKAGE, "ReactivePatchCommandDispatcher");

    /** The reactive bulk dispatcher driving the body-driven bulk use cases from inbound messages. */
    static final ClassName REACTIVE_BULK_COMMAND_DISPATCHER
        = ClassName.get(MESSAGING_PACKAGE, "ReactiveBulkCommandDispatcher");

    /** The reactive bulk use-case ports the bulk dispatcher drives, bundled. */
    static final ClassName REACTIVE_BULK_PORTS = ClassName.get(MESSAGING_PACKAGE, "ReactiveBulkPorts");

    /** The scope-taking reactive bulk use-case ports the bulk dispatcher drives for an owned entity. */
    static final ClassName REACTIVE_OWNED_BULK_PORTS = ClassName.get(MESSAGING_PACKAGE, "ReactiveOwnedBulkPorts");

    /** The tenant, principal and ownership-scope context a reactive messaging command runs in. */
    static final ClassName REACTIVE_INBOUND_ACTING = ClassName.get(MESSAGING_PACKAGE, "ReactiveInboundActing");

    /** The reactive write use-case ports the dispatcher drives, bundled. */
    static final ClassName REACTIVE_WRITE_PORTS = ClassName.get(MESSAGING_PACKAGE, "ReactiveWritePorts");

    /** The scope-taking reactive write use-case ports the dispatcher drives for an owned entity. */
    static final ClassName REACTIVE_OWNED_WRITE_PORTS = ClassName.get(MESSAGING_PACKAGE, "ReactiveOwnedWritePorts");

    /** Resolves the ownership scope a reactive message consumer acts in from its configured principal. */
    static final ClassName INBOUND_OWNERSHIP_SCOPE = ClassName.get(MESSAGING_PACKAGE, "InboundOwnershipScope");

    /** The reactive event-publication seam the reactive messaging output adapter publishes through. */
    static final ClassName REACTIVE_EVENT_PUBLISHER_PORT
        = ClassName.get(EVENT_CONTRACT_PACKAGE, "ReactiveEventPublisherPort");

    /** The reactive HTTP-client output port. */
    static final ClassName REACTIVE_HTTP_CLIENT_PORT = ClassName.get(HTTP_CONTRACT_PACKAGE, "ReactiveHttpClientPort");

    /** The neutral HTTP request type. */
    static final ClassName HTTP_REQUEST = ClassName.get(HTTP_CONTRACT_PACKAGE, "HttpRequest");

    /** The neutral HTTP method enum. */
    static final ClassName HTTP_METHOD = ClassName.get(HTTP_CONTRACT_PACKAGE, "HttpMethod");

    /** The reactive save input port. */
    static final ClassName REACTIVE_INPUT_PORT_SAVE = ClassName.get(INPUT_PORT_PACKAGE, "ReactiveInputPortSave");

    /** The scope-taking create input port, whose owner the caller does not choose. */
    static final ClassName REACTIVE_INPUT_PORT_SAVE_OWNED
        = ClassName.get(INPUT_PORT_PACKAGE, "ReactiveInputPortSaveOwned");

    /** The reactive find-by-business-key input port. */
    static final ClassName REACTIVE_INPUT_PORT_FIND_BY_BUSINESS_KEY
        = ClassName.get(INPUT_PORT_PACKAGE, "ReactiveInputPortFindByBusinessKey");

    /** The reactive find-by-id input port. */
    static final ClassName REACTIVE_INPUT_PORT_FIND_BY_ID
        = ClassName.get(INPUT_PORT_PACKAGE, "ReactiveInputPortFindById");

    /** The reactive exists-by-id input port. */
    static final ClassName REACTIVE_INPUT_PORT_EXISTS_BY_ID
        = ClassName.get(INPUT_PORT_PACKAGE, "ReactiveInputPortExistsById");

    /** The reactive update-by-id input port. */
    static final ClassName REACTIVE_INPUT_PORT_UPDATE_BY_ID
        = ClassName.get(INPUT_PORT_PACKAGE, "ReactiveInputPortUpdateById");

    /** The reactive delete-by-id input port. */
    static final ClassName REACTIVE_INPUT_PORT_DELETE_BY_ID
        = ClassName.get(INPUT_PORT_PACKAGE, "ReactiveInputPortDeleteById");

    /** The reactive restore-by-id input port. */
    static final ClassName REACTIVE_INPUT_PORT_RESTORE_BY_ID
        = ClassName.get(INPUT_PORT_PACKAGE, "ReactiveInputPortRestoreById");

    /** The reactive input port streaming the soft-deleted rows. */
    static final ClassName REACTIVE_INPUT_PORT_FIND_ALL_DELETED
        = ClassName.get(INPUT_PORT_PACKAGE, "ReactiveInputPortFindAllDeleted");

    /** The reactive filtered find-all input port. */
    static final ClassName REACTIVE_INPUT_PORT_FIND_ALL_FILTERED
        = ClassName.get(INPUT_PORT_PACKAGE, "ReactiveInputPortFindAllFiltered");

    /** The reactive filtered-count input port. */
    static final ClassName REACTIVE_INPUT_PORT_COUNT_FILTERED
        = ClassName.get(INPUT_PORT_PACKAGE, "ReactiveInputPortCountFiltered");

    /** The reactive aggregate input port. */
    static final ClassName REACTIVE_INPUT_PORT_AGGREGATE_FILTERED
        = ClassName.get(INPUT_PORT_PACKAGE, "ReactiveInputPortAggregateFiltered");

    /** The reactive page-assembling find-all input port. */
    static final ClassName REACTIVE_INPUT_PORT_FIND_ALL_PAGED
        = ClassName.get(INPUT_PORT_PACKAGE, "ReactiveInputPortFindAllPaged");

    /** The reactive apply-patch-by-id input port. */
    static final ClassName REACTIVE_INPUT_PORT_APPLY_PATCH_BY_ID
        = ClassName.get(INPUT_PORT_PACKAGE, "ReactiveInputPortApplyPatchById");

    /** The guard turning an empty reactive read into a not-found error. */
    static final ClassName REACTIVE_NOT_FOUND_GUARD = ClassName.get(SERVICE_PACKAGE, "ReactiveNotFoundGuard");

    /** The reactive save service interface. */
    static final ClassName REACTIVE_SERVICE_SAVE = ClassName.get(SERVICE_PACKAGE, "ReactiveServiceSave");

    /** The reactive find-by-business-key service interface. */
    static final ClassName REACTIVE_SERVICE_FIND_BY_BUSINESS_KEY
        = ClassName.get(SERVICE_PACKAGE, "ReactiveServiceFindByBusinessKey");

    /** The reactive find-by-business-key service interface of an owned entity. */
    static final ClassName REACTIVE_SERVICE_FIND_BY_BUSINESS_KEY_OWNED
        = ClassName.get(SERVICE_PACKAGE, "ReactiveServiceFindByBusinessKeyOwned");

    /** The reactive find-by-id service interface. */
    static final ClassName REACTIVE_SERVICE_FIND_BY_ID = ClassName.get(SERVICE_PACKAGE, "ReactiveServiceFindById");

    /** Resolves the caller's row scope inside the request's own Reactor chain. */
    static final ClassName OWNERSHIP_SCOPE_SOURCE = ClassName.get(SECURITY_REACTIVE_PACKAGE, "ReactiveScopeResolver");

    /** The declared ownership policies, keyed by entity name. */
    static final ClassName OWNERSHIP_REGISTRY = ClassName.get(SECURITY_CONTRACT_PACKAGE, "OwnershipRegistry");

    /** What an entity declared about who owns its rows. */
    static final ClassName OWNERSHIP_POLICY = ClassName.get(SECURITY_CONTRACT_PACKAGE, "OwnershipPolicy");

    /** The resolved rows a caller may reach, passed to the port as data. */
    static final ClassName OWNERSHIP_SCOPE = ClassName.get(SECURITY_CONTRACT_PACKAGE, "OwnershipScope");

    /** The owned find-all service interface, whose port takes the caller's scope. */
    static final ClassName REACTIVE_SERVICE_FIND_ALL_OWNED
        = ClassName.get(SERVICE_PACKAGE, "ReactiveServiceFindAllOwned");

    /** The owned count service interface. */
    static final ClassName REACTIVE_SERVICE_COUNT_OWNED = ClassName.get(SERVICE_PACKAGE, "ReactiveServiceCountOwned");

    /** The owned aggregate service interface. */
    static final ClassName REACTIVE_SERVICE_AGGREGATE_OWNED
        = ClassName.get(SERVICE_PACKAGE, "ReactiveServiceAggregateOwned");

    /** The owned find-by-id service interface. */
    static final ClassName REACTIVE_SERVICE_FIND_BY_ID_OWNED
        = ClassName.get(SERVICE_PACKAGE, "ReactiveServiceFindByIdOwned");

    /** The owned by-id write service interface, carrying update, delete and exists together. */
    static final ClassName REACTIVE_SERVICE_WRITE_BY_ID_OWNED
        = ClassName.get(SERVICE_PACKAGE, "ReactiveServiceWriteByIdOwned");

    /** The HTTP cache policy a reactive controller applies to its read replies. */
    static final ClassName READ_CACHE_POLICY = ClassName.get(REST_PACKAGE, "ReadCachePolicy");

    /** The controller mixin resolving and publishing the caller's row scope. */
    static final ClassName REACTIVE_OWNED_CONTROLLER = ClassName.get(REST_PACKAGE, "ReactiveOwnedController");

    /** The claims an entity with an owner of its own decides every written row against. */
    static final ClassName REACTIVE_SERVICE_OWNER_CLAIMS = ClassName.get(SERVICE_PACKAGE, "ReactiveServiceOwnerClaims");

    /** The claims an entity owned through a parent decides every written row against. */
    static final ClassName REACTIVE_SERVICE_PARENT_CLAIMS
        = ClassName.get(SERVICE_PACKAGE, "ReactiveServiceParentClaims");

    /** The mixin that lets an owned service's unscoped operations honour a system actor. */
    static final ClassName REACTIVE_SERVICE_ACTING_SCOPE = ClassName.get(SERVICE_PACKAGE, "ReactiveServiceActingScope");

    /** The scope-taking create service, which decides the owner rather than accepting one. */
    static final ClassName REACTIVE_SERVICE_SAVE_OWNED = ClassName.get(SERVICE_PACKAGE, "ReactiveServiceSaveOwned");

    /** The scope-taking create endpoint, which passes the scope the unowned one discarded. */
    static final ClassName REACTIVE_CONTROLLER_SAVE_OWNED = ClassName.get(REST_PACKAGE, "ReactiveControllerSaveOwned");

    /** The owned patch service interface, narrowing both the load and the write. */
    static final ClassName REACTIVE_SERVICE_PATCH_BY_ID_OWNED
        = ClassName.get(SERVICE_PACKAGE, "ReactiveServicePatchByIdOwned");

    /** The neutral accessor naming the current subject. */
    static final ClassName SECURITY_CONTEXT_ACCESSOR
        = ClassName.get(SECURITY_CONTRACT_PACKAGE, "SecurityContextAccessor");

    /** The reactive exists-by-id service interface. */
    static final ClassName REACTIVE_SERVICE_EXISTS_BY_ID = ClassName.get(SERVICE_PACKAGE, "ReactiveServiceExistsById");

    /** The reactive update-by-id service interface. */
    static final ClassName REACTIVE_SERVICE_UPDATE_BY_ID = ClassName.get(SERVICE_PACKAGE, "ReactiveServiceUpdateById");

    /** The reactive compare-and-set service interface. */
    static final ClassName REACTIVE_SERVICE_UPDATE_BY_ID_IF
        = ClassName.get(SERVICE_PACKAGE, "ReactiveServiceUpdateByIdIf");

    /** The owned compare-and-set service interface, narrowed to the caller's scope. */
    static final ClassName REACTIVE_SERVICE_UPDATE_BY_ID_IF_OWNED
        = ClassName.get(SERVICE_PACKAGE, "ReactiveServiceUpdateByIdIfOwned");

    /** The reactive delete-by-id service interface. */
    static final ClassName REACTIVE_SERVICE_DELETE_BY_ID = ClassName.get(SERVICE_PACKAGE, "ReactiveServiceDeleteById");

    /** The reactive restore-by-id service interface. */
    static final ClassName REACTIVE_SERVICE_RESTORE_BY_ID
        = ClassName.get(SERVICE_PACKAGE, "ReactiveServiceRestoreById");

    /** The reactive service interface streaming the soft-deleted rows. */
    static final ClassName REACTIVE_SERVICE_FIND_ALL_DELETED
        = ClassName.get(SERVICE_PACKAGE, "ReactiveServiceFindAllDeleted");

    /** The reactive restore-by-id service interface of an owned entity, narrowed to the caller's scope. */
    static final ClassName REACTIVE_SERVICE_RESTORE_BY_ID_OWNED
        = ClassName.get(SERVICE_PACKAGE, "ReactiveServiceRestoreByIdOwned");

    /** The reactive service interface of an owned entity streaming the caller's soft-deleted rows. */
    static final ClassName REACTIVE_SERVICE_FIND_ALL_DELETED_OWNED
        = ClassName.get(SERVICE_PACKAGE, "ReactiveServiceFindAllDeletedOwned");

    /** The reactive filtered find-all service interface. */
    static final ClassName REACTIVE_SERVICE_FIND_ALL_FILTERED
        = ClassName.get(SERVICE_PACKAGE, "ReactiveServiceFindAllFiltered");

    /** The reactive filtered-count service interface. */
    static final ClassName REACTIVE_SERVICE_COUNT_FILTERED
        = ClassName.get(SERVICE_PACKAGE, "ReactiveServiceCountFiltered");

    /** The reactive aggregate service interface. */
    static final ClassName REACTIVE_SERVICE_AGGREGATE_FILTERED
        = ClassName.get(SERVICE_PACKAGE, "ReactiveServiceAggregateFiltered");

    /** The reactive page-assembling find-all service interface. */
    static final ClassName REACTIVE_SERVICE_FIND_ALL_PAGED
        = ClassName.get(SERVICE_PACKAGE, "ReactiveServiceFindAllPaged");

    /** The reactive patch-by-id service interface. */
    static final ClassName REACTIVE_SERVICE_PATCH_BY_ID = ClassName.get(SERVICE_PACKAGE, "ReactiveServicePatchById");

    /** The reactive save controller interface. */
    static final ClassName REACTIVE_CONTROLLER_SAVE = ClassName.get(REST_PACKAGE, "ReactiveControllerSave");

    /** The reactive bulk-create controller interface. */
    static final ClassName REACTIVE_CONTROLLER_SAVE_ALL = ClassName.get(BULK_PACKAGE, "ReactiveControllerSaveAll");

    /** The reactive bulk-create controller interface of an owned entity. */
    static final ClassName REACTIVE_CONTROLLER_SAVE_ALL_OWNED
        = ClassName.get(BULK_PACKAGE, "ReactiveControllerSaveAllOwned");

    /** The reactive bulk-create input port. */
    static final ClassName REACTIVE_INPUT_PORT_SAVE_ALL = ClassName.get(INPUT_PORT_PACKAGE, "ReactiveInputPortSaveAll");

    /** The reactive bulk-create input port of an owned entity. */
    static final ClassName REACTIVE_INPUT_PORT_SAVE_ALL_OWNED
        = ClassName.get(INPUT_PORT_PACKAGE, "ReactiveInputPortSaveAllOwned");

    /** The reactive bulk-create service interface. */
    static final ClassName REACTIVE_SERVICE_SAVE_ALL = ClassName.get(SERVICE_PACKAGE, "ReactiveServiceSaveAll");

    /** The reactive bulk-create service interface of an owned entity. */
    static final ClassName REACTIVE_SERVICE_SAVE_ALL_OWNED
        = ClassName.get(SERVICE_PACKAGE, "ReactiveServiceSaveAllOwned");

    /** The reactive bulk-replace controller interface. */
    static final ClassName REACTIVE_CONTROLLER_UPDATE_ALL = ClassName.get(BULK_PACKAGE, "ReactiveControllerUpdateAll");

    /** The reactive bulk-patch controller interface. */
    static final ClassName REACTIVE_CONTROLLER_PATCH_ALL = ClassName.get(BULK_PACKAGE, "ReactiveControllerPatchAll");

    /** The reactive bulk-delete controller interface. */
    static final ClassName REACTIVE_CONTROLLER_DELETE_ALL_BY_ID
        = ClassName.get(BULK_PACKAGE, "ReactiveControllerDeleteAllById");

    /** The reactive bulk-replace input port. */
    static final ClassName REACTIVE_INPUT_PORT_UPDATE_ALL
        = ClassName.get(INPUT_PORT_PACKAGE, "ReactiveInputPortUpdateAll");

    /** The reactive bulk-patch input port. */
    static final ClassName REACTIVE_INPUT_PORT_PATCH_ALL
        = ClassName.get(INPUT_PORT_PACKAGE, "ReactiveInputPortPatchAll");

    /** The reactive bulk-delete input port. */
    static final ClassName REACTIVE_INPUT_PORT_DELETE_ALL_BY_ID
        = ClassName.get(INPUT_PORT_PACKAGE, "ReactiveInputPortDeleteAllById");

    /** The reactive bulk-replace service interface. */
    static final ClassName REACTIVE_SERVICE_UPDATE_ALL = ClassName.get(SERVICE_PACKAGE, "ReactiveServiceUpdateAll");

    /** The reactive bulk-replace service interface of an owned entity. */
    static final ClassName REACTIVE_SERVICE_UPDATE_ALL_OWNED
        = ClassName.get(SERVICE_PACKAGE, "ReactiveServiceUpdateAllOwned");

    /** The reactive bulk-patch service interface. */
    static final ClassName REACTIVE_SERVICE_PATCH_ALL = ClassName.get(SERVICE_PACKAGE, "ReactiveServicePatchAll");

    /** The reactive bulk-patch service interface of an owned entity. */
    static final ClassName REACTIVE_SERVICE_PATCH_ALL_OWNED
        = ClassName.get(SERVICE_PACKAGE, "ReactiveServicePatchAllOwned");

    /** The reactive bulk-delete service interface. */
    static final ClassName REACTIVE_SERVICE_DELETE_ALL_BY_ID
        = ClassName.get(SERVICE_PACKAGE, "ReactiveServiceDeleteAllById");

    /** The reactive bulk-delete service interface of an owned entity. */
    static final ClassName REACTIVE_SERVICE_DELETE_ALL_BY_ID_OWNED
        = ClassName.get(SERVICE_PACKAGE, "ReactiveServiceDeleteAllByIdOwned");

    /** The reactive predicate-driven replace controller interface. */
    static final ClassName REACTIVE_CONTROLLER_UPDATE_FILTERED
        = ClassName.get(BULK_PACKAGE, "ReactiveControllerUpdateFiltered");

    /** The reactive predicate-driven patch controller interface. */
    static final ClassName REACTIVE_CONTROLLER_PATCH_FILTERED
        = ClassName.get(BULK_PACKAGE, "ReactiveControllerPatchFiltered");

    /** The reactive predicate-driven delete controller interface. */
    static final ClassName REACTIVE_CONTROLLER_DELETE_FILTERED
        = ClassName.get(BULK_PACKAGE, "ReactiveControllerDeleteFiltered");

    /** The reactive predicate-driven replace input port. */
    static final ClassName REACTIVE_INPUT_PORT_UPDATE_FILTERED
        = ClassName.get(INPUT_PORT_PACKAGE, "ReactiveInputPortUpdateFiltered");

    /** The reactive predicate-driven patch input port. */
    static final ClassName REACTIVE_INPUT_PORT_PATCH_FILTERED
        = ClassName.get(INPUT_PORT_PACKAGE, "ReactiveInputPortPatchFiltered");

    /** The reactive predicate-driven delete input port. */
    static final ClassName REACTIVE_INPUT_PORT_DELETE_FILTERED
        = ClassName.get(INPUT_PORT_PACKAGE, "ReactiveInputPortDeleteFiltered");

    /** The reactive predicate-driven replace service interface. */
    static final ClassName REACTIVE_SERVICE_UPDATE_FILTERED
        = ClassName.get(SERVICE_PACKAGE, "ReactiveServiceUpdateFiltered");

    /** The reactive predicate-driven replace service interface of an owned entity. */
    static final ClassName REACTIVE_SERVICE_UPDATE_FILTERED_OWNED
        = ClassName.get(SERVICE_PACKAGE, "ReactiveServiceUpdateFilteredOwned");

    /** The reactive predicate-driven patch service interface. */
    static final ClassName REACTIVE_SERVICE_PATCH_FILTERED
        = ClassName.get(SERVICE_PACKAGE, "ReactiveServicePatchFiltered");

    /** The reactive predicate-driven patch service interface of an owned entity. */
    static final ClassName REACTIVE_SERVICE_PATCH_FILTERED_OWNED
        = ClassName.get(SERVICE_PACKAGE, "ReactiveServicePatchFilteredOwned");

    /** The reactive predicate-driven delete service interface. */
    static final ClassName REACTIVE_SERVICE_DELETE_FILTERED
        = ClassName.get(SERVICE_PACKAGE, "ReactiveServiceDeleteFiltered");

    /** The reactive predicate-driven delete service interface of an owned entity. */
    static final ClassName REACTIVE_SERVICE_DELETE_FILTERED_OWNED
        = ClassName.get(SERVICE_PACKAGE, "ReactiveServiceDeleteFilteredOwned");

    /** The reactive find-by-business-key controller interface of a one-property key. */
    static final ClassName REACTIVE_CONTROLLER_FIND_BY_BUSINESS_KEY
        = ClassName.get(REST_PACKAGE, "ReactiveControllerFindByBusinessKey");

    /** The reactive find-by-business-key reply, which a compound key's own route answers through. */
    static final ClassName REACTIVE_CONTROLLER_FIND_BY_BUSINESS_KEY_REPLY
        = ClassName.get(REST_PACKAGE, "ReactiveControllerFindByBusinessKeyReply");

    /** The reactive find-by-id controller interface. */
    static final ClassName REACTIVE_CONTROLLER_FIND_BY_ID = ClassName.get(REST_PACKAGE, "ReactiveControllerFindById");

    /** The reactive exists-by-id controller interface. */
    static final ClassName REACTIVE_CONTROLLER_EXISTS_BY_ID
        = ClassName.get(REST_PACKAGE, "ReactiveControllerExistsById");

    /** The reactive update-by-id controller interface. */
    static final ClassName REACTIVE_CONTROLLER_UPDATE_BY_ID
        = ClassName.get(REST_PACKAGE, "ReactiveControllerUpdateById");

    /** The reactive delete-by-id controller interface. */
    static final ClassName REACTIVE_CONTROLLER_DELETE_BY_ID
        = ClassName.get(REST_PACKAGE, "ReactiveControllerDeleteById");

    /** The reactive restore-by-id controller interface. */
    static final ClassName REACTIVE_CONTROLLER_RESTORE_BY_ID
        = ClassName.get(REST_PACKAGE, "ReactiveControllerRestoreById");

    /** The reactive controller interface listing the soft-deleted rows. */
    static final ClassName REACTIVE_CONTROLLER_FIND_ALL_DELETED
        = ClassName.get(REST_PACKAGE, "ReactiveControllerFindAllDeleted");

    /** The reactive find-all controller interface. */
    static final ClassName REACTIVE_CONTROLLER_FIND_ALL = ClassName.get(REST_PACKAGE, "ReactiveControllerFindAll");

    /** The reactive filtered-count controller interface. */
    static final ClassName REACTIVE_CONTROLLER_COUNT_FILTERED
        = ClassName.get(REST_PACKAGE, "ReactiveControllerCountFiltered");

    /** The reactive aggregate controller interface. */
    static final ClassName REACTIVE_CONTROLLER_AGGREGATE_FILTERED
        = ClassName.get(REST_PACKAGE, "ReactiveControllerAggregateFiltered");

    /** The reactive filtered paged controller, binding a typed filter record. */
    static final ClassName REACTIVE_CONTROLLER_FIND_ALL_FILTERED
        = ClassName.get(REST_PACKAGE, "ReactiveControllerFindAllFiltered");

    /** The reactive page-envelope find-all controller interface. */
    static final ClassName REACTIVE_CONTROLLER_FIND_ALL_PAGED
        = ClassName.get(REST_PACKAGE, "ReactiveControllerFindAllPaged");

    /** The reactive patch-by-id controller interface. */
    static final ClassName REACTIVE_CONTROLLER_PATCH_BY_ID = ClassName.get(REST_PACKAGE, "ReactiveControllerPatchById");

    private ReactiveStackClassNames() {

        // Not instantiable
    }
}
