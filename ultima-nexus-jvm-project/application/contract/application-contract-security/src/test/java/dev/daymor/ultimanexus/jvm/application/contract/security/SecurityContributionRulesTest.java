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
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link SecurityContributionRules}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class SecurityContributionRulesTest {

    /** Role constant. */
    private static final String ADMIN = "ADMIN";

    /** Role constant. */
    private static final String USER = "USER";

    /** Role added to a list after construction, used to prove defensive-copy + unmodifiable contracts. */
    private static final String OTHER = "OTHER";

    @Test
    void shouldAcceptEmptyRoleLists() {

        final SecurityContributionRules rules = new SecurityContributionRules(List.of(), List.of(), List.of(), true);

        assertThat(rules.readRoles()).isEmpty();
        assertThat(rules.writeRoles()).isEmpty();
        assertThat(rules.deleteRoles()).isEmpty();
        assertThat(rules.requiresAuthentication()).isTrue();
    }

    @Test
    void shouldRejectNullReadRoles() {

        assertThatNullPointerException()
            .isThrownBy(() -> new SecurityContributionRules(null, List.of(), List.of(), true))
            .withMessageContaining("readRoles");
    }

    @Test
    void shouldRejectNullWriteRoles() {

        assertThatNullPointerException()
            .isThrownBy(() -> new SecurityContributionRules(List.of(), null, List.of(), true))
            .withMessageContaining("writeRoles");
    }

    @Test
    void shouldRejectNullDeleteRoles() {

        assertThatNullPointerException()
            .isThrownBy(() -> new SecurityContributionRules(List.of(), List.of(), null, true))
            .withMessageContaining("deleteRoles");
    }

    @Test
    void shouldDefensivelyCopyMutableSource() {

        final List<String> mutable = new ArrayList<>();
        mutable.add(ADMIN);
        final SecurityContributionRules rules = new SecurityContributionRules(List.of(), mutable, List.of(), true);

        mutable.add(USER);

        assertThat(rules.writeRoles()).containsExactly(ADMIN);
    }

    @Test
    void shouldReturnUnmodifiableLists() {

        final SecurityContributionRules rules
            = new SecurityContributionRules(List.of(USER), List.of(ADMIN), List.of(), true);

        assertThatThrownBy(() -> rules.readRoles().add(OTHER)).isInstanceOf(UnsupportedOperationException.class);
        assertThatThrownBy(() -> rules.writeRoles().add(OTHER)).isInstanceOf(UnsupportedOperationException.class);
        assertThatThrownBy(() -> rules.deleteRoles().add(OTHER)).isInstanceOf(UnsupportedOperationException.class);
    }
}
