/*
 * Copyright (C) 2026 daymor.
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

package dev.daymor.ultimanexus.jvm.application.contract.enrichment;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The request and the result of a reprocess: exactly one way to name the rows, reverted rows only by explicit flag,
 * counts that cannot be negative.
 */
@DisplayName("ReprocessRequest and ReprocessResult")
class ReprocessContractTest {

    /** A row. */
    private static final String ROW = "42";

    @Test
    @DisplayName("should leave reverted rows alone by default and include them only by the explicit flag")
    void shouldLeaveRevertedRowsAloneUnlessTheFlagIsSet() {

        assertThat(ReprocessRequest.ofIds(List.of(ROW)).includeReverted()).isFalse();
        assertThat(ReprocessRequest.all(null).includeReverted()).isFalse();
        assertThat(ReprocessRequest.ofIds(List.of(ROW)).includingReverted().includeReverted()).isTrue();
        assertThat(ReprocessRequest.all(ROW).includingReverted().after()).isEqualTo(ROW);
    }

    @Test
    @DisplayName("should refuse a request naming rows and all, neither, or a cursor with named rows")
    void shouldRefuseRequestThatDoesNotNameTheRowsInExactlyOneWay() {

        assertThatThrownBy(() -> new ReprocessRequest(List.of(ROW), true, null, false))
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new ReprocessRequest(null, false, null, false))
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new ReprocessRequest(List.of(ROW), false, ROW, false))
            .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("should keep a copy of the identifiers")
    void shouldCopyTheIdentifiers() {

        final List<String> given = new ArrayList<>(List.of(ROW));
        final ReprocessRequest request = ReprocessRequest.ofIds(given);

        given.add("43");

        assertThat(request.ids()).containsExactly(ROW);
        assertThatThrownBy(() -> request.ids().add("44")).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    @DisplayName("should refuse a negative count and describe an empty request")
    void shouldRefuseNegativeCounts() {

        assertThatThrownBy(() -> new ReprocessResult(ReprocessResult.Reason.QUEUED, -1, 0, 0, 0, null, null))
            .isInstanceOf(IllegalArgumentException.class);
        assertThat(ReprocessResult.nothingToDo(2))
            .isEqualTo(new ReprocessResult(ReprocessResult.Reason.NOTHING_TO_DO, 0, 0, 2, 0, null, null));
    }

    @Test
    @DisplayName("should offer no reprocessing unless a source says so")
    void shouldOfferNoReprocessingByDefault() {

        final ClassLoader loader = Thread.currentThread().getContextClassLoader();
        final Class<?>[] types = {
            EnrichmentSource.class
        };
        final Object proxy = Proxy.newProxyInstance(loader, types, InvocationHandler::invokeDefault);

        @SuppressWarnings("unchecked")
        final EnrichmentSource<String, NoContext, String, String> source
            = (EnrichmentSource<String, NoContext, String, String>) proxy;

        final Optional<Reprocessing<String>> offered = source.reprocessing();

        assertThat(offered).isEmpty();
    }
}
