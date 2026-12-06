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

import java.util.EnumSet;
import java.util.List;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.GrpcOperation;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.GrpcDirective;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies the service and messages {@link GrpcProtoRenderer} declares.
 *
 * <p>
 * The field-level type and naming rules are covered separately by
 * {@link GrpcProtoFieldRenderingTest}.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class GrpcProtoRendererTest {

    /** The declaration opening the generated service. */
    private static final String SERVICE_DECLARATION = "service OrderService {";

    /** The rendered identifier field of the entity message. */
    private static final String ID_FIELD_LINE = "  string id = 1;";

    @Test
    void shouldDeclareProto3AndTheJavaPackageWhenRendered() {

        final String proto = render(GrpcFixtures.fullPlan());

        assertThat(proto).contains("syntax = \"proto3\";")
            .contains("package " + GrpcFixtures.PACKAGE_NAME + ';')
            .contains("option java_multiple_files = true;")
            .contains("option java_package = \"" + GrpcFixtures.PACKAGE_NAME + ".grpc\";");
    }

    @Test
    void shouldDeclareTheEntityMessageWithItsIdentifierWhenRendered() {

        final String proto = render(GrpcFixtures.fullPlan());

        assertThat(proto).contains("message Order {").contains(ID_FIELD_LINE);
    }

    @Test
    void shouldStreamTheCollectionReadWhenRendered() {

        final String proto = render(GrpcFixtures.fullPlan());

        // Streaming lets the server emit rows as they are read rather than materialising the whole page.
        assertThat(proto).contains("rpc ListOrders (ListOrdersRequest) returns (stream ListOrdersResponse) {}");
    }

    @Test
    void shouldDeclareTheUnaryProceduresWhenRendered() {

        final String proto = render(GrpcFixtures.fullPlan());

        assertThat(proto).contains("rpc GetOrder (GetOrderRequest) returns (GetOrderResponse) {}")
            .contains("rpc CreateOrder (CreateOrderRequest) returns (CreateOrderResponse) {}")
            .contains("rpc UpdateOrder (UpdateOrderRequest) returns (UpdateOrderResponse) {}")
            .contains("rpc DeleteOrder (DeleteOrderRequest) returns (DeleteOrderResponse) {}");
    }

    @Test
    void shouldWrapEveryResponseInItsOwnMessageWhenRendered() {

        final String proto = render(GrpcFixtures.fullPlan());

        // Wrapping is what lets a later version add a field without changing the procedure signature.
        assertThat(proto).contains("message GetOrderResponse {").contains("  Order entity = 1;");
    }

    @Test
    void shouldReportTheDeleteOutcomeAsBooleanWhenRendered() {

        final String proto = render(GrpcFixtures.fullPlan());

        assertThat(proto).contains("message DeleteOrderResponse {").contains("  bool deleted = 1;");
    }

    @Test
    void shouldWithholdTheWriteProceduresWhenScopedToReadsOnly() {

        final GrpcDirective readsOnly
            = new GrpcDirective("", "", EnumSet.of(GrpcOperation.FIND_BY_ID, GrpcOperation.FIND_ALL));

        final String proto = render(GrpcFixtures.planOf(readsOnly));

        assertThat(proto).contains("rpc GetOrder").doesNotContain("rpc CreateOrder").doesNotContain("rpc DeleteOrder");
    }

    @Test
    void shouldUseTheConfiguredServiceNameWhenPresent() {

        final GrpcDirective renamed = new GrpcDirective("PurchaseOrders", "", EnumSet.noneOf(GrpcOperation.class));

        final String proto = render(GrpcFixtures.planOf(renamed));

        assertThat(proto).contains("service PurchaseOrders {").doesNotContain(SERVICE_DECLARATION);
    }

    @Test
    void shouldUseTheConfiguredProtoPackageWhenPresent() {

        final GrpcDirective repackaged = new GrpcDirective("", "acme.orders.v1", EnumSet.noneOf(GrpcOperation.class));

        final String proto = render(GrpcFixtures.planOf(repackaged));

        assertThat(proto).contains("package acme.orders.v1;")
            .contains("option java_package = \"acme.orders.v1.grpc\";");
    }

    @Test
    void shouldKeepTheMessagePackageDistinctWhenThePackageAlreadyEndsInGrpc() {

        final GrpcDirective nested = new GrpcDirective("", "acme.orders.grpc", EnumSet.noneOf(GrpcOperation.class));

        final String proto = render(GrpcFixtures.planOf(nested));

        // The suffix still applies: the generated message is named after the source record, so collapsing
        // the two packages into one would put two classes of the same name side by side.
        assertThat(proto).contains("option java_package = \"acme.orders.grpc.grpc\";");
    }

    @Test
    void shouldDeclareTheBatchAsClientStreamingWhenBulkIsEnabled() {

        final String proto
            = new GrpcProtoRenderer(GrpcFixtures.metadata(GrpcFixtures.fullPlan(), List.of()), BulkConfig.defaults())
                .render();

        // The stream keyword on the REQUEST side is what makes the caller able to push rows one at a
        // time instead of building one enormous message.
        assertThat(proto).contains("rpc ImportOrders (stream ImportOrdersRequest) returns (ImportOrdersResponse) {}")
            .contains("int32 succeeded = 1;")
            .contains("int32 failed = 2;");
    }

    @Test
    void shouldWithholdTheBatchWhenBulkIsDisabled() {

        final String proto = render(GrpcFixtures.fullPlan());

        // Declaring the rpc with no bulk use case behind it would publish a procedure that cannot work.
        assertThat(proto).doesNotContain("ImportOrders");
    }

    private static String render(final AdapterPlan plan) {

        return new GrpcProtoRenderer(GrpcFixtures.metadata(plan, List.of())).render();
    }
}
