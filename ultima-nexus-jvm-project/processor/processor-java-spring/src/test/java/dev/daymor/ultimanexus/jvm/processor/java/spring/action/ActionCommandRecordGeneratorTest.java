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

package dev.daymor.ultimanexus.jvm.processor.java.spring.action;

import java.util.List;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.action.ActionDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.action.ActionEndpoint;
import dev.daymor.ultimanexus.jvm.processor.common.action.ActionShape;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ActionCommandRecordGenerator} verifying the
 * emitted command-record shape across action shapes.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ActionCommandRecordGeneratorTest {

    /** Sample package the entity lives in. */
    private static final String PACKAGE = "com.example.order";

    /** Canonical processor name. */
    private static final String PROCESSOR_NAME = "test.Processor";

    /** The {@code UUID} id type used across the instance-action tests. */
    private static final ClassName UUID_TYPE = ClassName.get("java.util", "UUID");

    /** The {@code POST} HTTP method reused across endpoints. */
    private static final String POST = "POST";

    /** The sample entity simple name reused across return types. */
    private static final String ORDER = "Order";

    /** The expected nullable id component reused across instance-action assertions. */
    private static final String NULLABLE_ID = "@Nullable UUID id";

    private static ActionEndpoint endpoint(final String path) {

        return new ActionEndpoint(path, POST, "", List.of(), false, "", "AUTO");
    }

    @Test
    void shouldEmitIdAndParamComponentsForInstanceAction() {

        final String verb = "ship";
        final ActionDescriptor ship = ActionDescriptor.of(verb, ActionShape.SELF_MUTATION,
            List.of(new ActionDescriptor.Parameter("trackingNumber", ClassName.get(String.class))),
            ClassName.get(PACKAGE, ORDER), endpoint(verb));

        final String source
            = new ActionCommandRecordGenerator(PACKAGE, "OrderShipCommand", UUID_TYPE, ship, PROCESSOR_NAME)
                .renderSource();

        assertThat(source).contains("package " + PACKAGE + ";")
            .contains("public record OrderShipCommand(")
            .contains(NULLABLE_ID)
            .contains("String trackingNumber")
            .contains("import java.util.UUID;")
            .contains("import org.jspecify.annotations.Nullable;");
    }

    @Test
    void shouldEmitOnlyIdComponentForZeroParameterAction() {

        final String verb = "close";
        final ActionDescriptor close
            = ActionDescriptor.of(verb, ActionShape.VOID, List.of(), TypeName.VOID, endpoint(verb));

        final String source
            = new ActionCommandRecordGenerator(PACKAGE, "OrderCloseCommand", UUID_TYPE, close, PROCESSOR_NAME)
                .renderSource();

        assertThat(source).contains("public record OrderCloseCommand(").contains(NULLABLE_ID).doesNotContain(",");
    }

    @Test
    void shouldOmitIdComponentForStaticFactory() {

        final ActionDescriptor createDraft = ActionDescriptor.of("createDraft", ActionShape.STATIC_FACTORY,
            List.of(new ActionDescriptor.Parameter("reference", ClassName.get(String.class))),
            ClassName.get(PACKAGE, ORDER), endpoint("create-draft"));

        final String source
            = new ActionCommandRecordGenerator(PACKAGE, "OrderCreateDraftCommand", null, createDraft, PROCESSOR_NAME)
                .renderSource();

        assertThat(source).contains("public record OrderCreateDraftCommand(")
            .contains("String reference")
            .doesNotContain("id")
            .doesNotContain("@Nullable");
    }

    @Test
    void shouldEmitFilterComponentForBulkAction() {

        final String verb = "cancel";
        final ActionDescriptor cancel = ActionDescriptor.of(verb, ActionShape.BULK_MUTATION, List.of(),
            ClassName.get(PACKAGE, ORDER), endpoint(verb));

        final String source
            = new ActionCommandRecordGenerator(PACKAGE, "OrderCancelCommand", null, cancel, PROCESSOR_NAME)
                .renderSource();

        assertThat(source).contains("public record OrderCancelCommand(")
            .contains("FilterRequest filter")
            .contains("import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;")
            .doesNotContain("UUID id");
    }
}
