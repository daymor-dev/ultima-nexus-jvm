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

import java.util.UUID;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link ReplaceIdentity}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ReplaceIdentityTest {

    /** The entity named in the message. */
    private static final String ENTITY = "Company";

    @Test
    void shouldAcceptWhenTheRepresentationOmitsItsId() {

        assertThatCode(() -> ReplaceIdentity.require(UUID.randomUUID(), null, ENTITY)).doesNotThrowAnyException();
    }

    @Test
    void shouldAcceptWhenTheRepresentationCarriesTheAddressedId() {

        final UUID id = UUID.randomUUID();

        assertThatCode(() -> ReplaceIdentity.require(id,
            new UUID(id.getMostSignificantBits(), id.getLeastSignificantBits()), ENTITY)).doesNotThrowAnyException();
    }

    @Test
    void shouldRefuseWhenTheRepresentationCarriesAnotherId() {

        assertThatThrownBy(() -> ReplaceIdentity.require(UUID.randomUUID(), UUID.randomUUID(), ENTITY))
            .isInstanceOf(InvalidInputException.class)
            .hasMessageContaining("different ID")
            .hasMessageContaining(ENTITY);
    }

    @Test
    void shouldReportWhetherTheRepresentationNamesAnotherResource() {

        final UUID id = UUID.randomUUID();

        assertThat(ReplaceIdentity.refuses(id, UUID.randomUUID())).isTrue();
        assertThat(ReplaceIdentity.refuses(id, null)).isFalse();
        assertThat(ReplaceIdentity.refuses(id, id)).isFalse();
    }
}
