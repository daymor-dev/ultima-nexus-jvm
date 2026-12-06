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

package dev.daymor.ultimanexus.jvm.processor.common.adapter;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.BulkDeliverySemantic;
import dev.daymor.ultimanexus.jvm.annotation.CrudOperation;
import dev.daymor.ultimanexus.jvm.annotation.GraphQlOperation;
import dev.daymor.ultimanexus.jvm.annotation.GrpcOperation;

/**
 * The set of input and output adapters chosen for an entity's
 * generated stack.
 *
 * <p>
 * An entity's use-case core is transport- and storage-neutral; the
 * {@code AdapterPlan} records which driving (input) adapters carry the
 * use cases and which driven (output) adapters fulfil the core's
 * ports. The generator consults it to decide what to emit: the core
 * (entity, service, ports) is always emitted, while the REST
 * controller is emitted only when {@link InputAdapterKind#REST} is
 * present and the JPA persistence stack only when
 * {@link OutputAdapterKind#JPA} is present.
 * </p>
 *
 * <p>
 * When an entity names no adapter explicitly, {@link #DEFAULT}
 * applies — {@code REST} input and {@code JPA} output — so the common
 * single-annotation case keeps its full REST-over-JPA stack. The
 * resolution rule lives in {@link SourceAdapterPlanReader}.
 * </p>
 *
 * {@snippet :
 * AdapterPlan plan = SourceAdapterPlanReader.resolve(typeElement);
 *
 * if (plan.hasRestInput()) {
 *
 *     // emit the REST controller
 * }
 * }
 *
 * <p>
 * {@link #messagingOperations()} narrows which write operations the
 * messaging input adapter carries, mirroring {@code @ExposeMessaging}'s
 * {@code operations} member. An empty set (the default) carries every
 * write operation the core enables, so the messaging surface matches the
 * REST surface; a non-empty set carries only the named subset, letting a
 * core expose full CRUD over REST while accepting only, say, {@code SAVE}
 * over messaging. It scopes only the messaging adapter — the REST surface
 * and the core are unaffected.
 * </p>
 *
 * {@snippet :
 * AdapterPlan plan = SourceAdapterPlanReader.resolve(typeElement);
 *
 * if (plan.hasRestInput()) {
 *
 *     // emit the REST controller
 * }
 * }
 *
 * @param  inputs                the driving adapters, iteration-stable and unmodifiable.
 * @param  outputs               the driven adapters, iteration-stable and unmodifiable.
 * @param  messagingOperations   the write operations the messaging input adapter carries, or empty for all.
 * @param  bulkDelivery          how a body-driven bulk operation behaves
 *                               over messaging (dead-letter on failure, log,
 *                               or withheld).
 * @param  httpService           the logical HTTP service name from
 *                               {@code @CallHttp}, or {@code null} when the
 *                               HTTP output adapter is absent.
 * @param  httpPath              the HTTP request path from {@code @CallHttp},
 *                               empty when unset and {@code null} when the
 *                               HTTP output adapter is absent.
 * @param  aiDirective           the neutral reading of {@code @CallAi}, or
 *                               {@code null} when the AI output adapter is
 *                               absent.
 * @param  cliDirective          the neutral reading of {@code @ExposeCli}, or
 *                               {@code null} when the CLI input adapter is
 *                               absent.
 * @param  clientDirective       the neutral reading of {@code @GenerateClient},
 *                               or {@code null} when no typed client is
 *                               requested.
 * @param  frontendDirective     the neutral reading of {@code @GenerateFrontend},
 *                               or {@code null} when no frontend is requested.
 * @param  notificationDirective the neutral reading of
 *                               {@code @SendNotification}, or {@code null} when
 *                               no notification output is requested.
 * @param  graphQlDirective      the neutral reading of {@code @ExposeGraphQl},
 *                               or {@code null} when no GraphQL surface is
 *                               requested.
 * @param  grpcDirective         the neutral reading of {@code @ExposeGrpc},
 *                               or {@code null} when no gRPC surface is
 *                               requested.
 * @author                       Malcolm Rozé
 * @see                          SourceAdapterPlanReader
 * @see                          InputAdapterKind
 * @see                          OutputAdapterKind
 * @since                        0.9.0
 */
// A resolved-plan aggregate whose one query accessor per adapter surface legitimately exceeds the
// public-member ceiling — the same class of boundary carrier as EntityMetadata, suppressed identically.
@SuppressWarnings("PMD.ExcessivePublicCount")
public record AdapterPlan(
    Set<InputAdapterKind> inputs, Set<OutputAdapterKind> outputs, Set<CrudOperation> messagingOperations,
    BulkDeliverySemantic bulkDelivery, @Nullable String httpService, @Nullable String httpPath,
    @Nullable AiDirective aiDirective, @Nullable CliDirective cliDirective, @Nullable ClientDirective clientDirective,
    @Nullable FrontendDirective frontendDirective, @Nullable NotificationDirective notificationDirective,
    @Nullable GraphQlDirective graphQlDirective, @Nullable GrpcDirective grpcDirective) {

    /**
     * The applied default when an entity names no adapter: a REST
     * controller over a JPA persistence stack — the framework's
     * conventional CRUD shape.
     */
    public static final AdapterPlan DEFAULT
        = new AdapterPlan(EnumSet.of(InputAdapterKind.REST), EnumSet.of(OutputAdapterKind.JPA));

    /**
     * Convenience constructor carrying every messaging write operation —
     * equivalent to passing an empty {@link #messagingOperations()} set.
     *
     * @param inputs  the driving adapters.
     * @param outputs the driven adapters.
     */
    public AdapterPlan(final Set<InputAdapterKind> inputs, final Set<OutputAdapterKind> outputs) {

        this(inputs, outputs, EnumSet.noneOf(CrudOperation.class));
    }

    /**
     * Convenience constructor defaulting the bulk delivery semantic to
     * {@link BulkDeliverySemantic#ATOMIC} and naming no HTTP output.
     *
     * @param inputs              the driving adapters.
     * @param outputs             the driven adapters.
     * @param messagingOperations the messaging write-operation scope.
     */
    public AdapterPlan(
        final Set<InputAdapterKind> inputs, final Set<OutputAdapterKind> outputs,
        final Set<CrudOperation> messagingOperations) {

        this(inputs, outputs, messagingOperations, BulkDeliverySemantic.ATOMIC);
    }

    /**
     * Convenience constructor naming no HTTP output.
     *
     * @param inputs              the driving adapters.
     * @param outputs             the driven adapters.
     * @param messagingOperations the messaging write-operation scope.
     * @param bulkDelivery        the messaging bulk delivery semantic.
     */
    public AdapterPlan(
        final Set<InputAdapterKind> inputs, final Set<OutputAdapterKind> outputs,
        final Set<CrudOperation> messagingOperations, final BulkDeliverySemantic bulkDelivery) {

        this(inputs, outputs, messagingOperations, bulkDelivery, null, null, null);
    }

    /**
     * Convenience constructor naming no AI output.
     *
     * @param inputs              the driving adapters.
     * @param outputs             the driven adapters.
     * @param messagingOperations the messaging write-operation scope.
     * @param bulkDelivery        the messaging bulk delivery semantic.
     * @param httpService         the logical HTTP service name, or {@code null}.
     * @param httpPath            the HTTP request path, or {@code null}.
     */
    public AdapterPlan(
        final Set<InputAdapterKind> inputs, final Set<OutputAdapterKind> outputs,
        final Set<CrudOperation> messagingOperations, final BulkDeliverySemantic bulkDelivery,
        final @Nullable String httpService, final @Nullable String httpPath) {

        this(inputs, outputs, messagingOperations, bulkDelivery, httpService, httpPath, null);
    }

    /**
     * Convenience constructor naming no CLI input.
     *
     * @param inputs              the driving adapters.
     * @param outputs             the driven adapters.
     * @param messagingOperations the messaging write-operation scope.
     * @param bulkDelivery        the messaging bulk delivery semantic.
     * @param httpService         the logical HTTP service name, or {@code null}.
     * @param httpPath            the HTTP request path, or {@code null}.
     * @param aiDirective         the neutral {@code @CallAi} reading, or {@code null}.
     */
    public AdapterPlan(
        final Set<InputAdapterKind> inputs, final Set<OutputAdapterKind> outputs,
        final Set<CrudOperation> messagingOperations, final BulkDeliverySemantic bulkDelivery,
        final @Nullable String httpService, final @Nullable String httpPath, final @Nullable AiDirective aiDirective) {

        this(inputs, outputs, messagingOperations, bulkDelivery, httpService, httpPath, aiDirective, null, null);
    }

    /**
     * Convenience constructor naming no typed client.
     *
     * @param inputs              the driving adapters.
     * @param outputs             the driven adapters.
     * @param messagingOperations the messaging write-operation scope.
     * @param bulkDelivery        the messaging bulk delivery semantic.
     * @param httpService         the logical HTTP service name, or {@code null}.
     * @param httpPath            the HTTP request path, or {@code null}.
     * @param aiDirective         the neutral {@code @CallAi} reading, or {@code null}.
     * @param cliDirective        the neutral {@code @ExposeCli} reading, or {@code null}.
     */
    public AdapterPlan(
        final Set<InputAdapterKind> inputs, final Set<OutputAdapterKind> outputs,
        final Set<CrudOperation> messagingOperations, final BulkDeliverySemantic bulkDelivery,
        final @Nullable String httpService, final @Nullable String httpPath, final @Nullable AiDirective aiDirective,
        final @Nullable CliDirective cliDirective) {

        this(inputs, outputs, messagingOperations, bulkDelivery, httpService, httpPath, aiDirective, cliDirective, null,
            null);
    }

    /**
     * Convenience constructor naming no frontend.
     *
     * @param inputs              the driving adapters.
     * @param outputs             the driven adapters.
     * @param messagingOperations the messaging write-operation scope.
     * @param bulkDelivery        the messaging bulk delivery semantic.
     * @param httpService         the logical HTTP service name, or {@code null}.
     * @param httpPath            the HTTP request path, or {@code null}.
     * @param aiDirective         the neutral {@code @CallAi} reading, or {@code null}.
     * @param cliDirective        the neutral {@code @ExposeCli} reading, or {@code null}.
     * @param clientDirective     the neutral {@code @GenerateClient} reading, or {@code null}.
     */
    public AdapterPlan(
        final Set<InputAdapterKind> inputs, final Set<OutputAdapterKind> outputs,
        final Set<CrudOperation> messagingOperations, final BulkDeliverySemantic bulkDelivery,
        final @Nullable String httpService, final @Nullable String httpPath, final @Nullable AiDirective aiDirective,
        final @Nullable CliDirective cliDirective, final @Nullable ClientDirective clientDirective) {

        this(inputs, outputs, messagingOperations, bulkDelivery, httpService, httpPath, aiDirective, cliDirective,
            clientDirective, null);
    }

    /**
     * Convenience constructor naming no notification output.
     *
     * @param inputs              the driving adapters.
     * @param outputs             the driven adapters.
     * @param messagingOperations the messaging write-operation scope.
     * @param bulkDelivery        the messaging bulk delivery semantic.
     * @param httpService         the logical HTTP service name, or {@code null}.
     * @param httpPath            the HTTP request path, or {@code null}.
     * @param aiDirective         the neutral {@code @CallAi} reading, or {@code null}.
     * @param cliDirective        the neutral {@code @ExposeCli} reading, or {@code null}.
     * @param clientDirective     the neutral {@code @GenerateClient} reading, or {@code null}.
     * @param frontendDirective   the neutral {@code @GenerateFrontend} reading, or {@code null}.
     */
    @SuppressWarnings("PMD.ExcessiveParameterList")
    public AdapterPlan(
        final Set<InputAdapterKind> inputs, final Set<OutputAdapterKind> outputs,
        final Set<CrudOperation> messagingOperations, final BulkDeliverySemantic bulkDelivery,
        final @Nullable String httpService, final @Nullable String httpPath, final @Nullable AiDirective aiDirective,
        final @Nullable CliDirective cliDirective, final @Nullable ClientDirective clientDirective,
        final @Nullable FrontendDirective frontendDirective) {

        this(inputs, outputs, messagingOperations, bulkDelivery, httpService, httpPath, aiDirective, cliDirective,
            clientDirective, frontendDirective, null);
    }

    /**
     * Convenience constructor naming no GraphQL surface.
     *
     * @param inputs                the driving adapters.
     * @param outputs               the driven adapters.
     * @param messagingOperations   the messaging write-operation scope.
     * @param bulkDelivery          the messaging bulk delivery semantic.
     * @param httpService           the logical HTTP service name, or {@code null}.
     * @param httpPath              the HTTP request path, or {@code null}.
     * @param aiDirective           the neutral {@code @CallAi} reading, or {@code null}.
     * @param cliDirective          the neutral {@code @ExposeCli} reading, or {@code null}.
     * @param clientDirective       the neutral {@code @GenerateClient} reading, or {@code null}.
     * @param frontendDirective     the neutral {@code @GenerateFrontend} reading, or {@code null}.
     * @param notificationDirective the neutral {@code @SendNotification} reading, or {@code null}.
     */
    @SuppressWarnings("PMD.ExcessiveParameterList")
    public AdapterPlan(
        final Set<InputAdapterKind> inputs, final Set<OutputAdapterKind> outputs,
        final Set<CrudOperation> messagingOperations, final BulkDeliverySemantic bulkDelivery,
        final @Nullable String httpService, final @Nullable String httpPath, final @Nullable AiDirective aiDirective,
        final @Nullable CliDirective cliDirective, final @Nullable ClientDirective clientDirective,
        final @Nullable FrontendDirective frontendDirective,
        final @Nullable NotificationDirective notificationDirective) {

        this(inputs, outputs, messagingOperations, bulkDelivery, httpService, httpPath, aiDirective, cliDirective,
            clientDirective, frontendDirective, notificationDirective, null);
    }

    /**
     * Convenience constructor naming no gRPC surface.
     *
     * @param inputs                the driving adapters.
     * @param outputs               the driven adapters.
     * @param messagingOperations   the messaging write-operation scope.
     * @param bulkDelivery          the messaging bulk delivery semantic.
     * @param httpService           the logical HTTP service name, or {@code null}.
     * @param httpPath              the HTTP request path, or {@code null}.
     * @param aiDirective           the neutral {@code @CallAi} reading, or {@code null}.
     * @param cliDirective          the neutral {@code @ExposeCli} reading, or {@code null}.
     * @param clientDirective       the neutral {@code @GenerateClient} reading, or {@code null}.
     * @param frontendDirective     the neutral {@code @GenerateFrontend} reading, or {@code null}.
     * @param notificationDirective the neutral {@code @SendNotification} reading, or {@code null}.
     * @param graphQlDirective      the neutral {@code @ExposeGraphQl} reading, or {@code null}.
     */
    @SuppressWarnings("PMD.ExcessiveParameterList")
    public AdapterPlan(
        final Set<InputAdapterKind> inputs, final Set<OutputAdapterKind> outputs,
        final Set<CrudOperation> messagingOperations, final BulkDeliverySemantic bulkDelivery,
        final @Nullable String httpService, final @Nullable String httpPath, final @Nullable AiDirective aiDirective,
        final @Nullable CliDirective cliDirective, final @Nullable ClientDirective clientDirective,
        final @Nullable FrontendDirective frontendDirective,
        final @Nullable NotificationDirective notificationDirective,
        final @Nullable GraphQlDirective graphQlDirective) {

        this(inputs, outputs, messagingOperations, bulkDelivery, httpService, httpPath, aiDirective, cliDirective,
            clientDirective, frontendDirective, notificationDirective, graphQlDirective, null);
    }

    /**
     * Canonical constructor copying each set into an iteration-stable,
     * unmodifiable {@link EnumSet}.
     *
     * @param inputs                the driving adapters.
     * @param outputs               the driven adapters.
     * @param messagingOperations   the messaging write-operation scope.
     * @param bulkDelivery          the messaging bulk delivery semantic.
     * @param httpService           the logical HTTP service name, or {@code null}.
     * @param httpPath              the HTTP request path, or {@code null}.
     * @param aiDirective           the neutral {@code @CallAi} reading, or {@code null}.
     * @param cliDirective          the neutral {@code @ExposeCli} reading, or {@code null}.
     * @param clientDirective       the neutral {@code @GenerateClient} reading, or {@code null}.
     * @param frontendDirective     the neutral {@code @GenerateFrontend} reading, or {@code null}.
     * @param notificationDirective the neutral {@code @SendNotification} reading, or {@code null}.
     * @param graphQlDirective      the neutral {@code @ExposeGraphQl} reading, or {@code null}.
     * @param grpcDirective         the neutral {@code @ExposeGrpc} reading, or {@code null}.
     */
    public AdapterPlan {

        inputs = unmodifiableCopy(inputs, InputAdapterKind.class);
        outputs = unmodifiableCopy(outputs, OutputAdapterKind.class);
        messagingOperations = unmodifiableCopy(messagingOperations, CrudOperation.class);
        Objects.requireNonNull(bulkDelivery, "bulkDelivery");
    }

    private static <E extends Enum<E>> Set<E> unmodifiableCopy(final Set<E> source, final Class<E> type) {

        if (source.isEmpty()) {

            return Collections.unmodifiableSet(EnumSet.noneOf(type));
        }
        return Collections.unmodifiableSet(EnumSet.copyOf(source));
    }

    /**
     * Returns the driving (input) adapters as an unmodifiable,
     * iteration-stable view that never exposes the stored set.
     *
     * @return the input adapters.
     */
    @Override
    public Set<InputAdapterKind> inputs() {

        if (inputs.isEmpty()) {

            return Set.of();
        }
        return Collections.unmodifiableSet(EnumSet.copyOf(inputs));
    }

    /**
     * Returns the driven (output) adapters as an unmodifiable,
     * iteration-stable view that never exposes the stored set.
     *
     * @return the output adapters.
     */
    @Override
    public Set<OutputAdapterKind> outputs() {

        if (outputs.isEmpty()) {

            return Set.of();
        }
        return Collections.unmodifiableSet(EnumSet.copyOf(outputs));
    }

    /**
     * Returns the messaging write-operation scope as an unmodifiable,
     * iteration-stable view that never exposes the stored set.
     *
     * @return the messaging write operations, or empty for all.
     */
    @Override
    public Set<CrudOperation> messagingOperations() {

        if (messagingOperations.isEmpty()) {

            return Set.of();
        }
        return Collections.unmodifiableSet(EnumSet.copyOf(messagingOperations));
    }

    /**
     * Returns whether the messaging input adapter carries the given write
     * operation, honouring the {@link #messagingOperations()} scope.
     *
     * <p>
     * An empty scope (the default) carries every operation, so this
     * returns {@code true} for any operation; a non-empty scope carries
     * only the operations it names.
     * </p>
     *
     * @param  operation the write operation to test.
     * @return           {@code true} when the messaging adapter carries
     *                   the operation.
     */
    public boolean carriesMessagingOperation(final CrudOperation operation) {

        return messagingOperations.isEmpty() || messagingOperations.contains(operation);
    }

    /**
     * Returns whether a REST controller should be generated.
     *
     * @return {@code true} when the REST input adapter is present.
     */
    public boolean hasRestInput() {

        return inputs.contains(InputAdapterKind.REST);
    }

    /**
     * Returns whether the JPA persistence stack should be generated.
     *
     * @return {@code true} when the JPA output adapter is present.
     */
    public boolean hasJpaOutput() {

        return outputs.contains(OutputAdapterKind.JPA);
    }

    /**
     * Returns whether the jOOQ persistence adapter should be generated.
     *
     * @return {@code true} when the jOOQ output adapter is present.
     */
    public boolean hasJooqOutput() {

        return outputs.contains(OutputAdapterKind.JOOQ);
    }

    /**
     * Returns whether the Spring Data JDBC persistence adapter should be
     * generated.
     *
     * @return {@code true} when the JDBC output adapter is present.
     */
    public boolean hasJdbcOutput() {

        return outputs.contains(OutputAdapterKind.JDBC);
    }

    /**
     * Returns whether a message-driven input listener should be
     * generated.
     *
     * @return {@code true} when the messaging input adapter is present.
     */
    public boolean hasMessagingInput() {

        return inputs.contains(InputAdapterKind.MESSAGING);
    }

    /**
     * Returns whether a command-line input adapter should be generated.
     *
     * @return {@code true} when the CLI input adapter is present.
     */
    public boolean hasCliInput() {

        return inputs.contains(InputAdapterKind.CLI);
    }

    /**
     * Returns whether a live change-feed (stream) endpoint should be
     * generated.
     *
     * @return {@code true} when the stream input adapter is present.
     */
    public boolean hasStreamInput() {

        return inputs.contains(InputAdapterKind.STREAM);
    }

    /**
     * Returns whether a GraphQL surface should be generated.
     *
     * @return {@code true} when the GraphQL input adapter is present.
     */
    public boolean hasGraphQlInput() {

        return inputs.contains(InputAdapterKind.GRAPHQL);
    }

    /**
     * Returns whether the GraphQL surface publishes the given operation,
     * honouring the {@link GraphQlDirective#operations()} scope.
     *
     * <p>
     * An absent GraphQL surface publishes no operation; a present one
     * with an empty scope (the default) publishes every operation.
     * </p>
     *
     * @param  operation the operation to test.
     * @return           {@code true} when the surface publishes it.
     */
    public boolean carriesGraphQlOperation(final GraphQlOperation operation) {

        return graphQlDirective != null && graphQlDirective.carriesOperation(operation);
    }

    /**
     * Returns whether a gRPC surface should be generated.
     *
     * @return {@code true} when the gRPC input adapter is present.
     */
    public boolean hasGrpcInput() {

        return inputs.contains(InputAdapterKind.GRPC);
    }

    /**
     * Returns whether the gRPC surface publishes the given operation,
     * honouring the {@link GrpcDirective#operations()} scope.
     *
     * <p>
     * An absent gRPC surface publishes no operation; a present one with an
     * empty scope (the default) publishes every operation.
     * </p>
     *
     * @param  operation the operation to test.
     * @return           {@code true} when the surface publishes it.
     */
    public boolean carriesGrpcOperation(final GrpcOperation operation) {

        return grpcDirective != null && grpcDirective.carriesOperation(operation);
    }

    /**
     * Returns whether a typed client should be generated for the entity.
     *
     * @return {@code true} when {@code @GenerateClient} is present.
     */
    public boolean hasClient() {

        return clientDirective != null;
    }

    /**
     * Returns whether a frontend should be generated for the entity.
     *
     * @return {@code true} when {@code @GenerateFrontend} is present.
     */
    public boolean hasFrontend() {

        return frontendDirective != null;
    }

    /**
     * Returns whether the CLI input adapter carries the given write
     * operation, honouring the {@link CliDirective#operations()} scope.
     *
     * <p>
     * An absent CLI adapter carries no operation; a present one with an
     * empty scope (the default) carries every operation; a non-empty scope
     * carries only the operations it names.
     * </p>
     *
     * @param  operation the write operation to test.
     * @return           {@code true} when the CLI adapter carries the
     *                   operation.
     */
    public boolean carriesCliOperation(final CrudOperation operation) {

        return cliDirective != null && cliDirective.carriesOperation(operation);
    }

    /**
     * Returns whether any input adapter drives the use cases.
     *
     * <p>
     * The transport-neutral use-case stack (services, ports, business
     * actions) is worth generating as soon as <em>some</em> input adapter
     * can drive it — REST, messaging, or the command line. Transport-specific
     * layers (the REST controller and its input adapter, the messaging
     * consumers, the CLI commands) remain gated on their own adapter.
     * </p>
     *
     * @return {@code true} when a REST, messaging, CLI, GraphQL, or gRPC
     *         input adapter is present, in either its blocking or reactive
     *         form.
     */
    public boolean hasAnyInput() {

        return hasRestInput()
            || hasMessagingInput()
            || hasReactiveRestInput()
            || hasReactiveMessagingInput()
            || hasCliInput()
            || hasGraphQlInput()
            || hasGrpcInput();
    }

    /**
     * Returns whether a message-producer output adapter should be
     * generated.
     *
     * @return {@code true} when the messaging output adapter is present.
     */
    public boolean hasMessagingOutput() {

        return outputs.contains(OutputAdapterKind.MESSAGING);
    }

    /**
     * Returns whether an HTTP-client output adapter should be generated.
     *
     * @return {@code true} when the HTTP output adapter is present.
     */
    public boolean hasHttpOutput() {

        return outputs.contains(OutputAdapterKind.HTTP);
    }

    /**
     * Returns whether an AI output adapter is present.
     *
     * @return {@code true} when the AI output adapter is present.
     */
    public boolean hasAiOutput() {

        return outputs.contains(OutputAdapterKind.AI);
    }

    /**
     * Returns whether a notification output adapter is present.
     *
     * @return {@code true} when the notification output adapter is
     *         present.
     */
    public boolean hasNotificationOutput() {

        return outputs.contains(OutputAdapterKind.NOTIFICATION);
    }

    /**
     * Returns whether the notification adapter runs as a store-keeping
     * side effect — present together with a relational store, so the
     * entity persists and the send fires after the write commits.
     *
     * @return {@code true} when the notification adapter co-exists with a
     *         relational store.
     */
    public boolean hasStoreKeepingNotification() {

        return hasNotificationOutput() && hasRelationalStore();
    }

    /**
     * Returns whether the notification adapter is the entity's only
     * output — present with no relational store, so the write surface is
     * the send and nothing is persisted.
     *
     * @return {@code true} when the notification adapter is store-free.
     */
    public boolean hasStoreFreeNotification() {

        return hasNotificationOutput() && !hasRelationalStore();
    }

    /**
     * Returns whether the AI adapter runs as a store-keeping enrichment —
     * present together with a relational store, so the entity persists and
     * the model result is written on the persistence write path.
     *
     * @return {@code true} when the AI adapter co-exists with a relational
     *         store.
     */
    public boolean hasStoreKeepingAi() {

        return hasAiOutput() && hasRelationalStore();
    }

    /**
     * Returns whether the AI adapter is the entity's only output — present
     * with no relational store, so the write surface is the model call and
     * nothing is persisted.
     *
     * @return {@code true} when the AI adapter is store-free.
     */
    public boolean hasStoreFreeAi() {

        return hasAiOutput() && !hasRelationalStore();
    }

    /**
     * Returns whether a reactive WebFlux controller should be generated.
     *
     * @return {@code true} when the reactive REST input adapter is present.
     */
    public boolean hasReactiveRestInput() {

        return inputs.contains(InputAdapterKind.REACTIVE_REST);
    }

    /**
     * Returns whether a reactive message-driven input listener should be
     * generated.
     *
     * @return {@code true} when the reactive messaging input adapter is
     *         present.
     */
    public boolean hasReactiveMessagingInput() {

        return inputs.contains(InputAdapterKind.REACTIVE_MESSAGING);
    }

    /**
     * Returns whether the reactive R2DBC persistence adapter should be
     * generated.
     *
     * @return {@code true} when the R2DBC output adapter is present.
     */
    public boolean hasR2dbcOutput() {

        return outputs.contains(OutputAdapterKind.R2DBC);
    }

    /**
     * Returns whether a reactive HTTP-client output adapter should be
     * generated.
     *
     * @return {@code true} when the reactive HTTP output adapter is
     *         present.
     */
    public boolean hasReactiveHttpOutput() {

        return outputs.contains(OutputAdapterKind.HTTP_REACTIVE);
    }

    /**
     * Returns whether a reactive message-producer output adapter should be
     * generated.
     *
     * @return {@code true} when the reactive messaging output adapter is
     *         present.
     */
    public boolean hasReactiveMessagingOutput() {

        return outputs.contains(OutputAdapterKind.MESSAGING_REACTIVE);
    }

    /**
     * Returns whether any reactive adapter is present, meaning the
     * generated stack returns {@link java.util.concurrent.Flow.Publisher}
     * results and must stay off the blocking path.
     *
     * @return {@code true} when any reactive input or output adapter is
     *         present.
     */
    public boolean isReactive() {

        return hasReactiveRestInput()
            || hasReactiveMessagingInput()
            || hasR2dbcOutput()
            || hasReactiveHttpOutput()
            || hasReactiveMessagingOutput();
    }

    /**
     * Returns whether the generated entity type travels through every layer,
     * rather than the source record being the domain type.
     *
     * <p>
     * A reactive stack binds the generated entity end to end, and that entity is
     * always a bean whatever shape the source has. What decides it is the
     * reactive <em>store</em>, not the reactive controller: an entity that
     * persists over R2DBC and exposes no transport at all still carries the
     * entity through its service and ports. Reading it as the controller made a
     * transport-less reactive entity resolve to the source record while the
     * emitters kept generating the entity's accessors, producing generated code
     * that referenced methods the resolved type does not have.
     * </p>
     *
     * <p>
     * This is one fact, so it is answered in one place. The type resolver and
     * the accessor chooser both read it here rather than each deriving it, which
     * is what stops the two drifting apart as new adapters are added.
     * </p>
     *
     * {@snippet :
     *
     * if (plan.carriesGeneratedEntityEndToEnd()) {
     *
     *     // the generated entity is the domain type, and its accessors are bean-style
     * }
     * }
     *
     * @return {@code true} when the generated entity is the type every layer binds.
     */
    public boolean carriesGeneratedEntityEndToEnd() {

        return hasReactiveRestInput() || hasR2dbcOutput();
    }

    /**
     * Returns whether a test can only reach this entity's store through the application itself.
     *
     * <p>
     * A reactive entity persists over R2DBC, so there is no JPA entity manager to write through and
     * no blocking repository bean to autowire — a test seeds it by calling the application's own
     * {@code POST} and reading the created id back, or, for an entity that serves no create, by
     * inserting through the reactive entity template. That is a real row, unlike a store-free entity,
     * which persists nothing at all.
     * </p>
     *
     * {@snippet :
     *
     * if (plan.seededOverHttp()) {
     *
     *     // POST the entity and read its id back from the response
     * }
     * }
     *
     * @return {@code true} when the entity persists but only the application can write to its store.
     */
    public boolean seededOverHttp() {

        return hasR2dbcOutput();
    }

    /**
     * Returns whether the entity declares a driven side-effect — a messaging
     * producer, an HTTP client (blocking or reactive), an AI model, or a
     * notification send — without naming any qualifier about whether a store
     * is also present.
     *
     * @return {@code true} when any side-effect output adapter is present.
     */
    public boolean hasSideEffectOutput() {

        return hasMessagingOutput()
            || hasReactiveMessagingOutput()
            || hasHttpOutput()
            || hasReactiveHttpOutput()
            || hasAiOutput()
            || hasNotificationOutput();
    }

    /**
     * Returns whether the entity's only output is store-free — a messaging
     * producer, an HTTP client (blocking or reactive), an AI model, or a
     * notification send with no relational store — so the generated stack is
     * restricted to the write op-set (no read surface to persist).
     *
     * @return {@code true} when a side-effect output adapter is present and no
     *         relational store is.
     */
    public boolean hasStoreFreeOutput() {

        return hasSideEffectOutput() && !hasRelationalStore();
    }

    /**
     * Returns whether the entity keeps a relational store for its business
     * rules while a driven side-effect (AI, HTTP, messaging, or notification)
     * runs around the persisted write.
     *
     * <p>
     * In this store-keeping mode the relational store adapter is generated with
     * the full CRUD surface and the side-effect is woven into the service's
     * write overrides — the entity persists and the side-effect runs in the
     * same write transaction. This contrasts with {@link #hasStoreFreeOutput()},
     * where the side-effect <em>replaces</em> the store and the surface is
     * write-only.
     * </p>
     *
     * @return {@code true} when a relational store and a side-effect output
     *         adapter are both present.
     */
    public boolean hasStoreKeepingSideEffect() {

        return hasSideEffectOutput() && hasRelationalStore();
    }

    /**
     * Returns whether an HTTP-client call runs as a store-keeping side-effect —
     * present together with a relational store, so the entity persists and the
     * downstream call runs on the persistence write path.
     *
     * @return {@code true} when an HTTP output adapter co-exists with a
     *         relational store.
     */
    public boolean hasStoreKeepingHttp() {

        return hasHttpOutput() && hasRelationalStore();
    }

    /**
     * Returns whether a domain-event publish runs as a store-keeping
     * side-effect — a messaging producer present together with a relational
     * store, so the entity persists and the event is published on the
     * persistence write path.
     *
     * @return {@code true} when a messaging output adapter co-exists with a
     *         relational store.
     */
    public boolean hasStoreKeepingMessaging() {

        return hasMessagingOutput() && hasRelationalStore();
    }

    /**
     * Returns whether any blocking output adapter is present, which a
     * reactive input cannot drive without blocking the event loop.
     *
     * @return {@code true} when a blocking JPA, jOOQ, HTTP, or messaging
     *         output adapter is present.
     */
    public boolean hasBlockingOutput() {

        return hasJpaOutput() || hasJooqOutput() || hasJdbcOutput() || hasHttpOutput() || hasMessagingOutput();
    }

    /**
     * Returns whether this entity persists through a relational mapping that has no soft delete of its own, so
     * the framework maps the {@code deleted} flag column itself.
     *
     * <p>
     * Spring Data JDBC, Spring Data R2DBC and jOOQ offer no soft delete; the JPA adapter gets one from the
     * ORM. A store of the first kind needs the flag column in its table and a generated adapter that hides,
     * restores and lists rows through it.
     * </p>
     *
     * @return {@code true} when a JDBC, R2DBC or jOOQ output adapter is present.
     */
    public boolean hasFlagSoftDeleteStore() {

        return hasJdbcOutput() || hasR2dbcOutput() || hasJooqOutput();
    }

    /**
     * Returns whether this entity persists to a relational store, and
     * therefore has a table for which a database migration is generated.
     *
     * @return {@code true} when a relational output adapter (JPA, jOOQ, or
     *         R2DBC) is present.
     */
    public boolean hasRelationalStore() {

        return hasJpaOutput() || hasJooqOutput() || hasJdbcOutput() || hasR2dbcOutput();
    }
}
