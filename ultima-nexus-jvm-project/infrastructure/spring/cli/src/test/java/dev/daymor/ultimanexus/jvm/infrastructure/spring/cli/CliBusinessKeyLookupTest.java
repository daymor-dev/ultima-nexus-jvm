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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.cli;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.LinkedHashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import dev.daymor.ultimanexus.jvm.adapter.serializer.BaseSerializer;
import dev.daymor.ultimanexus.jvm.application.contract.event.InboundTenantBinder;
import dev.daymor.ultimanexus.jvm.application.exception.NotFoundException;
import dev.daymor.ultimanexus.jvm.application.port.input.readable.InputPortFindByBusinessKey;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.mock;

/**
 * Unit tests for {@link CliBusinessKeyLookup}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
class CliBusinessKeyLookupTest {

    /** The key a one-property lookup names. */
    private static final String CODE = "CR-1";

    /** The JSON the serializer prints for the found row. */
    private static final String JSON = "{\"code\":\"CR-1\"}";

    /** The tenant the command runs as. */
    private static final String TENANT = "acme";

    /** The second property of a compound key. */
    private static final int SERIAL = 7;

    /** The row the use case finds. */
    private static final Object ROW = new Object();

    /** Serializes the found row. */
    @Mock
    private BaseSerializer<String> serializer;

    /** The lookup use case. */
    @Mock
    private InputPortFindByBusinessKey<String, Object> port;

    /** The binder re-establishing tenant and principal. */
    @Mock
    private InboundTenantBinder tenantBinder;

    /** The scope the binder opens: a mock of the resource the code under test must release. */
    @Mock
    private InboundTenantBinder.Scope scope;

    /** What the command prints. */
    private final StringWriter out = new StringWriter();

    /** What the command reports on the error stream. */
    private final StringWriter err = new StringWriter();

    @Test
    void shouldPrintTheFoundRowAsOneLineAndExitZero() {

        given(tenantBinder.bind(TENANT)).willReturn(mock(InboundTenantBinder.Scope.class));
        given(port.findByBusinessKey(CODE)).willReturn(ROW);
        given(serializer.serialize(ROW)).willReturn(JSON);

        final int exitCode = lookup().run(CODE, TENANT, new PrintWriter(out), new PrintWriter(err));

        assertThat(exitCode).isZero();
        assertThat(out).hasToString(JSON + System.lineSeparator());
        assertThat(err.toString()).isEmpty();
    }

    @Test
    void shouldRunTheLookupInsideTheTenantAndPrincipalScope() {

        given(tenantBinder.bind(TENANT)).willReturn(scope);
        given(port.findByBusinessKey(CODE)).willReturn(ROW);
        given(serializer.serialize(ROW)).willReturn(JSON);

        lookup().run(CODE, TENANT, new PrintWriter(out), new PrintWriter(err));

        // The scope is what confines an owned or tenant-scoped read, so it must be bound and released.
        then(tenantBinder).should().bind(TENANT);
        then(scope).should().close();
    }

    @Test
    void shouldExitWithNotFoundAndNoOutputWhenNoVisibleRowHoldsTheKey() {

        given(tenantBinder.bind(TENANT)).willReturn(mock(InboundTenantBinder.Scope.class));
        given(port.findByBusinessKey(CODE)).willThrow(new NotFoundException(Object.class, CODE));

        final int exitCode = lookup().run(CODE, TENANT, new PrintWriter(out), new PrintWriter(err));

        assertThat(exitCode).isEqualTo(CliBusinessKeyLookup.NOT_FOUND_EXIT_CODE);
        assertThat(out.toString()).isEmpty();
        assertThat(err).hasToString(CliBusinessKeyLookup.NOT_FOUND_MESSAGE + System.lineSeparator());
    }

    @Test
    void shouldNotNameTheKeyOrTheReasonWhenNoVisibleRowHoldsTheKey() {

        given(tenantBinder.bind(TENANT)).willReturn(mock(InboundTenantBinder.Scope.class));
        given(port.findByBusinessKey(CODE)).willThrow(new NotFoundException(Object.class, CODE));

        lookup().run(CODE, TENANT, new PrintWriter(out), new PrintWriter(err));

        // A hidden row must read as an absent one: the line carries nothing that would tell them apart.
        assertThat(err.toString()).doesNotContain(CODE).doesNotContain(TENANT);
    }

    @Test
    void shouldHandOrderedMapOfCompoundKeyToUseCase() {

        final Map<String, Object> key = new LinkedHashMap<>();
        key.put("region", "EU");
        key.put("serial", SERIAL);
        final InputPortFindByBusinessKey<Map<String, Object>, Object> compound = mockCompound();
        given(tenantBinder.bind(null)).willReturn(mock(InboundTenantBinder.Scope.class));
        given(compound.findByBusinessKey(key)).willReturn(ROW);
        given(serializer.serialize(ROW)).willReturn(JSON);

        final int exitCode = new CliBusinessKeyLookup<>(serializer, compound, tenantBinder).run(key, null,
            new PrintWriter(out), new PrintWriter(err));

        assertThat(exitCode).isZero();
        then(compound).should().findByBusinessKey(key);
    }

    @Test
    void shouldLetFailureOtherThanNotFoundEscape() {

        given(tenantBinder.bind(TENANT)).willReturn(mock(InboundTenantBinder.Scope.class));
        given(port.findByBusinessKey(CODE)).willThrow(new IllegalStateException("store down"));

        // Only an absent row is a quiet exit code; a broken store must not read as "no such row".
        assertThatThrownBy(() -> lookup().run(CODE, TENANT, new PrintWriter(out), new PrintWriter(err)))
            .isInstanceOf(IllegalStateException.class);
    }

    private CliBusinessKeyLookup<String, Object> lookup() {

        return new CliBusinessKeyLookup<>(serializer, port, tenantBinder);
    }

    @SuppressWarnings("unchecked")
    private static InputPortFindByBusinessKey<Map<String, Object>, Object> mockCompound() {

        return mock(InputPortFindByBusinessKey.class);
    }
}
