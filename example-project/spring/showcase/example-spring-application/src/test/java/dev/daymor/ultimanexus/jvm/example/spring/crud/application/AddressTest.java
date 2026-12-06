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

package dev.daymor.ultimanexus.jvm.example.spring.crud.application;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit test for the {@link Address} value object, covering the
 * canonical constructor's zip-code validation invariant.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class AddressTest {

    /** Sample street used across the address fixtures. */
    private static final String STREET = "1 Main St";

    /** Sample city used across the address fixtures. */
    private static final String CITY = "Townsville";

    /** Valid five-digit zip code accepted by the invariant. */
    private static final String VALID_ZIP = "12345";

    /** Fragment asserted in every rejection message. */
    private static final String ERROR_FRAGMENT = "5 digits";

    @Test
    void shouldAcceptFiveDigitZipCode() {

        final Address address = new Address(STREET, CITY, VALID_ZIP);

        assertThat(address.zipCode()).isEqualTo(VALID_ZIP);
    }

    @Test
    void shouldAcceptNullZipCode() {

        final Address address = new Address(STREET, CITY, null);

        assertThat(address.zipCode()).isNull();
    }

    @Test
    void shouldRejectZipCodeWithFewerThanFiveDigits() {

        assertThatThrownBy(() -> new Address(STREET, CITY, "1234")).isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining(ERROR_FRAGMENT);
    }

    @Test
    void shouldRejectZipCodeContainingNonDigits() {

        assertThatThrownBy(() -> new Address(STREET, CITY, "12a45")).isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining(ERROR_FRAGMENT);
    }
}
