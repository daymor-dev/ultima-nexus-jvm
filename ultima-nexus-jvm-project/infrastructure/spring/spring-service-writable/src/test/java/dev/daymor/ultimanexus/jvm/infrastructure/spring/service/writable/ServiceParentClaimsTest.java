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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.service.writable;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.exception.NotFoundException;
import dev.daymor.ultimanexus.jvm.application.exception.RowOwnershipViolationException;
import dev.daymor.ultimanexus.jvm.application.port.output.writable.OutputPortWritableParent;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for the parent an entity owned through its parent is written under.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ServiceParentClaimsTest {

    /** The parent the caller may write. */
    private static final String WRITABLE = "writable-parent";

    /** The parent the caller may only read, or that does not exist. */
    private static final String FOREIGN = "foreign-parent";

    /** Answers that the caller may write one parent and no other. */
    private static final OutputPortWritableParent PARENTS = WRITABLE::equals;

    /** Resolves every claim by asking the port which parent the model names. */
    private static final ServiceParentClaims<Row> CLAIMS = new ServiceParentClaims<>() {

        @Override
        public @Nullable Object parentIdOf(final Row model) {

            return model.parent();
        }

        @Override
        public OutputPortWritableParent getOutputPortWritableParent() {

            return PARENTS;
        }

        @Override
        public String getParentName() {

            return "Parent";
        }

        @Override
        public String getModelName() {

            return "Row";
        }
    };

    @Test
    void shouldAcceptRowNamingWritableParent() {

        final Row row = new Row(WRITABLE);

        assertThat(CLAIMS.claimed(row)).isSameAs(row);
    }

    @Test
    void shouldAnswerNotFoundForUnwritableParent() {

        assertThatThrownBy(() -> CLAIMS.claimed(new Row(FOREIGN))).isInstanceOf(NotFoundException.class);
    }

    @Test
    void shouldRefuseRowNamingNoParent() {

        assertThatThrownBy(() -> CLAIMS.claimed(new Row(null))).isInstanceOf(RowOwnershipViolationException.class);
    }

    @Test
    void shouldCallLoadedRowWritableOnlyWhenItsParentIs() {

        assertThat(CLAIMS.writable(new Row(WRITABLE))).isTrue();
        assertThat(CLAIMS.writable(new Row(FOREIGN))).isFalse();
        assertThat(CLAIMS.writable(new Row(null))).isFalse();
    }

    private record Row(@Nullable String parent) {}
}
