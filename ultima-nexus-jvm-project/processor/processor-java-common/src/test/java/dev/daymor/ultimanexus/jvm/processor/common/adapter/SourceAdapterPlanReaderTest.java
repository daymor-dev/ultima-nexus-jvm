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

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.AiCapability;
import dev.daymor.ultimanexus.jvm.annotation.BulkDeliverySemantic;
import dev.daymor.ultimanexus.jvm.annotation.CrudOperation;
import dev.daymor.ultimanexus.jvm.annotation.NotificationChannel;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies the neutral adapter-plan reader against the conventional defaults
 * and each adapter annotation's contribution.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SuppressWarnings("PMD.TooManyMethods")
class SourceAdapterPlanReaderTest {

    /** The annotation package every adapter annotation lives in. */
    private static final String ANNOTATION_PACKAGE = "dev.daymor.ultimanexus.jvm.annotation.";

    /** The qualified name of the type the probes annotate. */
    private static final String VOUCHER_FQN = "com.example.Voucher";

    /** The messaging direction attribute. */
    private static final String DIRECTION_ATTR = "direction";

    /** The operation-scope attribute shared by messaging and the CLI. */
    private static final String OPERATIONS_ATTR = "operations";

    /** The logical service-name attribute. */
    private static final String SERVICE_ATTR = "service";

    /** The service name the HTTP probe writes. */
    private static final String BILLING_SERVICE = "billing";

    /** The messaging annotation's simple name. */
    private static final String EXPOSE_MESSAGING = "ExposeMessaging";

    /** The GraphQL annotation's simple name. */
    private static final String EXPOSE_GRAPHQL = "ExposeGraphQl";

    /** The blocking REST annotation's simple name. */
    private static final String EXPOSE_REST = "ExposeRest";

    /** The reactive REST annotation's simple name. */
    private static final String EXPOSE_REACTIVE_REST = "ExposeReactiveRest";

    /** The R2DBC persistence annotation's simple name. */
    private static final String PERSIST_R2DBC = "PersistR2dbc";

    /** The jOOQ persistence annotation's simple name. */
    private static final String PERSIST_JOOQ = "PersistJooq";

    /** The AI annotation's simple name. */
    private static final String CALL_AI = "CallAi";

    /** The notification annotation's simple name. */
    private static final String SEND_NOTIFICATION = "SendNotification";

    /** The frontend annotation's simple name. */
    private static final String GENERATE_FRONTEND = "GenerateFrontend";

    /** The AI capability attribute. */
    private static final String CAPABILITY_ATTR = "capability";

    /** The save operation's declared name. */
    private static final String SAVE_OPERATION = "SAVE";

    /** The path the HTTP probe writes. */
    private static final String INVOICES_PATH = "/invoices";

    /** The base path the client probe writes. */
    private static final String CLIENT_BASE_PATH = "/v1";

    /** The gRPC service name the probe writes. */
    private static final String GRPC_SERVICE_NAME = "VoucherService";

    /** The protobuf package the gRPC probe writes. */
    private static final String PROTO_PACKAGE = "com.acme";

    /** The command the CLI probe writes. */
    private static final String CLI_COMMAND = "voucher";

    private static FakeSourceType voucher(final FakeSourceAnnotation... annotations) {

        FakeSourceType type = FakeSourceType.of(VOUCHER_FQN, SourceShape.RECORD, List.of("id"), List.of());

        for (final FakeSourceAnnotation annotation: annotations) {

            type = type.withAnnotation(annotation);
        }
        return type;
    }

    private static FakeSourceAnnotation adapter(final String simpleName) {

        return FakeSourceAnnotation.of(ANNOTATION_PACKAGE + simpleName);
    }

    @Test
    @DisplayName("Should apply the REST and JPA defaults when no adapter is named")
    void shouldApplyConventionalDefaultsWhenNoAdapterNamed() {

        // Act
        final AdapterPlan plan = SourceAdapterPlanReader.resolve(voucher());

        // Assert
        assertThat(plan.inputs()).containsExactly(InputAdapterKind.REST);
        assertThat(plan.outputs()).containsExactly(OutputAdapterKind.JPA);
    }

    @Test
    @DisplayName("Should pair the reactive stack's default input with its R2DBC store")
    void shouldPairReactiveInputWithR2dbcStoreWhenNoAdapterNamed() {

        // Act
        final AdapterPlan plan = SourceAdapterPlanReader.resolve(voucher(), DefaultPersistence.R2DBC);

        // Assert
        assertThat(plan.inputs()).containsExactly(InputAdapterKind.REACTIVE_REST);
        assertThat(plan.outputs()).containsExactly(OutputAdapterKind.R2DBC);
    }

    @Test
    @DisplayName("Should let a named blocking input override the reactive stack default")
    void shouldLetNamedBlockingInputOverrideReactiveStackDefault() {

        // Act
        final AdapterPlan plan
            = SourceAdapterPlanReader.resolve(voucher(adapter(EXPOSE_REST)), DefaultPersistence.R2DBC);

        // Assert
        assertThat(plan.inputs()).containsExactly(InputAdapterKind.REST);
    }

    @Test
    @DisplayName("Should keep a change feed from suppressing the REST default")
    void shouldKeepChangeFeedFromSuppressingRestDefault() {

        // Act
        final AdapterPlan plan = SourceAdapterPlanReader.resolve(voucher(adapter("ExposeStream")));

        // Assert
        assertThat(plan.inputs()).contains(InputAdapterKind.REST, InputAdapterKind.STREAM);
    }

    @Test
    @DisplayName("Should let a named input adapter replace the REST default")
    void shouldLetNamedInputReplaceRestDefault() {

        // Act
        final AdapterPlan plan = SourceAdapterPlanReader.resolve(voucher(adapter(EXPOSE_REACTIVE_REST)));

        // Assert
        assertThat(plan.inputs()).containsExactly(InputAdapterKind.REACTIVE_REST);
    }

    @Test
    @DisplayName("Should let a named output adapter replace the JPA default")
    void shouldLetNamedOutputReplaceJpaDefault() {

        // Act
        final AdapterPlan plan = SourceAdapterPlanReader.resolve(voucher(adapter(PERSIST_JOOQ)));

        // Assert
        assertThat(plan.outputs()).containsExactly(OutputAdapterKind.JOOQ);
        assertThat(plan.inputs()).containsExactly(InputAdapterKind.REST);
    }

    @Test
    @DisplayName("Should carry both messaging directions when none is written")
    void shouldCarryBothMessagingDirectionsByDefault() {

        // Act
        final AdapterPlan plan = SourceAdapterPlanReader.resolve(voucher(adapter(EXPOSE_MESSAGING)));

        // Assert
        assertThat(plan.inputs()).contains(InputAdapterKind.MESSAGING);
        assertThat(plan.outputs()).doesNotContain(OutputAdapterKind.MESSAGING);
    }

    @Test
    @DisplayName("Should carry only the outbound adapter when the direction is outbound")
    void shouldCarryOnlyOutboundWhenDirectionOutbound() {

        // Act
        final AdapterPlan plan
            = SourceAdapterPlanReader.resolve(voucher(adapter(EXPOSE_MESSAGING).with(DIRECTION_ATTR, "OUTBOUND")));

        // Assert
        assertThat(plan.inputs()).doesNotContain(InputAdapterKind.MESSAGING);
        assertThat(plan.outputs()).contains(OutputAdapterKind.MESSAGING);
    }

    @Test
    @DisplayName("Should read the messaging operation scope and bulk-delivery semantic")
    void shouldReadMessagingOperationScopeAndBulkDelivery() {

        // Act
        final AdapterPlan plan = SourceAdapterPlanReader
            .resolve(voucher(adapter(EXPOSE_MESSAGING).with(OPERATIONS_ATTR, List.of(SAVE_OPERATION, "DELETE_BY_ID"))
                .with("bulkDelivery", "BEST_EFFORT")));

        // Assert
        assertThat(plan.messagingOperations()).containsExactly(CrudOperation.SAVE, CrudOperation.DELETE_BY_ID);
        assertThat(plan.bulkDelivery()).isEqualTo(BulkDeliverySemantic.BEST_EFFORT);
    }

    @Test
    @DisplayName("Should ignore an unrecognised operation name rather than fail the round")
    void shouldIgnoreUnrecognisedOperationName() {

        // Act
        final AdapterPlan plan = SourceAdapterPlanReader.resolve(
            voucher(adapter(EXPOSE_MESSAGING).with(OPERATIONS_ATTR, List.of(SAVE_OPERATION, "NOT_AN_OPERATION"))));

        // Assert
        assertThat(plan.messagingOperations()).containsExactly(CrudOperation.SAVE);
    }

    @Test
    @DisplayName("Should read the HTTP service and path alongside the HTTP output")
    void shouldReadHttpServiceAndPath() {

        // Act
        final AdapterPlan plan = SourceAdapterPlanReader
            .resolve(voucher(adapter("CallHttp").with(SERVICE_ATTR, BILLING_SERVICE).with("path", INVOICES_PATH)));

        // Assert
        assertThat(plan.outputs()).containsExactly(OutputAdapterKind.HTTP);
        assertThat(plan.httpService()).isEqualTo(BILLING_SERVICE);
        assertThat(plan.httpPath()).isEqualTo(INVOICES_PATH);
    }

    @Test
    @DisplayName("Should read the AI capability and fall back for an unknown name")
    void shouldReadAiCapabilityAndFallBackForUnknownName() {

        // Act
        final AdapterPlan embedding
            = SourceAdapterPlanReader.resolve(voucher(adapter(CALL_AI).with(CAPABILITY_ATTR, "EMBEDDING")));
        final AdapterPlan unknown
            = SourceAdapterPlanReader.resolve(voucher(adapter(CALL_AI).with(CAPABILITY_ATTR, "NOT_A_CAPABILITY")));

        // Assert
        assertThat(embedding.aiDirective()).isNotNull();
        assertThat(embedding.aiDirective().capability()).isEqualTo(AiCapability.EMBEDDING);
        assertThat(unknown.aiDirective().capability()).isEqualTo(AiCapability.COMPLETION);
    }

    @Test
    @DisplayName("Should default the notification channel to mail when none is written")
    void shouldDefaultNotificationChannelToMail() {

        // Act
        final AdapterPlan plan = SourceAdapterPlanReader.resolve(voucher(adapter(SEND_NOTIFICATION)));

        // Assert
        assertThat(plan.outputs()).containsExactly(OutputAdapterKind.NOTIFICATION);
        assertThat(plan.notificationDirective()).isNotNull();
        assertThat(plan.notificationDirective().channels()).containsExactly(NotificationChannel.MAIL);
    }

    @Test
    @DisplayName("Should read a scalar notification channel as well as an array")
    void shouldReadScalarNotificationChannel() {

        // Act
        final AdapterPlan plan
            = SourceAdapterPlanReader.resolve(voucher(adapter(SEND_NOTIFICATION).with("channels", "SMS")));

        // Assert
        assertThat(plan.notificationDirective().channels()).containsExactly(NotificationChannel.SMS);
    }

    @Test
    @DisplayName("Should read the CLI command and its operation scope")
    void shouldReadCliCommandAndOperationScope() {

        // Act
        final AdapterPlan plan = SourceAdapterPlanReader.resolve(
            voucher(adapter("ExposeCli").with("command", CLI_COMMAND).with(OPERATIONS_ATTR, List.of(SAVE_OPERATION))));

        // Assert
        assertThat(plan.inputs()).contains(InputAdapterKind.CLI);
        assertThat(plan.cliDirective()).isNotNull();
        assertThat(plan.cliDirective().command()).isEqualTo(CLI_COMMAND);
        assertThat(plan.cliDirective().operations()).containsExactly(CrudOperation.SAVE);
    }

    @Test
    @DisplayName("Should default the frontend data access to the service binding")
    void shouldDefaultFrontendDataAccessToService() {

        // Act
        final AdapterPlan plan = SourceAdapterPlanReader.resolve(voucher(adapter(GENERATE_FRONTEND)));

        // Assert
        assertThat(plan.frontendDirective()).isNotNull();
        assertThat(plan.frontendDirective().dataAccess()).isEqualTo("SERVICE");
    }

    @Test
    @DisplayName("Should generate the multiplatform screens unless the frontend turns them off")
    void shouldGenerateFrontendScreensByDefault() {

        // Act
        final AdapterPlan plan = SourceAdapterPlanReader.resolve(voucher(adapter(GENERATE_FRONTEND)));

        // Assert
        assertThat(plan.frontendDirective().screens()).isTrue();
    }

    @Test
    @DisplayName("Should read screens = false as a frontend without screens")
    void shouldReadFrontendScreensTurnedOff() {

        // Act
        final AdapterPlan plan
            = SourceAdapterPlanReader.resolve(voucher(adapter(GENERATE_FRONTEND).with("screens", Boolean.FALSE)));

        // Assert
        assertThat(plan.frontendDirective().screens()).isFalse();
    }

    @Test
    @DisplayName("Should enable the GraphQL subscription field when the toggle is unwritten")
    void shouldEnableGraphQlSubscriptionByDefault() {

        // Act
        final AdapterPlan plan = SourceAdapterPlanReader.resolve(voucher(adapter(EXPOSE_GRAPHQL)));

        // Assert
        assertThat(plan.inputs()).contains(InputAdapterKind.GRAPHQL);
        assertThat(plan.graphQlDirective()).isNotNull();
        assertThat(plan.graphQlDirective().subscription()).isTrue();
    }

    @Test
    @DisplayName("Should honour an explicitly disabled GraphQL subscription")
    void shouldHonourDisabledGraphQlSubscription() {

        // Act
        final AdapterPlan plan
            = SourceAdapterPlanReader.resolve(voucher(adapter(EXPOSE_GRAPHQL).with("subscription", false)));

        // Assert
        assertThat(plan.graphQlDirective().subscription()).isFalse();
    }

    @Test
    @DisplayName("Should read the gRPC service name and protobuf package")
    void shouldReadGrpcServiceNameAndProtoPackage() {

        // Act
        final AdapterPlan plan = SourceAdapterPlanReader.resolve(
            voucher(adapter("ExposeGrpc").with("value", GRPC_SERVICE_NAME).with("protoPackage", PROTO_PACKAGE)));

        // Assert
        assertThat(plan.inputs()).contains(InputAdapterKind.GRPC);
        assertThat(plan.grpcDirective()).isNotNull();
        assertThat(plan.grpcDirective().serviceName()).isEqualTo(GRPC_SERVICE_NAME);
        assertThat(plan.grpcDirective().protoPackage()).isEqualTo(PROTO_PACKAGE);
    }

    @Test
    @DisplayName("Should read the typed client service and base path")
    void shouldReadClientServiceAndBasePath() {

        // Act
        final AdapterPlan plan = SourceAdapterPlanReader.resolve(
            voucher(adapter("GenerateClient").with(SERVICE_ATTR, BILLING_SERVICE).with("basePath", CLIENT_BASE_PATH)));

        // Assert
        assertThat(plan.clientDirective()).isNotNull();
        assertThat(plan.clientDirective().service()).isEqualTo(BILLING_SERVICE);
        assertThat(plan.clientDirective().basePath()).isEqualTo(CLIENT_BASE_PATH);
    }

    @Test
    @DisplayName("Should synthesise no adapter at all when resolving present adapters only")
    void shouldSynthesiseNoAdapterWhenResolvingPresentOnly() {

        // Act
        final AdapterPlan plan = SourceAdapterPlanReader.resolvePresentOnly(voucher(adapter(GENERATE_FRONTEND)));

        // Assert
        assertThat(plan.inputs()).isEmpty();
        assertThat(plan.outputs()).isEmpty();
        assertThat(plan.frontendDirective()).isNotNull();
    }

    @Test
    @DisplayName("Should keep a named adapter when resolving present adapters only")
    void shouldKeepNamedAdapterWhenResolvingPresentOnly() {

        // Act
        final AdapterPlan plan
            = SourceAdapterPlanReader.resolvePresentOnly(voucher(adapter(PERSIST_JOOQ), adapter(EXPOSE_REST)));

        // Assert
        assertThat(plan.inputs()).containsExactly(InputAdapterKind.REST);
        assertThat(plan.outputs()).containsExactly(OutputAdapterKind.JOOQ);
    }

    @Test
    @DisplayName("Should treat the tier-1 controller annotation as a REST input")
    void shouldTreatGenerateControllerAsRestInput() {

        // Act
        final AdapterPlan plan = SourceAdapterPlanReader.resolve(voucher(adapter("GenerateController")));

        // Assert
        assertThat(plan.hasRestInput()).isTrue();
        assertThat(plan.hasJpaOutput()).isTrue();
    }

    @Test
    @DisplayName("Should pair a reactive REST input with an R2DBC store")
    void shouldPairReactiveRestInputWithR2dbcStore() {

        // Act
        final AdapterPlan plan
            = SourceAdapterPlanReader.resolve(voucher(adapter(EXPOSE_REACTIVE_REST), adapter(PERSIST_R2DBC)));

        // Assert
        assertThat(plan.hasReactiveRestInput()).isTrue();
        assertThat(plan.hasRestInput()).isFalse();
        assertThat(plan.hasR2dbcOutput()).isTrue();
        assertThat(plan.isReactive()).isTrue();
    }

    @Test
    @DisplayName("Should let R2DBC replace the JPA default as the relational store")
    void shouldLetR2dbcReplaceJpaAsRelationalStore() {

        // Act
        final AdapterPlan plan = SourceAdapterPlanReader.resolve(voucher(adapter(PERSIST_R2DBC)));

        // Assert
        assertThat(plan.hasR2dbcOutput()).isTrue();
        assertThat(plan.hasJpaOutput()).isFalse();
        assertThat(plan.hasRelationalStore()).isTrue();
        assertThat(plan.hasRestInput()).isTrue();
    }

    @Test
    @DisplayName("Should not report reactive when no reactive adapter is named")
    void shouldNotReportReactiveWhenNoReactiveAdapterNamed() {

        // Act
        final AdapterPlan plan = SourceAdapterPlanReader.resolve(voucher());

        // Assert
        assertThat(plan.isReactive()).isFalse();
        assertThat(plan.hasBlockingOutput()).isTrue();
    }
}
