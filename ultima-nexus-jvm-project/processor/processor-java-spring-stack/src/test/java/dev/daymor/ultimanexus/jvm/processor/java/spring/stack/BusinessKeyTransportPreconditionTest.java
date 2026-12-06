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

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.InputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.schema.BusinessKeyConfig;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceEnvironment;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests proving the transport serving an entity never makes {@link BusinessKeyLookupPrecondition} refuse its
 * business key: only the absence of a relational row to read does.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class BusinessKeyTransportPreconditionTest {

    /** The declared key property. */
    private static final String KEY_FIELD = "code";

    // The lookup is generated for every transport over a relational store; the transport never refuses the key.
    @ParameterizedTest
    @ValueSource(strings = {
        "GRPC", "CLI", "MESSAGING", "GRAPHQL", "REST"
    })
    @DisplayName("Should accept a business key on an entity a non-REST transport serves over a relational store")
    void shouldAcceptBusinessKeyWhenTransportServesRelationalStore(final String transport) {

        // Arrange
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();
        final AdapterPlan served
            = new AdapterPlan(EnumSet.of(InputAdapterKind.valueOf(transport)), EnumSet.of(OutputAdapterKind.JPA));

        // Act
        final boolean honoured = BusinessKeyLookupPrecondition.check(new BusinessKeyConfig(List.of(KEY_FIELD), false),
            served, CheckFixtures.voucher(), environment);

        // Assert
        assertThat(honoured).isTrue();
        assertThat(environment.recorded().errors()).isEmpty();
    }

    @Test
    @DisplayName("Should accept a business key on a reactive messaging entity over R2DBC")
    void shouldAcceptBusinessKeyWhenReactiveMessagingEntityIsOverR2dbc() {

        // Arrange
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();
        final AdapterPlan reactive
            = new AdapterPlan(EnumSet.of(InputAdapterKind.REACTIVE_MESSAGING), EnumSet.of(OutputAdapterKind.R2DBC));

        // Act
        final boolean honoured = BusinessKeyLookupPrecondition.check(new BusinessKeyConfig(List.of(KEY_FIELD), false),
            reactive, CheckFixtures.voucher(), environment);

        // Assert
        assertThat(honoured).isTrue();
    }
}
