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

package dev.daymor.ultimanexus.jvm.application.port.input.filter;

import java.io.Serializable;

import dev.daymor.ultimanexus.jvm.application.contract.filter.CountableFiltered;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.port.output.filter.OutputPortCountFiltered;

/**
 * Ready-to-use input port for counting entities matching a
 * structured {@link FilterRequest}.
 *
 * <p>
 * {@code InputPortCountFiltered} provides a default implementation
 * of the {@link CountableFiltered} contract that delegates to an
 * {@link OutputPortCountFiltered}. The unfiltered {@code count()}
 * verb is answered automatically by the default that supplies
 * {@link FilterRequest#empty()}, so an implementation only needs
 * to supply the output port.
 * </p>
 *
 * {@snippet :
 * @Service
 * @RequiredArgsConstructor
 * public class CompanyService implements InputPortCountFiltered<UUID> {
 *
 *     private final CompanyRepository repository;
 *
 *     @Override
 *     public OutputPortCountFiltered<UUID> getOutputPortCountFiltered() {
 *
 *         return repository;
 *     }
 * }
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @author     Malcolm Rozé
 * @see        CountableFiltered
 * @see        OutputPortCountFiltered
 * @since      0.9.0
 */
public interface InputPortCountFiltered<I extends Comparable<? super I> & Serializable> extends CountableFiltered<I> {

    /**
     * Returns the output port used to obtain the filtered row
     * count.
     *
     * @return The output port.
     */
    OutputPortCountFiltered<I> getOutputPortCountFiltered();

    @Override
    default long count(final FilterRequest filter) {

        return getOutputPortCountFiltered().count(filter);
    }

    @Override
    default long count() {

        return count(FilterRequest.empty());
    }
}
