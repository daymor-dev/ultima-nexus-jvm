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
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.BulkDeliverySemantic;
import dev.daymor.ultimanexus.jvm.annotation.CrudOperation;
import dev.daymor.ultimanexus.jvm.processor.source.SourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.source.SourceProperty;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Resolves an {@link AdapterPlan} from the adapter annotations on an entity
 * type, reading from a language-neutral source model.
 *
 * <p>
 * An adapter annotation counts whether it is written on the type or carried
 * by a profile written on it, so an application's own profile can select a
 * transport or a persistence backend; one written on the type wins over the
 * same annotation carried by a profile.
 * </p>
 *
 * <p>
 * The resolution rule realises the framework's "transports and persistence are
 * peers, with conventional defaults" model:
 * </p>
 * <ul>
 * <li>each named input adapter ({@code @ExposeRest},
 * {@code @ExposeMessaging}, or the Tier-1 {@code @GenerateController}) adds its
 * {@link InputAdapterKind};</li>
 * <li>each named output adapter ({@code @PersistJpa}, messaging-output) adds
 * its {@link OutputAdapterKind};</li>
 * <li>if no request-driven input adapter is named,
 * {@link InputAdapterKind#REST} is applied as the default; a change-feed
 * ({@link InputAdapterKind#STREAM}) is a supplementary event-driven feed, not a
 * request-driven driver, so it alone does not suppress the REST default;</li>
 * <li>if no output adapter is named, {@link OutputAdapterKind#JPA} is applied
 * as the default;</li>
 * <li>naming one side does not suppress the other side's default — opting out
 * of persistence is done by naming a non-JPA output adapter, which replaces the
 * JPA default.</li>
 * </ul>
 *
 * <p>
 * A bare {@code @GenerateStack} therefore resolves to
 * {@link AdapterPlan#DEFAULT} ({@code REST} input, {@code JPA} output), keeping
 * the conventional single-annotation stack identical.
 * </p>
 *
 * {@snippet :
 *
 * AdapterPlan plan = SourceAdapterPlanReader.resolve(sourceType);
 * }
 *
 * @author Malcolm Rozé
 * @see    AdapterPlan
 * @since  0.9.0
 */
// The plan reader is the framework's single adapter-annotation dispatch: its one
// responsibility is resolving the adapter plan, but doing so means recognising
// every adapter annotation, so its method count and the number of types it names
// both exceed the heuristic thresholds. Per-annotation attribute parsing is
// already extracted to dedicated reader classes; the remaining breadth is
// inherent to a central dispatch, and splitting it would only scatter the one
// decision it exists to make.
@SuppressWarnings({
    "PMD.TooManyMethods", "PMD.CouplingBetweenObjects"
})
public final class SourceAdapterPlanReader {

    /** The {@code @ExposeRest} annotation FQN. */
    private static final String EXPOSE_REST_FQN = "dev.daymor.ultimanexus.jvm.annotation.ExposeRest";

    /** The {@code @PersistOnly} annotation FQN, which suppresses the transport default entirely. */
    private static final String PERSIST_ONLY_FQN = "dev.daymor.ultimanexus.jvm.annotation.PersistOnly";

    /** The Tier-1 {@code @GenerateController} annotation FQN, also a REST-input signal. */
    private static final String GENERATE_CONTROLLER_FQN = "dev.daymor.ultimanexus.jvm.annotation.GenerateController";

    /** The {@code @ExposeMessaging} annotation FQN. */
    private static final String EXPOSE_MESSAGING_FQN = "dev.daymor.ultimanexus.jvm.annotation.ExposeMessaging";

    /** The {@code @PersistJpa} annotation FQN. */
    private static final String PERSIST_JPA_FQN = "dev.daymor.ultimanexus.jvm.annotation.PersistJpa";

    /** The {@code @PersistJooq} annotation FQN. */
    private static final String PERSIST_JOOQ_FQN = "dev.daymor.ultimanexus.jvm.annotation.PersistJooq";

    /** The {@code @ExposeReactiveRest} annotation FQN. */
    private static final String EXPOSE_REACTIVE_REST_FQN = "dev.daymor.ultimanexus.jvm.annotation.ExposeReactiveRest";

    /** The {@code @ExposeReactiveMessaging} annotation FQN. */
    private static final String EXPOSE_REACTIVE_MESSAGING_FQN
        = "dev.daymor.ultimanexus.jvm.annotation.ExposeReactiveMessaging";

    /** The {@code @ExposeCli} annotation FQN. */
    private static final String EXPOSE_CLI_FQN = "dev.daymor.ultimanexus.jvm.annotation.ExposeCli";

    /** The {@code @PersistJdbc} annotation FQN. */
    private static final String PERSIST_JDBC_FQN = "dev.daymor.ultimanexus.jvm.annotation.PersistJdbc";

    /** The {@code @PersistR2dbc} annotation FQN. */
    private static final String PERSIST_R2DBC_FQN = "dev.daymor.ultimanexus.jvm.annotation.PersistR2dbc";

    /** The {@code @CallHttpReactive} annotation FQN. */
    private static final String CALL_HTTP_REACTIVE_FQN = "dev.daymor.ultimanexus.jvm.annotation.CallHttpReactive";

    /** The {@code @CallHttp} annotation FQN. */
    private static final String CALL_HTTP_FQN = "dev.daymor.ultimanexus.jvm.annotation.CallHttp";

    /** The {@code @CallAi} annotation FQN. */
    private static final String CALL_AI_FQN = "dev.daymor.ultimanexus.jvm.annotation.CallAi";

    /** The {@code @SendNotification} annotation FQN. */
    private static final String SEND_NOTIFICATION_FQN = "dev.daymor.ultimanexus.jvm.annotation.SendNotification";

    /** The {@code @GenerateClient} annotation FQN. */
    private static final String GENERATE_CLIENT_FQN = "dev.daymor.ultimanexus.jvm.annotation.GenerateClient";

    /** The {@code @GenerateFrontend} annotation FQN. */
    private static final String GENERATE_FRONTEND_FQN = "dev.daymor.ultimanexus.jvm.annotation.GenerateFrontend";

    /** The {@code @ListView} annotation FQN. */
    private static final String LIST_VIEW_FQN = "dev.daymor.ultimanexus.jvm.annotation.ListView";

    /** The {@code @DetailView} annotation FQN. */
    private static final String DETAIL_VIEW_FQN = "dev.daymor.ultimanexus.jvm.annotation.DetailView";

    /** The {@code @Wizard} annotation FQN. */
    private static final String WIZARD_FQN = "dev.daymor.ultimanexus.jvm.annotation.Wizard";

    /** The field-level frontend presentation annotation. */
    private static final String UI_FIELD_FQN = "dev.daymor.ultimanexus.jvm.annotation.UiField";

    /** The {@code @UiField} member replacing the derived label. */
    private static final String LABEL_ATTR = "label";

    /** The {@code @UiField} member naming the relationship a field is shown with. */
    private static final String SHOWN_WITH_ATTR = "shownWith";

    /** The {@code @UiField} member naming the related property a row is labelled by. */
    private static final String OPTION_LABEL_ATTR = "optionLabel";

    /** The {@code @ExposeStream} annotation FQN. */
    private static final String EXPOSE_STREAM_FQN = "dev.daymor.ultimanexus.jvm.annotation.ExposeStream";

    /** The {@code @ExposeGraphQl} annotation FQN. */
    private static final String EXPOSE_GRAPHQL_FQN = "dev.daymor.ultimanexus.jvm.annotation.ExposeGraphQl";

    /** The fully-qualified name of the gRPC input annotation. */
    private static final String EXPOSE_GRPC_FQN = "dev.daymor.ultimanexus.jvm.annotation.ExposeGrpc";

    /** The {@code @CallHttp} service attribute name. */
    private static final String SERVICE_ATTR = "service";

    /** The {@code @CallHttp} path attribute name. */
    private static final String PATH_ATTR = "path";

    /** The {@code @ExposeMessaging} direction attribute name. */
    private static final String DIRECTION_ATTR = "direction";

    /** The {@code @ExposeMessaging} and {@code @ExposeCli} operations attribute name. */
    private static final String OPERATIONS_ATTR = "operations";

    /** The {@code @ExposeCli} command attribute name. */
    private static final String COMMAND_ATTR = "command";

    /** The {@code @ExposeMessaging} bulk-delivery attribute name. */
    private static final String BULK_DELIVERY_ATTR = "bulkDelivery";

    /** Direction carrying only the inbound messaging adapter (the default). */
    private static final String INBOUND = "INBOUND";

    /** Direction carrying only the outbound messaging adapter. */
    private static final String OUTBOUND = "OUTBOUND";

    /**
     * The per-annotation contributions to the plan, keyed by annotation FQN.
     * Registering a handler here is the whole cost of teaching the reader a new
     * adapter annotation.
     */
    private static final Map<String, BiConsumer<SourceAnnotation, Accumulator>> HANDLERS = buildHandlers();

    private SourceAdapterPlanReader() {

        // Not instantiable
    }

    /**
     * Resolves the adapter plan for an entity type, applying the conventional
     * blocking REST + JPA defaults when no adapter is named.
     *
     * @param  type the source entity type, possibly carrying adapter
     *              annotations.
     * @return      the resolved adapter plan, never {@code null}.
     */
    public static AdapterPlan resolve(final SourceType type) {

        return resolve(type, DefaultPersistence.JPA);
    }

    /**
     * Resolves the adapter plan for an entity type, applying the given
     * stack's input and persistence defaults when the entity names no
     * adapter of that kind.
     *
     * <p>
     * Which backend an unannotated entity should get is a property of
     * the application's stack rather than of the entity, so the caller
     * supplies it from the build's own answer. That answer settles both
     * halves: a reactive stack defaults to a reactive controller over an
     * R2DBC store, a blocking one to an MVC controller. An entity
     * carrying its own {@code @Persist*} or {@code @Expose*} annotation
     * keeps that choice.
     * </p>
     *
     * {@snippet :
     *
     * AdapterPlan plan = SourceAdapterPlanReader.resolve(source, DefaultPersistence.JOOQ);
     * }
     *
     * @param  type               the source entity type, possibly
     *                            carrying adapter annotations.
     * @param  defaultPersistence the backend to apply when the entity
     *                            names no output adapter.
     * @return                    the resolved adapter plan, never
     *                            {@code null}.
     */
    public static AdapterPlan resolve(final SourceType type, final DefaultPersistence defaultPersistence) {

        final Accumulator acc = scan(type);

        if (!hasRequestDrivenInput(acc.inputs) && !isPersistOnly(type)) {

            acc.inputs.add(defaultPersistence.inputAdapterKind());
        }

        if (acc.outputs.isEmpty()) {

            acc.outputs.add(defaultPersistence.outputAdapterKind());
        }
        return acc.toPlan();
    }

    /**
     * Resolves the adapter plan for an entity type from only the adapter
     * annotations actually present, without applying the conventional REST +
     * JPA defaults.
     *
     * <p>
     * This is the frontend-only resolution used when an entity carries
     * {@code @GenerateClient} / {@code @GenerateFrontend} but no
     * {@code @GenerateStack}: it must not synthesise a REST input or a JPA
     * output, so the resulting plan has no backend adapter and drives only the
     * client and frontend generation. An entity that names its own adapters
     * (messaging, jOOQ, ...) keeps them.
     * </p>
     *
     * @param  type the source entity type, possibly carrying adapter
     *              annotations.
     * @return      the resolved adapter plan carrying only the present
     *              adapters, never {@code null}.
     */
    public static AdapterPlan resolvePresentOnly(final SourceType type) {

        return scan(type).toPlan();
    }

    /**
     * Returns whether the entity declares that it is persisted but exposed
     * nowhere.
     *
     * @param  type the source entity type.
     * @return      whether {@code @PersistOnly} is present.
     */
    public static boolean isPersistOnly(final SourceType type) {

        return type.annotation(PERSIST_ONLY_FQN).isPresent();
    }

    /**
     * Returns whether the accumulated inputs already name a request-driven
     * transport, so the REST default should not be applied.
     *
     * <p>
     * A change-feed ({@link InputAdapterKind#STREAM}) is a supplementary,
     * event-driven output feed rather than a request-driven driver, so it does
     * not count as naming an input transport: an entity that carries only
     * {@code @ExposeStream} still gets the conventional REST surface.
     * </p>
     *
     * @param  inputs the accumulated input adapters.
     * @return        whether a request-driven input transport is present.
     */
    private static boolean hasRequestDrivenInput(final Set<InputAdapterKind> inputs) {

        return inputs.stream().anyMatch(kind -> kind != InputAdapterKind.STREAM);
    }

    private static Accumulator scan(final SourceType type) {

        final Accumulator acc = new Accumulator();

        for (final SourceAnnotation annotation: type.composedAnnotations()) {

            final BiConsumer<SourceAnnotation, Accumulator> handler = HANDLERS.get(annotation.qualifiedName());

            if (handler != null) {

                handler.accept(annotation, acc);
            }
        }

        if (acc.frontendDirective != null) {

            acc.frontendDirective = acc.frontendDirective.withFields(uiFieldsOf(type));
        }
        return acc;
    }

    private static UiFieldDeclaration uiFieldOf(final SourceAnnotation uiField) {

        return new UiFieldDeclaration(uiField.stringValue(LABEL_ATTR).orElse(""),
            uiField.stringValue(SHOWN_WITH_ATTR).orElse(""), uiField.stringValue(OPTION_LABEL_ATTR).orElse(""));
    }

    private static Map<String, UiFieldDeclaration> uiFieldsOf(final SourceType type) {

        final Map<String, UiFieldDeclaration> declarations = new LinkedHashMap<>();

        for (final SourceProperty property: type.properties()) {

            property.annotation(UI_FIELD_FQN)
                .ifPresent(uiField -> declarations.put(property.simpleName(), uiFieldOf(uiField)));
        }
        return declarations;
    }

    private static Map<String, BiConsumer<SourceAnnotation, Accumulator>> buildHandlers() {

        final Map<String, BiConsumer<SourceAnnotation, Accumulator>> handlers = new HashMap<>();
        final BiConsumer<SourceAnnotation, Accumulator> rest
            = (annotation, acc) -> acc.inputs.add(InputAdapterKind.REST);
        handlers.put(EXPOSE_REST_FQN, rest);
        handlers.put(GENERATE_CONTROLLER_FQN, rest);
        handlers.put(EXPOSE_REACTIVE_REST_FQN, (annotation, acc) -> acc.inputs.add(InputAdapterKind.REACTIVE_REST));
        handlers.put(EXPOSE_MESSAGING_FQN, (annotation, acc) -> applyMessaging(annotation, acc,
            InputAdapterKind.MESSAGING, OutputAdapterKind.MESSAGING));
        handlers.put(EXPOSE_REACTIVE_MESSAGING_FQN, (annotation, acc) -> applyMessaging(annotation, acc,
            InputAdapterKind.REACTIVE_MESSAGING, OutputAdapterKind.MESSAGING_REACTIVE));
        handlers.put(PERSIST_JPA_FQN, (annotation, acc) -> acc.outputs.add(OutputAdapterKind.JPA));
        handlers.put(PERSIST_JOOQ_FQN, (annotation, acc) -> acc.outputs.add(OutputAdapterKind.JOOQ));
        handlers.put(PERSIST_JDBC_FQN, (annotation, acc) -> acc.outputs.add(OutputAdapterKind.JDBC));
        handlers.put(PERSIST_R2DBC_FQN, (annotation, acc) -> acc.outputs.add(OutputAdapterKind.R2DBC));
        handlers.put(CALL_HTTP_FQN, (annotation, acc) -> applyHttp(annotation, acc, OutputAdapterKind.HTTP));
        handlers.put(CALL_HTTP_REACTIVE_FQN,
            (annotation, acc) -> applyHttp(annotation, acc, OutputAdapterKind.HTTP_REACTIVE));
        handlers.put(CALL_AI_FQN, SourceAdapterPlanReader::applyAi);
        handlers.put(SEND_NOTIFICATION_FQN, SourceAdapterPlanReader::applyNotification);
        handlers.put(EXPOSE_CLI_FQN, SourceAdapterPlanReader::applyCli);
        handlers.put(EXPOSE_STREAM_FQN, (annotation, acc) -> acc.inputs.add(InputAdapterKind.STREAM));
        handlers.put(EXPOSE_GRAPHQL_FQN, SourceAdapterPlanReader::applyGraphQl);
        handlers.put(EXPOSE_GRPC_FQN, SourceAdapterPlanReader::applyGrpc);
        handlers.put(GENERATE_CLIENT_FQN, SourceAdapterPlanReader::applyClient);
        handlers.put(GENERATE_FRONTEND_FQN, SourceAdapterPlanReader::applyFrontend);
        handlers.put(LIST_VIEW_FQN, SourceAdapterPlanReader::applyListView);
        handlers.put(DETAIL_VIEW_FQN, SourceAdapterPlanReader::applyDetailView);
        handlers.put(WIZARD_FQN, SourceAdapterPlanReader::applyWizard);
        return Collections.unmodifiableMap(handlers);
    }

    private static void applyClient(final SourceAnnotation annotation, final Accumulator acc) {

        acc.clientDirective = SourceClientDirectiveReader.read(annotation);
    }

    private static void applyFrontend(final SourceAnnotation annotation, final Accumulator acc) {

        final FrontendDirective read = SourceFrontendDirectiveReader.read(annotation);
        final FrontendDirective pending = acc.frontendDirective;

        if (pending == null) {

            acc.frontendDirective = read;
        } else {

            acc.frontendDirective = read.withShape(pending.shape());
        }
    }

    private static void applyListView(final SourceAnnotation annotation, final Accumulator acc) {

        acc.frontendDirective = SourceFrontendDirectiveReader.readList(annotation, acc.frontendDirective);
    }

    private static void applyDetailView(final SourceAnnotation annotation, final Accumulator acc) {

        acc.frontendDirective = SourceFrontendDirectiveReader.readDetail(annotation, acc.frontendDirective);
    }

    private static void applyWizard(final SourceAnnotation annotation, final Accumulator acc) {

        acc.frontendDirective = SourceFrontendDirectiveReader.readWizard(annotation, acc.frontendDirective);
    }

    private static void applyCli(final SourceAnnotation annotation, final Accumulator acc) {

        acc.inputs.add(InputAdapterKind.CLI);
        acc.cliDirective = new CliDirective(annotation.stringValue(COMMAND_ATTR).orElse(""), operationsOf(annotation));
    }

    private static void applyGraphQl(final SourceAnnotation annotation, final Accumulator acc) {

        acc.inputs.add(InputAdapterKind.GRAPHQL);
        acc.graphQlDirective = SourceGraphQlDirectiveReader.read(annotation);
    }

    private static void applyGrpc(final SourceAnnotation annotation, final Accumulator acc) {

        acc.inputs.add(InputAdapterKind.GRPC);
        acc.grpcDirective = SourceGrpcDirectiveReader.read(annotation);
    }

    private static
        void applyHttp(final SourceAnnotation annotation, final Accumulator acc, final OutputAdapterKind kind) {

        acc.outputs.add(kind);
        acc.httpService = annotation.stringValue(SERVICE_ATTR).orElse("");
        acc.httpPath = annotation.stringValue(PATH_ATTR).orElse("");
    }

    private static void applyAi(final SourceAnnotation annotation, final Accumulator acc) {

        acc.outputs.add(OutputAdapterKind.AI);
        acc.aiDirective = SourceAiDirectiveReader.read(annotation);
    }

    private static void applyNotification(final SourceAnnotation annotation, final Accumulator acc) {

        acc.outputs.add(OutputAdapterKind.NOTIFICATION);
        acc.notificationDirective = SourceNotificationDirectiveReader.read(annotation);
    }

    private static void applyMessaging(
        final SourceAnnotation annotation, final Accumulator acc, final InputAdapterKind inbound,
        final OutputAdapterKind outbound) {

        final String direction = annotation.stringValue(DIRECTION_ATTR).orElse(INBOUND);

        if (!OUTBOUND.equals(direction)) {

            acc.inputs.add(inbound);
        }

        if (!INBOUND.equals(direction)) {

            acc.outputs.add(outbound);
        }
        acc.messagingOperations.addAll(operationsOf(annotation));
        acc.bulkDelivery = bulkDeliveryOf(annotation);
    }

    private static BulkDeliverySemantic bulkDeliveryOf(final SourceAnnotation annotation) {

        final String name = annotation.enumValue(BULK_DELIVERY_ATTR).orElseGet(BulkDeliverySemantic.ATOMIC::name);

        for (final BulkDeliverySemantic semantic: BulkDeliverySemantic.values()) {

            if (semantic.name().equals(name)) {

                return semantic;
            }
        }
        return BulkDeliverySemantic.ATOMIC;
    }

    private static Set<CrudOperation> operationsOf(final SourceAnnotation annotation) {

        final Set<CrudOperation> operations = EnumSet.noneOf(CrudOperation.class);

        for (final String name: annotation.stringArrayValue(OPERATIONS_ATTR)) {

            addOperation(operations, name);
        }
        return operations;
    }

    private static void addOperation(final Set<CrudOperation> operations, final String name) {

        for (final CrudOperation operation: CrudOperation.values()) {

            if (operation.name().equals(name)) {

                operations.add(operation);
                return;
            }
        }
    }

    /** Mutable accumulator gathering the resolved plan across annotations. */
    private static final class Accumulator {

        /** The driving (input) adapters gathered so far. */
        private final Set<InputAdapterKind> inputs = EnumSet.noneOf(InputAdapterKind.class);

        /** The driven (output) adapters gathered so far. */
        private final Set<OutputAdapterKind> outputs = EnumSet.noneOf(OutputAdapterKind.class);

        /** The messaging write-operation scope gathered so far. */
        private final Set<CrudOperation> messagingOperations = EnumSet.noneOf(CrudOperation.class);

        /** The messaging bulk-delivery semantic, defaulting to atomic. */
        private BulkDeliverySemantic bulkDelivery = BulkDeliverySemantic.ATOMIC;

        /** The HTTP service name, or {@code null} when no HTTP output is named. */
        @Nullable
        private String httpService;

        /** The HTTP request path, or {@code null} when no HTTP output is named. */
        @Nullable
        private String httpPath;

        /** The neutral {@code @CallAi} reading, or {@code null} when no AI output is named. */
        @Nullable
        private AiDirective aiDirective;

        /** The neutral {@code @ExposeCli} reading, or {@code null} when no CLI input is named. */
        @Nullable
        private CliDirective cliDirective;

        /** The neutral {@code @GenerateClient} reading, or {@code null} when no client is named. */
        @Nullable
        private ClientDirective clientDirective;

        /** The neutral {@code @GenerateFrontend} reading, or {@code null} when no frontend is named. */
        @Nullable
        private FrontendDirective frontendDirective;

        /**
         * The neutral {@code @SendNotification} reading, or {@code null} when no notification output is
         * named.
         */
        @Nullable
        private NotificationDirective notificationDirective;

        /** The neutral {@code @ExposeGraphQl} reading, or {@code null} when no GraphQL surface is named. */
        @Nullable
        private GraphQlDirective graphQlDirective;

        /** The neutral {@code @ExposeGrpc} reading, or {@code null} when no gRPC surface is named. */
        @Nullable
        private GrpcDirective grpcDirective;

        private AdapterPlan toPlan() {

            return new AdapterPlan(inputs, outputs, messagingOperations, bulkDelivery, httpService, httpPath,
                aiDirective, cliDirective, clientDirective, frontendDirective, notificationDirective, graphQlDirective,
                grpcDirective);
        }
    }
}
