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

package dev.daymor.ultimanexus.jvm.application.contract.graphql;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ConnectionRequest}, covering the page-size
 * clamping that bounds an unbounded query.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ConnectionRequestTest {

    /** A cursor standing in for any opaque position. */
    private static final String CURSOR = "b3JkZXI6MQ";

    /** A page size small enough to pass through unclamped. */
    private static final int SMALL_PAGE = 5;

    @Test
    void shouldApplyTheDefaultSizeWhenNoneRequested() {

        final ConnectionRequest request = ConnectionRequest.forward(null, null);

        final int size = request.resolvedSize();

        assertThat(size).isEqualTo(ConnectionRequest.DEFAULT_PAGE_SIZE);
    }

    @Test
    void shouldClampTheSizeWhenMoreThanTheMaximumRequested() {

        final ConnectionRequest request = ConnectionRequest.forward(ConnectionRequest.MAX_PAGE_SIZE * 10, null);

        final int size = request.resolvedSize();

        // An unbounded page is the standard GraphQL denial-of-service vector, so the ceiling must hold here rather
        // than in each transport.
        assertThat(size).isEqualTo(ConnectionRequest.MAX_PAGE_SIZE);
    }

    @Test
    void shouldApplyTheDefaultSizeWhenNonPositiveSizeRequested() {

        final ConnectionRequest request = ConnectionRequest.forward(0, null);

        final int size = request.resolvedSize();

        assertThat(size).isEqualTo(ConnectionRequest.DEFAULT_PAGE_SIZE);
    }

    @Test
    void shouldReportBackwardWhenBackwardArgumentSupplied() {

        final ConnectionRequest request = ConnectionRequest.backward(SMALL_PAGE, CURSOR);

        assertThat(request.isBackward()).isTrue();
        assertThat(request.resolvedCursor()).isEqualTo(CURSOR);
        assertThat(request.resolvedSize()).isEqualTo(SMALL_PAGE);
    }

    @Test
    void shouldReportForwardWhenOnlyForwardArgumentsSupplied() {

        final ConnectionRequest request = ConnectionRequest.forward(SMALL_PAGE, CURSOR);

        assertThat(request.isBackward()).isFalse();
        assertThat(request.resolvedCursor()).isEqualTo(CURSOR);
    }
}
