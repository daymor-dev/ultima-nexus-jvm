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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.pagination;

import java.util.List;
import java.util.Map;

import org.jspecify.annotations.Nullable;

/**
 * The request's query parameters, as {@link PageQueryParser} needs to read
 * them.
 *
 * <p>
 * This is the only thing the servlet and reactive stacks genuinely disagree
 * about: one reads parameters off an {@code HttpServletRequest}, the other off
 * a {@code ServerWebExchange}. Narrowing that disagreement to this one
 * two-method view is what lets the parsing rules themselves be written once.
 * </p>
 *
 * {@snippet :
 *
 * PageQueryParameters parameters = PageQueryParameters.ofMultiValueMap(exchange.getRequest().getQueryParams());
 * }
 *
 * @author Malcolm Rozé
 * @see    PageQueryParser
 * @since  0.9.0
 */
@FunctionalInterface
public interface PageQueryParameters {

    /**
     * Returns every value supplied for the named parameter, in request order,
     * or an empty list when it was not supplied.
     *
     * @param  name The parameter name.
     * @return      Its values, possibly empty.
     */
    List<String> all(String name);

    /**
     * Returns the first value supplied for the named parameter, or
     * {@code null} when it was not supplied.
     *
     * @param  name The parameter name.
     * @return      Its first value, or {@code null}.
     */
    default @Nullable String first(final String name) {

        final List<String> values = all(name);

        if (values.isEmpty()) {

            return null;
        }
        return values.get(0);
    }

    /**
     * Views a multi-value map of query parameters as
     * {@code PageQueryParameters} — the shape a reactive
     * {@code ServerWebExchange} already exposes.
     *
     * @param  parameters The query parameters.
     * @return            The view.
     */
    static PageQueryParameters ofMultiValueMap(final Map<String, List<String>> parameters) {

        return name -> parameters.getOrDefault(name, List.of());
    }
}
