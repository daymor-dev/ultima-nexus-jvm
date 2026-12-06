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

package dev.daymor.ultimanexus.jvm.application.contract.writable;

import java.util.Set;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link WritableFields}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class WritableFieldsTest {

    /** A property the caller may write. */
    private static final String NOTE = "note";

    /** A property only the server writes. */
    private static final String STATUS = "status";

    @Test
    void shouldAcceptSelectionOfFieldsTheServerDoesNotOwn() {

        assertThatCode(() -> WritableFields.require(Set.of("revokedAt", NOTE), Set.of(STATUS)))
            .doesNotThrowAnyException();
    }

    @Test
    void shouldRefuseEmptySelection() {

        assertThatThrownBy(() -> WritableFields.require(Set.of(), Set.of())).isInstanceOf(InvalidInputException.class)
            .hasMessageContaining("at least one field");
    }

    @Test
    void shouldRefuseSelectionNamingServerOwnedField() {

        assertThatThrownBy(() -> WritableFields.require(Set.of(NOTE, STATUS), Set.of(STATUS)))
            .isInstanceOf(InvalidInputException.class)
            .hasMessageContaining("'status'");
    }
}
