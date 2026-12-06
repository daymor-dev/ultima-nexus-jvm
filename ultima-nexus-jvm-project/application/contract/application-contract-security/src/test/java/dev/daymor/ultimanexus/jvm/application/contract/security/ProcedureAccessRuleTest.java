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

package dev.daymor.ultimanexus.jvm.application.contract.security;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link ProcedureAccessRule}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ProcedureAccessRuleTest {

    /** A fully-qualified procedure name. */
    private static final String PROCEDURE = "shop.OrderService/GetOrder";

    /** Role constant. */
    private static final String CLERK = "CLERK";

    @Test
    void shouldGrantAnyAuthenticatedCallerWhenNoRoleIsNamed() {

        final ProcedureAccessRule rule = new ProcedureAccessRule(PROCEDURE, List.of());

        final boolean open = rule.anyAuthenticated();

        assertThat(open).isTrue();
    }

    @Test
    void shouldRequireNamedRoleWhenRolesAreGiven() {

        final ProcedureAccessRule rule = new ProcedureAccessRule(PROCEDURE, List.of(CLERK));

        final boolean open = rule.anyAuthenticated();

        assertThat(open).isFalse();
        assertThat(rule.roles()).containsExactly(CLERK);
    }

    @Test
    void shouldIsolateTheRolesWhenTheSourceListChangesAfterConstruction() {

        final List<String> source = new ArrayList<>(List.of(CLERK));
        final ProcedureAccessRule rule = new ProcedureAccessRule(PROCEDURE, source);

        source.add("AUDITOR");

        assertThat(rule.roles()).containsExactly(CLERK);
        assertThatThrownBy(() -> rule.roles().add("OTHER")).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void shouldRejectBlankProcedureName() {

        assertThatIllegalArgumentException().isThrownBy(() -> new ProcedureAccessRule(" ", List.of()));
    }
}
