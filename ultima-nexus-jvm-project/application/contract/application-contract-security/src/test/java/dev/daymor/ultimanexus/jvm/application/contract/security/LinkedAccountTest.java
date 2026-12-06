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

import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link LinkedAccount}: the typed read of the account object a linker attached.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class LinkedAccountTest {

    /** The id of the account in these tests. */
    private static final String ID = "account-1";

    /** The principal every linked account in these tests carries. */
    private static final Principal PRINCIPAL = new Principal(ID, "Ada", Set.of("USER"), Map.of());

    /** The account object the linker attaches. */
    private static final Account ACCOUNT = new Account(ID);

    @Test
    void shouldReadAttachedAccountAsItsType() {

        final LinkedAccount linked = LinkedAccount.of(PRINCIPAL, ACCOUNT);

        assertThat(linked.principal()).isEqualTo(PRINCIPAL);
        assertThat(linked.account(Account.class)).containsSame(ACCOUNT);
    }

    @Test
    void shouldReadNothingWhenTypeDoesNotMatch() {

        final LinkedAccount linked = LinkedAccount.of(PRINCIPAL, ACCOUNT);

        assertThat(linked.account(String.class)).isEmpty();
    }

    @Test
    void shouldReadNothingWhenNoAccountIsAttached() {

        final LinkedAccount linked = LinkedAccount.of(PRINCIPAL);

        assertThat(linked.account()).isNull();
        assertThat(linked.account(Account.class)).isEmpty();
    }

    @Test
    void shouldRejectMissingPrincipal() {

        assertThatThrownBy(() -> LinkedAccount.of(null)).isInstanceOf(NullPointerException.class);
    }

    /**
     * The application's own account representation in these tests.
     *
     * @param id The account's id.
     */
    private record Account(String id) {}
}
