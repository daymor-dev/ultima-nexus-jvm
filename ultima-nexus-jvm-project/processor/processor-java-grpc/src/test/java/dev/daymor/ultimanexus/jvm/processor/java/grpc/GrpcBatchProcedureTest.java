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

package dev.daymor.ultimanexus.jvm.processor.java.grpc;

import java.util.List;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkConfig;
import dev.daymor.ultimanexus.jvm.processor.common.spi.TransportBindingExtensions;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the client-streaming batch procedure
 * {@link GrpcServiceClassGenerator} emits.
 *
 * <p>
 * The batch procedure exists only for an entity whose bulk surface
 * enables the batch create — publishing it otherwise would declare an
 * {@code rpc} with no use case behind it.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class GrpcBatchProcedureTest {

    /** The processor name forwarded to {@code @Generated}. */
    private static final String PROCESSOR = "com.example.StackProcessor";

    @Test
    void shouldReturnTheRequestObserverWhenTheBatchIsPublished() {

        final String source = withBulk();

        // A client-streaming procedure takes only the response sink and hands back the sink gRPC
        // feeds rows to — the signature differs from every other procedure's.
        assertThat(source).contains("public StreamObserver<ImportOrdersRequest> importOrders(")
            .contains("final StreamObserver<ImportOrdersResponse> responseObserver)");
    }

    @Test
    void shouldApplyTheWholeBatchOnceWhenTheCallerHalfCloses() {

        final String source = withBulk();

        // One saveAll for the collected rows is what preserves the single-policy, single-transaction
        // guarantee that distinguishes a bulk write from a loop of single writes.
        assertThat(source).contains("GrpcBatchCollector.collecting(responseObserver, rows -> {")
            .contains("service.saveAll(new BulkRequest<>(rows, null, null, null), bulkProperties.toBulkLimits())");
    }

    @Test
    void shouldAnswerWithTheOutcomeCountsWhenTheBatchCompletes() {

        final String source = withBulk();

        assertThat(source).contains("setSucceeded(outcome.successCount())")
            .contains("setFailed(outcome.failureCount())");
    }

    @Test
    void shouldTakeTheConfiguredLimitsWhenTheBatchIsPublished() {

        final String source = withBulk();

        assertThat(source).contains("private final BulkProperties bulkProperties;")
            .contains("public OrderGrpcService(final OrderService service, final BulkProperties bulkProperties,")
            .contains("final Validator validator)");
    }

    @Test
    void shouldWithholdTheBatchWhenTheEntityHasNoBulkSurface() {

        final String source = withoutBulk();

        // Declaring the procedure without a bulk use case behind it would publish an rpc that cannot work.
        assertThat(source).doesNotContain("importOrders")
            .doesNotContain("BulkProperties")
            .doesNotContain("GrpcBatchCollector");
    }

    @Test
    void shouldConvertEachStreamedRowWhenCollecting() {

        final String source = withBulk();

        // The row conversion lives in a method because the lambda has nowhere to put an inline builder, and
        // each row is validated as a create, as the REST bulk create validates it.
        assertThat(source)
            .contains("request -> BeanValidation.validated(validator, "
                + "toModel(request.getEntity()), Default.class, RequiredOnCreate.class)")
            .contains("private static OrderEntity toModel(");
    }

    @Test
    void shouldGuardTheEmptyDefaultWhenConvertingTheRow() {

        final String source = withBulk();

        // protobuf reports an unset string as empty, so an unguarded write would clear the field.
        assertThat(source).contains("if (!payload.getReference().isEmpty())")
            .contains("model.reference(payload.getReference())");
    }

    private static String withBulk() {

        return new GrpcServiceClassGenerator(
            GrpcFixtures.metadata(GrpcFixtures.fullPlan(), List.of(GrpcFixtures.scalarProperty())), PROCESSOR,
            TransportBindingExtensions.empty(), BulkConfig.defaults(), GrpcWireShape.entity()).generate().toString();
    }

    private static String withoutBulk() {

        return new GrpcServiceClassGenerator(
            GrpcFixtures.metadata(GrpcFixtures.fullPlan(), List.of(GrpcFixtures.scalarProperty())), PROCESSOR,
            TransportBindingExtensions.empty(), BulkConfig.disabled(), GrpcWireShape.entity()).generate().toString();
    }
}
