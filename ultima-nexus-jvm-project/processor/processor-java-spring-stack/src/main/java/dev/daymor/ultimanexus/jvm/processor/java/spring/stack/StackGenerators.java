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

import java.util.List;
import java.util.Set;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.JavaFile;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.BulkOperation;
import dev.daymor.ultimanexus.jvm.annotation.PatchStrategy;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.QuerySurfaces;
import dev.daymor.ultimanexus.jvm.processor.common.action.ActionDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.ClientDirective;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendDirective;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.PersistPhase;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkConfig;
import dev.daymor.ultimanexus.jvm.processor.common.expiry.ChildlessConfig;
import dev.daymor.ultimanexus.jvm.processor.common.expiry.ExpiryConfig;
import dev.daymor.ultimanexus.jvm.processor.common.history.HistoryConfig;
import dev.daymor.ultimanexus.jvm.processor.common.projection.ProjectionConfig;
import dev.daymor.ultimanexus.jvm.processor.common.querying.BackendFilterShapes;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryConfig;
import dev.daymor.ultimanexus.jvm.processor.common.statemachine.TransitionDescriptor;
import dev.daymor.ultimanexus.jvm.processor.java.graphql.GraphQlInputClassGenerator;
import dev.daymor.ultimanexus.jvm.processor.java.grpc.GrpcServiceClassGenerator;
import dev.daymor.ultimanexus.jvm.processor.java.grpc.GrpcWireShape;
import dev.daymor.ultimanexus.jvm.processor.java.spring.ControllerClassGenerator;
import dev.daymor.ultimanexus.jvm.processor.java.spring.ControllerClassGenerator.OnTheFlyMode;
import dev.daymor.ultimanexus.jvm.processor.java.spring.InputAdapterClassGenerator;
import dev.daymor.ultimanexus.jvm.processor.java.spring.LinkBuilderGenerator;
import dev.daymor.ultimanexus.jvm.processor.java.spring.OutputPortClassGenerator;
import dev.daymor.ultimanexus.jvm.processor.java.spring.PersistenceAdapterClassGenerator;
import dev.daymor.ultimanexus.jvm.processor.java.spring.RepositoryClassGenerator;
import dev.daymor.ultimanexus.jvm.processor.java.spring.ServiceClassGenerator;
import dev.daymor.ultimanexus.jvm.processor.java.spring.action.ActionInputAdapterGenerator;
import dev.daymor.ultimanexus.jvm.processor.java.spring.action.ActionNaming;
import dev.daymor.ultimanexus.jvm.processor.java.spring.action.ActionUseCaseGenerator;
import dev.daymor.ultimanexus.jvm.processor.java.spring.file.DeleteFileCascade;
import dev.daymor.ultimanexus.jvm.processor.java.spring.schedule.ExpiryRegistrarGenerator;
import dev.daymor.ultimanexus.jvm.processor.java.spring.schedule.ScheduleRegistrarGenerator;
import dev.daymor.ultimanexus.jvm.processor.java.spring.statemachine.TransitionTableGenerator;
import dev.daymor.ultimanexus.jvm.processor.java.spring.statemachine.TransitionsControllerGenerator;
import dev.daymor.ultimanexus.jvm.processor.java.spring.statemachine.TypeTransitionUseCaseGenerator;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;

/**
 * Bundles the per-entity CRUD stack generators (repository,
 * output port, service, input adapter, controller) and, when
 * querying is enabled, the typed filter-request record + the
 * specifications utility + the custom-spec resolver bean, and
 * emits their Java files in canonical order.
 *
 * <p>
 * This record exists so {@link StackGenerationOrchestrator} stays
 * a thin composition point — adding, removing, or reordering a
 * stack generator touches exactly one file.
 * </p>
 *
 * {@snippet :
 *
 * final List<JavaFile> files = new ArrayList<>();
 *
 * new StackGenerators(metadata, processorName, QueryConfig.disabled(), BulkConfig.disabled(),
 *     EmissionOptions.disabled(), ProjectionConfig.disabled(), PersistPhase.FULL, Set.of(), "com.example.jooq",
 *     GrpcWireShape.entity(), null).appendTo(files);
 * }
 *
 * @param  metadata           the entity metadata shared by every generator
 * @param  processorName      the canonical processor name forwarded to each generator
 * @param  queryConfig        the resolved query configuration; when
 *                            {@link QueryConfig#enabled()} is {@code true}, the
 *                            typed-record + spec utility + resolver-bean trio is
 *                            appended.
 * @param  bulkConfig         the resolved bulk configuration; drives the bulk
 *                            and filtered-write superinterfaces added to the
 *                            generated stack.
 * @param  emissionOptions    the bundled emission options — patch-request
 *                            members (narrowing the generated
 *                            {@code {Entity}PatchApplier} {@code MERGE_DTO}
 *                            path), the application-wide OpenAPI security and
 *                            {@code @ApiInfo} declarations, and the resolved
 *                            {@code @Async} configuration driving the
 *                            {@code 202 Accepted} write-operation overrides.
 * @param  projectionConfig   the resolved projection configuration; when
 *                            {@link ProjectionConfig#enabled()} is {@code true},
 *                            the typed client emits a method per named projection.
 * @param  persistPhase       the build phase; in
 *                            {@link PersistPhase#MIGRATIONS} the jOOQ output
 *                            adapter is withheld so the compilation needs no
 *                            generated {@code Tables.*}, and in
 *                            {@link PersistPhase#FULL} (the default) it is
 *                            emitted. The phase affects only the jOOQ output
 *                            adapter; every other artefact is identical.
 * @param  readOnlyFieldNames the names of the entity's read-only fields
 *                            ({@code @DtoField(readOnly = true)}), excluded from the
 *                            generated frontend's editable form.
 * @param  jooqTablesPackage  the package holding the jOOQ code generator's
 *                            {@code Tables} class
 * @param  grpcWire           the request and response records a gRPC
 *                            service converts its messages through
 * @param  environment        the host compiler services the frontend reads the
 *                            related entities' filter surface through, or
 *                            {@code null} when unavailable
 * @author                    Malcolm Rozé
 * @since                     0.9.0
 */
@SuppressWarnings({
    "PMD.CyclomaticComplexity", "PMD.ExcessiveImports", "checkstyle:RecordComponentNumber", "checkstyle:MethodCount"
})
record StackGenerators(
    EntityMetadata metadata, String processorName, QueryConfig queryConfig, BulkConfig bulkConfig,
    EmissionOptions emissionOptions, ProjectionConfig projectionConfig, PersistPhase persistPhase,
    Set<String> readOnlyFieldNames, String jooqTablesPackage, GrpcWireShape grpcWire,
    @Nullable SourceEnvironment environment) {

    /**
     * Appends the stack files to {@code sink} in canonical order:
     * repository, output port, service, input adapter,
     * controller, and (when querying is enabled) the
     * specifications utility and the custom-spec resolver bean.
     *
     * <p>
     * The typed {@code {Entity}FilterRequest} record is emitted
     * separately by
     * {@link StackGenerationOrchestrator#writeRecordSources(javax.annotation.processing.Filer, QueryConfig)}
     * because JavaPoet 1.13 has no native record support and the
     * generator writes raw source directly via the annotation-
     * processing filer.
     * </p>
     *
     * @param sink the destination list of Java files
     */
    void appendTo(final List<JavaFile> sink) {

        final QueryConfig effectiveConfig = QuerySurfaces.effectiveConfig(metadata, queryConfig);
        final QuerySurfaces surfaces = QuerySurfaces.of(metadata, queryConfig);
        final boolean countEnabled = surfaces.counted();
        final boolean aggregateEnabled = effectiveConfig.aggregateEnabled() || metadata.operations().hasAggregate();
        final boolean filterChainEnabled = surfaces.filtered();
        final AdapterPlan adapterPlan = metadata.adapterPlan();

        final boolean cqrs = cqrsApplicable(effectiveConfig, adapterPlan);
        appendJpaPersistence(sink, adapterPlan, filterChainEnabled, countEnabled, aggregateEnabled, effectiveConfig,
            cqrs);
        appendOutputAdapter(sink, adapterPlan, filterChainEnabled, countEnabled, aggregateEnabled, cqrs);
        appendOwnerEraser(sink);
        appendService(sink, adapterPlan, filterChainEnabled, countEnabled, aggregateEnabled, cqrs);
        appendRestInput(sink, adapterPlan, filterChainEnabled, countEnabled, aggregateEnabled, effectiveConfig);
        appendActionStack(sink, adapterPlan);
        appendExpiryStack(sink, adapterPlan);
        appendStateMachineStack(sink, adapterPlan);
        appendMessagingInput(sink, adapterPlan);
        appendCliInput(sink, adapterPlan);
        appendStreamEndpoint(sink, adapterPlan);
        appendGraphQlEndpoint(sink, adapterPlan);
        appendGrpcEndpoint(sink, adapterPlan);
        appendHistory(sink, adapterPlan);
        appendClient(sink, adapterPlan, effectiveConfig);
        appendFrontend(sink, adapterPlan);
        final PolicyBindingEmitter policyBindings
            = new PolicyBindingEmitter(metadata, processorName, emissionOptions.policies());
        policyBindings.appendPersistencePolicyBinding(sink, adapterPlan, cqrsSplitOf(cqrs));
        policyBindings.appendResilienceBinding(sink);

        if (patchApplierNeeded()) {

            sink.add(
                new PatchApplierGenerator(metadata, processorName, emissionOptions.patchRequestMembers()).generate());

            if (metadata.patch().allowed().contains(PatchStrategy.MERGE_DTO)) {

                sink.add(new MergeDtoPatchParserBeanGenerator(metadata, processorName).generate());
            }
        }

        // The reactive (R2DBC) stack resolves filtering and projection through the R2DBC query
        // executor and the reactive ports, not through Spring Data JPA Specifications, so the
        // JPA-coupled auxiliary chain is withheld for it. The patch chain above is not JPA-coupled —
        // it is merge logic over the entity's own fields — so both stacks emit and consume it.
        if (adapterPlan.isReactive()) {

            return;
        }

        // The persistence adapter of an owned entity reads its rows through this bean whether or not a
        // filter chain is emitted, so it is not part of the chain.
        OwnershipSpecResolverGenerator.appendTo(sink, metadata, processorName);

        if (filterChainEnabled) {

            // The specifications, the custom-specification resolver, the inverse registry and the on-the-fly filter
            // builder are typed on Spring Data JPA's Specification and the JPA filter runtime. A JDBC or jOOQ entity
            // filters through its own executor, never through them, so emitting them would put JPA on the compile
            // classpath of an application that has none.
            final boolean jpaFilterChain = adapterPlan.hasJpaOutput();

            if (jpaFilterChain) {

                sink.add(new EntitySpecificationsGenerator(effectiveConfig, processorName).generate());
                sink.add(new CustomSpecResolverGenerator(effectiveConfig, processorName).generate());
            }
            sink.add(new EntityPathsGenerator(effectiveConfig, processorName).generate());
            sink.add(new FetchPathsGenerator(effectiveConfig, processorName).generate());

            if (jpaFilterChain) {

                sink.add(new EntityInverseRegistryGenerator(effectiveConfig, processorName).generate());
            }
            sink.add(new EntityProjectionLeafRegistryGenerator(metadata, effectiveConfig, processorName).generate());
            sink.add(new EntityProjectionLeafRegistryHolderBeanGenerator(metadata, effectiveConfig, processorName)
                .generate());

            if (jpaFilterChain && effectiveConfig.filterEnabled()) {

                sink.add(new EntityOnTheFlyFilterSpecBuilderBeanGenerator(metadata, effectiveConfig, processorName)
                    .generate());
            }
        }

        appendHateoasStack(sink, effectiveConfig);
    }

    /**
     * Appends the JPA persistence adapter — the {@code {Entity}Repository}
     * — only when the entity's {@link AdapterPlan} carries the JPA output
     * adapter. When CQRS is enabled the single repository is replaced by
     * the split {@code {Entity}ReadRepository} and
     * {@code {Entity}WriteRepository}. The application-layer output port
     * itself is part of the neutral core and is emitted separately.
     *
     * @param sink               the destination list of Java files.
     * @param adapterPlan        the entity's resolved adapter plan.
     * @param filterChainEnabled whether the filter / count chain is active.
     * @param countEnabled       whether the count surface is enabled.
     * @param aggregateEnabled   whether the aggregate surface is enabled.
     * @param effectiveConfig    the effective query configuration.
     * @param cqrs               whether the persistence stack is split
     *                           into a CQRS read model and write model.
     */
    private void appendJpaPersistence(
        final List<JavaFile> sink, final AdapterPlan adapterPlan, final boolean filterChainEnabled,
        final boolean countEnabled, final boolean aggregateEnabled, final QueryConfig effectiveConfig,
        final boolean cqrs) {

        if (!adapterPlan.hasJpaOutput()) {

            return;
        }

        if (cqrs) {

            final RepositoryClassGenerator.QuerySurface surface
                = new RepositoryClassGenerator.QuerySurface(filterChainEnabled, countEnabled, aggregateEnabled);
            sink.add(new RepositoryClassGenerator(metadata, processorName, surface, effectiveConfig.defaultExpand(),
                bulkConfig, RepositoryClassGenerator.RepositoryMode.READ).generate());
            sink.add(new RepositoryClassGenerator(metadata, processorName, surface, effectiveConfig.defaultExpand(),
                bulkConfig, RepositoryClassGenerator.RepositoryMode.WRITE).generate());
            return;
        }
        sink.add(new RepositoryClassGenerator(metadata, processorName, filterChainEnabled, countEnabled,
            aggregateEnabled, effectiveConfig.defaultExpand(), bulkConfig).generate());
    }

    /**
     * Appends the application service — the {@code {Entity}Service}. When the
     * entity's adapter plan is reactive (R2DBC persistence or a reactive
     * input adapter) the reactive {@code @Service} is emitted, supplying the reactive
     * output adapter and returning {@link java.util.concurrent.Flow.Publisher} results; otherwise the
     * blocking service is emitted. The service is part of the neutral core
     * and is emitted regardless of transport.
     *
     * @param sink               the destination list of Java files.
     * @param adapterPlan        the entity's resolved adapter plan.
     * @param filterChainEnabled whether the filter / count chain is active.
     * @param countEnabled       whether the count surface is enabled.
     * @param aggregateEnabled   whether the aggregate surface is enabled.
     * @param cqrs               whether the persistence stack is split into a
     *                           CQRS read model and write model.
     */
    private void appendService(
        final List<JavaFile> sink, final AdapterPlan adapterPlan, final boolean filterChainEnabled,
        final boolean countEnabled, final boolean aggregateEnabled, final boolean cqrs) {

        final DeleteFileCascade files = DeleteFileCascade.of(metadata, emissionOptions.storeFileConfigs());

        if (adapterPlan.isReactive()) {

            sink.add(files.applyTo(
                new ReactiveServiceClassGenerator(metadata, processorName, countEnabled, aggregateEnabled, bulkConfig)
                    .generate()));
            return;
        }
        sink.add(files.applyTo(new ServiceClassGenerator(metadata, processorName, filterChainEnabled, countEnabled,
            aggregateEnabled, bulkConfig, cqrs).generate()));
    }

    /**
     * Appends the REST input adapter and controller — the
     * {@code {Entity}InputAdapter} and {@code {Entity}Controller} — only
     * when the entity's {@link AdapterPlan} carries a REST input adapter. A
     * reactive REST input adapter emits the reactive WebFlux
     * {@code {Entity}Controller}; a blocking one emits the MVC input adapter
     * + controller pair. The service and input ports are part of the neutral
     * core and are emitted regardless of transport.
     *
     * @param sink               the destination list of Java files.
     * @param adapterPlan        the entity's resolved adapter plan.
     * @param filterChainEnabled whether the filter / count chain is active.
     * @param countEnabled       whether the count surface is enabled.
     * @param aggregateEnabled   whether the aggregate surface is enabled.
     * @param effectiveConfig    the effective query configuration.
     */
    private void appendRestInput(
        final List<JavaFile> sink, final AdapterPlan adapterPlan, final boolean filterChainEnabled,
        final boolean countEnabled, final boolean aggregateEnabled, final QueryConfig effectiveConfig) {

        if (adapterPlan.hasReactiveRestInput()) {

            sink.add(new ReactiveControllerClassGenerator(metadata, processorName,
                new ReactiveControllerClassGenerator.ReadSurfaces(countEnabled, filterChainEnabled, aggregateEnabled))
                .withBulk(bulkConfig, emissionOptions.apiSecurity(), emissionOptions.apiInfo())
                .generate());
            return;
        }

        if (!adapterPlan.hasRestInput()) {

            return;
        }
        sink.add(new InputAdapterClassGenerator(metadata, processorName, filterChainEnabled, countEnabled,
            aggregateEnabled, bulkConfig, effectiveConfig.hateoasEnabled()).generate());
        final ControllerClassGenerator.WeaveOptions weaveOptions = new ControllerClassGenerator.WeaveOptions(bulkConfig,
            onTheFlyMode(effectiveConfig), effectiveConfig.hateoasEnabled(), emissionOptions.apiSecurity(),
            emissionOptions.apiInfo(), emissionOptions.asyncConfig(), emissionOptions.exportConfig());
        sink.add(new ControllerClassGenerator(metadata, processorName, filterChainEnabled, countEnabled,
            aggregateEnabled, weaveOptions).generate());
    }

    /**
     * Appends the business-action stack — the per-entity
     * {@code {Entity}ActionMapper} bridge and, per action, the
     * {@code {Entity}{Verb}UseCase} use case — whenever the entity
     * declares actions and <em>any</em> input adapter can drive them
     * (REST or messaging). The use case is part of the transport-neutral
     * core: it implements {@code InputPortAction} and binds no transport,
     * so a message-driven entity drives the same action a controller
     * would. The REST input adapter and the controller endpoint are
     * transport-specific and stay gated on {@link AdapterPlan#hasRestInput()};
     * a reactive entity gets {@link ReactiveActionEmitter}'s stack instead.
     *
     * <p>
     * The {@code {Entity}ScheduleRegistrar} is appended here too, because a
     * schedule drives these same use cases: it is itself a driving adapter,
     * so it is deliberately not gated on any request-driven transport — an
     * entity with no REST surface still fires its scheduled maintenance.
     * </p>
     *
     * @param sink        the destination list of Java files.
     * @param adapterPlan the entity's resolved adapter plan.
     */
    private void appendActionStack(final List<JavaFile> sink, final AdapterPlan adapterPlan) {

        if (!metadata.hasActions() || !adapterPlan.hasAnyInput()) {

            return;
        }

        final ActionNaming naming = new ActionNaming(metadata);

        if (adapterPlan.isReactive()) {

            new ReactiveActionEmitter(metadata, processorName).append(sink, adapterPlan);
        } else {

            sink.add(new ActionBridgeMapperGenerator(metadata, processorName).generate());

            for (final ActionDescriptor action: metadata.actions().actions()) {

                final TransitionDescriptor transition = transitionFor(action);
                sink.add(new ActionUseCaseGenerator(metadata, action, naming, processorName, transition).generate());

                if (adapterPlan.hasRestInput()) {

                    sink.add(new ActionInputAdapterGenerator(metadata, action, naming, processorName).generate());
                }
            }
        }

        if (!emissionOptions.schedules().isEmpty()) {

            sink.add(new ScheduleRegistrarGenerator(metadata, emissionOptions.schedules(), naming, processorName,
                adapterPlan.isReactive()).generate());
        }
    }

    /**
     * Appends the expiry-purge registrar whenever the entity declares {@code @Expires}, and the childless-purge
     * registrar whenever it declares {@code @PurgeChildless}: the configurations that schedule the bounded batch
     * deletes of its expired and spent rows, or of its parents without children, through the scheduling port.
     *
     * @param sink        the destination list of Java files.
     * @param adapterPlan the entity's resolved adapter plan.
     */
    private void appendExpiryStack(final List<JavaFile> sink, final AdapterPlan adapterPlan) {

        final ExpiryConfig expiry = emissionOptions.expiry();

        if (expiry != null) {

            sink.add(
                new ExpiryRegistrarGenerator(metadata, expiry, processorName, adapterPlan.isReactive()).generate());
        }
        final ChildlessConfig childless = emissionOptions.childless();

        if (childless != null) {

            sink.add(
                new ExpiryRegistrarGenerator(metadata, childless, processorName, adapterPlan.isReactive()).generate());
        }
    }

    /**
     * Appends the lifecycle state-machine stack — the per-entity
     * {@code {Entity}Transitions} transition-table bean — whenever the
     * entity declares a {@code @StateMachine} and any input adapter can
     * drive its transitions. The bean is the single shared holder of the
     * transition graph: the guarded use cases consult it before applying a
     * transition, and the transitions endpoint and HATEOAS links read it to
     * advertise the events legal from the current state. It carries no
     * transport, so a message-driven entity shares the same graph a
     * controller would.
     *
     * @param sink        the destination list of Java files.
     * @param adapterPlan the entity's resolved adapter plan.
     */
    private void appendStateMachineStack(final List<JavaFile> sink, final AdapterPlan adapterPlan) {

        if (!metadata.hasStateMachine() || !adapterPlan.hasAnyInput() || !adapterPlan.hasRelationalStore()) {

            return;
        }
        sink.add(new TransitionTableGenerator(metadata, processorName).generate());

        if (adapterPlan.hasR2dbcOutput()) {

            new ReactiveStateMachineEmitter(metadata, processorName).appendTransitionStack(sink, adapterPlan);
            return;
        }

        for (final TransitionDescriptor transition: metadata.stateMachine().transitions()) {

            if (!transition.hasMethod()) {

                sink.add(new TypeTransitionUseCaseGenerator(metadata, transition, processorName).generate());
            }
        }

        if (adapterPlan.hasRestInput()) {

            sink.add(new TransitionsControllerGenerator(metadata, processorName).generate());
        }
    }

    /**
     * Returns the lifecycle transition the given action backs, or
     * {@code null} when the entity declares no state machine or no
     * method-level transition matches the action's method.
     *
     * <p>
     * A {@code @Transition}-annotated business method is auto-discovered as
     * an ordinary self-mutation action; matching it back to its transition
     * here lets the use-case generator weave the lifecycle guard onto that
     * same action rather than emitting a parallel stack.
     * </p>
     *
     * @param  action the action being generated.
     * @return        the matching transition, or {@code null}.
     */
    private @Nullable TransitionDescriptor transitionFor(final ActionDescriptor action) {

        if (!metadata.hasStateMachine()) {

            return null;
        }

        for (final TransitionDescriptor transition: metadata.stateMachine().transitions()) {

            if (action.methodName().equals(transition.methodName())) {

                return transition;
            }
        }
        return null;
    }

    /**
     * Appends the message-driven input configuration — the
     * {@code {Entity}MessageConsumers} {@code @Configuration} for a
     * blocking messaging input, or the reactive
     * {@code {Entity}ReactiveMessageConsumers} for a reactive one — only
     * when the entity's {@link AdapterPlan} carries a messaging input
     * adapter. A reactive messaging input emits
     * {@code Function<Flux<Message>, Mono<Void>>} function beans over the
     * entity's reactive service; a blocking one emits
     * {@code Consumer<Message>} beans. The service and input ports both
     * bind are part of the neutral core and are emitted regardless of
     * transport.
     *
     * @param sink        the destination list of Java files.
     * @param adapterPlan the entity's resolved adapter plan.
     */
    private void appendMessagingInput(final List<JavaFile> sink, final AdapterPlan adapterPlan) {

        if (adapterPlan.hasReactiveMessagingInput()) {

            sink.add(new ReactiveMessageConsumerConfigGenerator(metadata, bulkConfig, processorName).generate());
            return;
        }

        if (adapterPlan.hasMessagingInput()) {

            sink.add(new MessageConsumerConfigGenerator(metadata, bulkConfig, processorName).generate());
        }
    }

    /**
     * Appends the command-line command group — the {@code {Entity}Cli}
     * picocli command with one write subcommand per carried operation —
     * only when the entity's {@link AdapterPlan} carries a CLI input
     * adapter. The write use cases and input ports are part of the neutral
     * core and are emitted regardless of transport; only the command group
     * is CLI-specific.
     *
     * @param sink        the destination list of Java files.
     * @param adapterPlan the entity's resolved adapter plan.
     */
    private void appendCliInput(final List<JavaFile> sink, final AdapterPlan adapterPlan) {

        if (adapterPlan.hasCliInput()) {

            sink.add(new CliCommandConfigGenerator(metadata, processorName).generate());
        }
    }

    private void appendStreamEndpoint(final List<JavaFile> sink, final AdapterPlan adapterPlan) {

        if (adapterPlan.hasStreamInput()) {

            sink.add(new StreamControllerClassGenerator(metadata, processorName).generate());
        }
    }

    private void appendGraphQlEndpoint(final List<JavaFile> sink, final AdapterPlan adapterPlan) {

        if (adapterPlan.hasGraphQlInput()) {

            sink.add(new GraphQlControllerClassGenerator(metadata, queryConfig, processorName).generate());

            if (GraphQlInputClassGenerator.applies(metadata)) {

                sink.add(new GraphQlInputClassGenerator(metadata, processorName).generate());
            }
        }
    }

    /**
     * Appends the gRPC service implementation.
     *
     * <p>
     * Withheld in the schema-emitting pass: the implementation extends a
     * base class the protobuf compiler derives from the {@code .proto}
     * that same pass writes, so it cannot compile until that tool has
     * run.
     * </p>
     *
     * @param sink        the collected files.
     * @param adapterPlan the entity's adapter plan.
     */
    private void appendGrpcEndpoint(final List<JavaFile> sink, final AdapterPlan adapterPlan) {

        if (adapterPlan.hasGrpcInput() && persistPhase.emitsSchemaDerivedAdapter()) {

            sink.add(new GrpcServiceClassGenerator(metadata, processorName, StackTransportBindings.get(), bulkConfig,
                grpcWire).generate());
        }
    }

    private void appendHistory(final List<JavaFile> sink, final AdapterPlan adapterPlan) {

        HistoryStackEmitter.emit(sink, metadata, emissionOptions.operations().historyConfig(), adapterPlan,
            processorName);
    }

    private void appendClient(final List<JavaFile> sink, final AdapterPlan adapterPlan, final QueryConfig config) {

        final ClientDirective directive = adapterPlan.clientDirective();

        if (directive != null) {

            sink.add(new TypedClientGenerator(metadata, processorName, directive.service(), directive.basePath(),
                config, projectionConfig,
                new ClientCapabilities(emissionOptions.storeFileConfigs(), emissionOptions.exportConfig(),
                    emissionOptions.operations().historyConfig(), emissionOptions.operations().privacyConfig(),
                    emissionOptions.operations().webhookConfig()))
                .generate());
        }
    }

    private void appendFrontend(final List<JavaFile> sink, final AdapterPlan adapterPlan) {

        final FrontendDirective directive = adapterPlan.frontendDirective();

        if (directive == null) {

            return;
        }
        new FrontendViewGenerator(metadata, processorName, directive, readOnlyFieldNames,
            emissionOptions.exportConfig(), liveConfig(adapterPlan), emissionOptions.storeFileConfigs())
            .filteredBy(BackendFilterShapes.servableOn(queryConfig, metadata))
            .searchedThrough(environment)
            .appendTo(sink);

        final HistoryConfig history = emissionOptions.operations().historyConfig();

        if (history.enabled() && history.exposed()) {

            new FrontendHistoryViewGenerator(metadata, processorName, new FrontendBinding(metadata, directive),
                FrontendViewModel.of(metadata, readOnlyFieldNames)).appendTo(sink, directive);
        }
    }

    private FrontendViewGenerator.LiveConfig liveConfig(final AdapterPlan adapterPlan) {

        final ClientDirective client = adapterPlan.clientDirective();

        if (client == null) {

            return new FrontendViewGenerator.LiveConfig(adapterPlan.hasStreamInput(), "", "");
        }
        return new FrontendViewGenerator.LiveConfig(adapterPlan.hasStreamInput(), client.service(),
            clientResourceBase(client));
    }

    private static PolicyBindingEmitter.CqrsSplit cqrsSplitOf(final boolean cqrs) {

        if (cqrs) {

            return PolicyBindingEmitter.CqrsSplit.SPLIT;
        }
        return PolicyBindingEmitter.CqrsSplit.UNIFIED;
    }

    private String clientResourceBase(final ClientDirective client) {

        if (client.basePath().isEmpty()) {

            return metadata.restPath();
        }
        return client.basePath();
    }

    /**
     * Returns whether the CQRS read/write split applies to this entity.
     *
     * <p>
     * The split requires {@code @Queryable(cqrs = true)}, a JPA output
     * adapter, and a collapsed (NONE-mode) DTO topology — the boundary
     * type must be the entity itself. A separate {@code {Entity}Dto}
     * keeps its mapping persistence adapter and is not split; the
     * inapplicable case is reported once by the orchestrator and falls
     * back to the unified stack.
     * </p>
     *
     * @param  effectiveConfig the effective query configuration.
     * @param  adapterPlan     the entity's resolved adapter plan.
     * @return                 {@code true} when the split should be emitted.
     */
    private boolean cqrsApplicable(final QueryConfig effectiveConfig, final AdapterPlan adapterPlan) {

        return effectiveConfig.cqrsEnabled() && adapterPlan.hasJpaOutput() && metadata.naming().dtoTypology().isSame();
    }

    /**
     * Appends the owner eraser of an owned entity, for the store that keeps it.
     *
     * @param sink the destination list of Java files.
     */
    private void appendOwnerEraser(final List<JavaFile> sink) {

        OwnerEraserGenerator.appendTo(sink, metadata, processorName, jooqTables(), emissionOptions.storeFileConfigs());
    }

    private @Nullable ClassName jooqTables() {

        if (persistPhase.emitsJooqAdapter()) {

            return ClassName.get(jooqTablesPackage, "Tables");
        }
        return null;
    }

    /**
     * Appends the driven output adapter for this entity.
     *
     * <p>
     * Emits the message-producer output port for a database-free
     * messaging-output entity; the split {@code {Entity}ReadOutputPort}
     * and {@code {Entity}WriteOutputPort} when CQRS is enabled; the
     * {@code {Entity}OutputPort} for NONE mode (collapsed-type
     * typology); or the SINGLE-mode {@code {Entity}PersistenceAdapter}
     * that bridges Domain ↔ Entity through a MapStruct mapper. The
     * non-CQRS choice is driven by the
     * {@link dev.daymor.ultimanexus.jvm.processor.common.DtoTypology}
     * carried on {@link #metadata}.
     * </p>
     *
     * @param sink               the destination list of Java files.
     * @param adapterPlan        the entity's resolved adapter plan.
     * @param filterChainEnabled whether the filter / count chain is
     *                           active for this entity.
     * @param countEnabled       whether the count surface is enabled.
     * @param aggregateEnabled   whether the aggregate surface is enabled.
     * @param cqrs               whether the persistence stack is split
     *                           into a CQRS read model and write model.
     */
    private void appendOutputAdapter(
        final List<JavaFile> sink, final AdapterPlan adapterPlan, final boolean filterChainEnabled,
        final boolean countEnabled, final boolean aggregateEnabled, final boolean cqrs) {

        // The first backend that claims the entity owns its persistence; || short-circuits, so at most
        // one adapter is emitted and the JPA fallback runs only when none claimed it.
        final boolean claimed
            = appendJooqOutputAdapter(sink, adapterPlan, filterChainEnabled, countEnabled, aggregateEnabled)
                || appendJdbcOutputAdapter(sink, adapterPlan, filterChainEnabled, countEnabled, aggregateEnabled)
                || appendR2dbcOutputAdapter(sink, adapterPlan, countEnabled, aggregateEnabled)
                || new StoreFreeOutputStack(metadata, processorName).appendTo(sink, adapterPlan);

        if (!claimed) {

            appendStoreBoundOutputAdapter(sink, filterChainEnabled, countEnabled, aggregateEnabled, cqrs);
        }
    }

    /**
     * Appends the Spring Data JDBC output adapter — the
     * {@code {Entity}PersistenceAdapter} {@code @Repository} written against
     * {@code JdbcAggregateTemplate} — when the entity's adapter plan carries
     * the JDBC output adapter. Like jOOQ it is a blocking relational store,
     * so it fulfils the full CRUD port set directly, replacing the JPA
     * repository + output-port pair.
     *
     * @param  sink               the destination list of Java files.
     * @param  adapterPlan        the entity's resolved adapter plan.
     * @param  filterChainEnabled whether the filter / count chain is active.
     * @param  countEnabled       whether the count surface is enabled.
     * @param  aggregateEnabled   whether the aggregate surface is enabled.
     * @return                    {@code true} when the JDBC output adapter
     *                            owns this entity's persistence.
     */
    private boolean appendJdbcOutputAdapter(
        final List<JavaFile> sink, final AdapterPlan adapterPlan, final boolean filterChainEnabled,
        final boolean countEnabled, final boolean aggregateEnabled) {

        if (!adapterPlan.hasJdbcOutput()) {

            return false;
        }
        sink.addAll(
            new JdbcOutputAdapterGenerator(metadata, processorName, filterChainEnabled, countEnabled, aggregateEnabled,
                bulkConfig, RelationalRelationships.of(metadata, queryConfig, RelationalRelationships.Backend.JDBC))
                .generate());
        return true;
    }

    /**
     * Appends the reactive R2DBC output adapter — the reactive
     * {@code {Entity}OutputPort} {@code @Repository} written against Spring
     * Data's {@code R2dbcEntityTemplate} — when the entity's adapter plan
     * carries the R2DBC output adapter.
     *
     * <p>
     * R2DBC is a relational store, so like the jOOQ adapter it fulfils the full
     * CRUD port set directly — but reactively, implementing the {@code Reactive*}
     * output ports, so it replaces the JPA repository + output-port pair.
     * </p>
     *
     * @param  sink             the destination list of Java files.
     * @param  adapterPlan      the entity's resolved adapter plan.
     * @param  countEnabled     whether the count surface is enabled.
     * @param  aggregateEnabled whether the aggregate surface is enabled.
     * @return                  {@code true} when the R2DBC output adapter owns
     *                          this entity's persistence.
     */
    private boolean appendR2dbcOutputAdapter(
        final List<JavaFile> sink, final AdapterPlan adapterPlan, final boolean countEnabled,
        final boolean aggregateEnabled) {

        if (!adapterPlan.hasR2dbcOutput()) {

            return false;
        }
        sink.addAll(new R2dbcOutputAdapterGenerator(metadata, processorName, true, countEnabled, aggregateEnabled,
            RelationalRelationships.of(metadata, queryConfig, RelationalRelationships.Backend.R2DBC)).generate());
        return true;
    }

    private void appendStoreBoundOutputAdapter(
        final List<JavaFile> sink, final boolean filterChainEnabled, final boolean countEnabled,
        final boolean aggregateEnabled, final boolean cqrs) {

        if (cqrs) {

            sink.addAll(new OutputPortClassGenerator(metadata, processorName, filterChainEnabled, countEnabled,
                aggregateEnabled, bulkConfig, OutputPortClassGenerator.Mode.READ).generate());
            sink.addAll(new OutputPortClassGenerator(metadata, processorName, filterChainEnabled, countEnabled,
                aggregateEnabled, bulkConfig, OutputPortClassGenerator.Mode.WRITE).generate());
            return;
        }

        if (metadata.naming().dtoTypology().isSame()) {

            sink.addAll(new OutputPortClassGenerator(metadata, processorName, filterChainEnabled, countEnabled,
                aggregateEnabled, bulkConfig).generate());
            return;
        }
        sink.addAll(new PersistenceAdapterClassGenerator(metadata, processorName, filterChainEnabled, countEnabled,
            aggregateEnabled, bulkConfig).generate());
    }

    /**
     * Appends the jOOQ output adapter — the {@code {Entity}OutputPort}
     * {@code @Repository} written against jOOQ's type-safe DSL over the
     * database-derived {@code Tables.*} — when the entity's adapter plan
     * carries the jOOQ output adapter.
     *
     * <p>
     * jOOQ is a relational store, so unlike the store-free messaging and
     * HTTP adapters it fulfils the full CRUD port set directly over a
     * {@code DSLContext}, replacing the JPA repository + output-port pair.
     * In {@link PersistPhase#MIGRATIONS} the adapter is withheld — the
     * compilation has no generated {@code Tables.*} yet — but the method
     * still reports the jOOQ output as handled so the JPA fallback is not
     * emitted in its place.
     * </p>
     *
     * @param  sink               the destination list of Java files.
     * @param  adapterPlan        the entity's resolved adapter plan.
     * @param  filterChainEnabled whether the filter / count chain is active.
     * @param  countEnabled       whether the count surface is enabled.
     * @param  aggregateEnabled   whether the aggregate surface is enabled.
     * @return                    {@code true} when the jOOQ output adapter
     *                            owns this entity's persistence, whether or
     *                            not a file was emitted this phase.
     */
    private boolean appendJooqOutputAdapter(
        final List<JavaFile> sink, final AdapterPlan adapterPlan, final boolean filterChainEnabled,
        final boolean countEnabled, final boolean aggregateEnabled) {

        if (!adapterPlan.hasJooqOutput()) {

            return false;
        }

        if (persistPhase.emitsJooqAdapter()) {

            sink.addAll(new JooqOutputAdapterGenerator(metadata, processorName, filterChainEnabled, countEnabled,
                aggregateEnabled, bulkConfig, jooqTablesPackage)
                .relatingThrough(
                    RelationalRelationships.of(metadata, queryConfig, RelationalRelationships.Backend.JOOQ))
                .generate());
        }
        return true;
    }

    /**
     * Appends the per-entity {@code <Entity>LinkBuilder} file
     * when the effective query configuration carries
     * {@code @Queryable(hateoas = true)}.
     *
     * @param sink            the destination list of Java files.
     * @param effectiveConfig the effective query configuration.
     */
    private void appendHateoasStack(final List<JavaFile> sink, final QueryConfig effectiveConfig) {

        if (effectiveConfig.hateoasEnabled()) {

            sink.add(new LinkBuilderGenerator(metadata, effectiveConfig, metadata.dtoContext().securityConfig(),
                processorName).generate());
        }
    }

    /**
     * Returns whether the per-entity {@code {Entity}PatchApplier}
     * bean must be generated: when the single-row {@code PATCH /{id}}
     * surface is enabled, or when any bulk PATCH operation
     * ({@code PATCH_ALL} or {@code PATCH_FILTERED}) is configured —
     * both consume the applier (the latter through the
     * {@code PatchApplierHolder} self-registration the generated
     * applier performs in its constructor).
     *
     * @return {@code true} when the applier bean must be emitted.
     */
    // Gated on an input transport: the applier and its parser both name the patch REQUEST record,
    // which an entity reachable from nowhere does not get, so it would only fail to compile.
    private boolean patchApplierNeeded() {

        return metadata.adapterPlan().hasAnyInput()
            && (metadata.operations().hasPatchById()
                || bulkConfig.operations().contains(BulkOperation.PATCH_ALL)
                || bulkConfig.operations().contains(BulkOperation.PATCH_FILTERED));
    }

    /**
     * Returns the on-the-fly {@code ?fields=} weave mode for the
     * generated controller, derived from the effective query
     * configuration.
     *
     * @param  effectiveConfig the effective query configuration.
     * @return                 the corresponding {@link OnTheFlyMode}.
     */
    private static OnTheFlyMode onTheFlyMode(final QueryConfig effectiveConfig) {

        // The owned-page configuration exists to carry the owner narrowing of the page, not to publish a
        // projection route nobody declared.
        if (!effectiveConfig.enabled() || effectiveConfig.ownedReads()) {

            return OnTheFlyMode.DISABLED;
        }

        if (effectiveConfig.filterEnabled()) {

            return OnTheFlyMode.FILTERED;
        }
        return OnTheFlyMode.UNFILTERED;
    }
}
