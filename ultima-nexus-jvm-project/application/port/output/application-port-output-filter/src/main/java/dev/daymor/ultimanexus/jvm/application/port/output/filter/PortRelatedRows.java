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

import java.io.Serializable;
import java.util.function.Supplier;

import dev.daymor.ultimanexus.jvm.application.contract.filter.RelationshipFilters;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.FindAllQuery;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.OffsetPageRequest;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Order;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.PageRequest;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Looks the related rows of a relationship up through the related entity's own filtered output port.
 *
 * <p>
 * The port is the one place that knows which rows the caller may read: it applies the related entity's tenant, row
 * owner and soft-delete restriction. Asking it, rather than reading the related table, means a filter that reaches
 * through a relationship can never match on — and so never reveal — a value of a row the caller could not read
 * through the related entity's own endpoint. The port is taken as a supplier, so the owner's adapter can name the
 * related port without being constructed after it.
 * </p>
 *
 * {@snippet :
 *
 * RelationshipFilters.RelatedRows companies = PortRelatedRows.of(companyPorts::getObject);
 *
 * List<?> ids = companies.ids(FilterRequest.of(FilterCriterion.of("name", Operator.EQ, "Acme")), 100);
 * }
 *
 * @author Malcolm Rozé
 * @see    RelationshipFilters
 * @since  0.9.0
 */
public final class PortRelatedRows {

    private PortRelatedRows() {

        // Not instantiable
    }

    /**
     * Returns the related-row lookup that asks the given port.
     *
     * @param  port supplies the related entity's output port.
     * @param  <I>  the related entity's identifier type.
     * @param  <M>  the related entity's model type.
     * @return      the lookup, answering the identifiers of the first rows the port returns for a filter.
     */
    public static <
        I extends Comparable<? super I> & Serializable, M extends Identifiable<I>> RelationshipFilters.RelatedRows
        of(final Supplier<? extends OutputPortFindAllFiltered<I, M>> port) {

        return (filter, limit) -> port.get()
            .findAll(filter,
                FindAllQuery.of(new OffsetPageRequest(PageRequest.FIRST_PAGE, limit, false), Order.<M>unsorted()))
            .content()
            .stream()
            .map(Identifiable::getId)
            .toList();
    }
}
