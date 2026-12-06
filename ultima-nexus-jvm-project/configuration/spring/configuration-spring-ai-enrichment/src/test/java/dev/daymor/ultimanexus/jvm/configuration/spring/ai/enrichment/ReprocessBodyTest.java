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

package dev.daymor.ultimanexus.jvm.configuration.spring.ai.enrichment;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.enrichment.ReprocessRequest;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * What a reprocess body turns into: one way to name the rows, reverted rows only by explicit flag.
 */
@DisplayName("ReprocessBody")
class ReprocessBodyTest {

    /** A row. */
    private static final String ROW = "42";

    @Test
    @DisplayName("should ask for the named rows and leave reverted rows out when no flag is given")
    void shouldLeaveRevertedRowsOutByDefault() {

        final Optional<ReprocessRequest> request = new ReprocessBody(List.of(ROW), null, null, null).toRequest();

        assertThat(request).contains(ReprocessRequest.ofIds(List.of(ROW)));
        assertThat(new ReprocessBody(List.of(ROW), false, null, false).toRequest())
            .contains(ReprocessRequest.ofIds(List.of(ROW)));
    }

    @Test
    @DisplayName("should include reverted rows only when the body says so")
    void shouldIncludeRevertedRowsOnlyOnTheExplicitFlag() {

        assertThat(new ReprocessBody(List.of(ROW), null, null, true).toRequest())
            .contains(ReprocessRequest.ofIds(List.of(ROW)).includingReverted());
        assertThat(new ReprocessBody(null, true, ROW, true).toRequest())
            .contains(ReprocessRequest.all(ROW).includingReverted());
    }

    @Test
    @DisplayName("should ask for a page of all rows with its cursor")
    void shouldAskForPageOfAllRows() {

        assertThat(new ReprocessBody(null, true, null, null).toRequest()).contains(ReprocessRequest.all(null));
        assertThat(new ReprocessBody(null, true, ROW, null).toRequest()).contains(ReprocessRequest.all(ROW));
    }

    @Test
    @DisplayName("should refuse a body that names no rows, both ways, a null id, or a cursor without all rows")
    void shouldRefuseBodyThatDoesNotNameTheRowsInOneWay() {

        assertThat(new ReprocessBody(null, null, null, null).toRequest()).isEmpty();
        assertThat(new ReprocessBody(List.of(), null, null, null).toRequest()).isEmpty();
        assertThat(new ReprocessBody(List.of(ROW), true, null, null).toRequest()).isEmpty();
        assertThat(new ReprocessBody(Arrays.asList(ROW, null), null, null, null).toRequest()).isEmpty();
        assertThat(new ReprocessBody(null, false, ROW, null).toRequest()).isEmpty();
        assertThat(new ReprocessBody(List.of(ROW), null, ROW, null).toRequest()).isEmpty();
    }
}
