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

package dev.daymor.ultimanexus.jvm.application.port.output.filter;

import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import dev.daymor.ultimanexus.jvm.annotation.Operator;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterCriterion;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.FindAllQuery;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.OffsetPage;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.OffsetPageRequest;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.PageRequest;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;

/**
 * Unit tests for {@link PortRelatedRows}: the lookup asks the related entity's own port, for its first rows only,
 * and answers their identifiers.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
class PortRelatedRowsTest {

    /** The number of rows the lookup asks for. */
    private static final int LIMIT = 5;

    /** The filter handed to the port. */
    private static final FilterRequest FILTER = FilterRequest.of(FilterCriterion.of("name", Operator.EQ, "Acme"));

    /** The related entity's port. */
    @Mock
    private OutputPortFindAllFiltered<UUID, Identifiable<UUID>> port;

    /** A related row. */
    @Mock
    private Identifiable<UUID> row;

    @Test
    void shouldAnswerTheIdentifiersOfTheRowsThePortReturns() {

        final UUID id = UUID.randomUUID();
        given(row.getId()).willReturn(id);
        given(port.findAll(org.mockito.ArgumentMatchers.eq(FILTER), org.mockito.ArgumentMatchers.any()))
            .willReturn(OffsetPage.of(List.of(row), new OffsetPageRequest(PageRequest.FIRST_PAGE, LIMIT, false)));

        final List<?> ids = PortRelatedRows.of(() -> port).ids(FILTER, LIMIT);

        assertThat(ids).hasSize(1).first().isEqualTo(id);
    }

    @Test
    @SuppressWarnings("unchecked")
    void shouldAskThePortForTheFirstPageOfTheLimitWithoutTotals() {

        given(port.findAll(org.mockito.ArgumentMatchers.eq(FILTER), org.mockito.ArgumentMatchers.any()))
            .willReturn(OffsetPage.of(List.of(), new OffsetPageRequest(PageRequest.FIRST_PAGE, LIMIT, false)));

        PortRelatedRows.of(() -> port).ids(FILTER, LIMIT);

        final ArgumentCaptor<FindAllQuery<Identifiable<UUID>>> query = ArgumentCaptor.forClass(FindAllQuery.class);
        verify(port).findAll(org.mockito.ArgumentMatchers.eq(FILTER), query.capture());
        assertThat(query.getValue().request()).isEqualTo(new OffsetPageRequest(PageRequest.FIRST_PAGE, LIMIT, false));
    }
}
