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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.projection;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Parsed inbound {@code ?fields=} query parameter, supplying the
 * field list the on-the-fly projection resolver consumes.
 *
 * <p>
 * The parameter accepts both repeated form
 * ({@code ?fields=id&fields=name}) and comma-separated form
 * ({@code ?fields=id,name}); the resolver collapses the two
 * shapes into a single ordered list, preserving the request
 * order so the response columns match. Whitespace around each
 * field name is trimmed; empty entries (e.g.
 * {@code ?fields=id,,name}) are dropped silently.
 * </p>
 *
 * <p>
 * The {@link #present()} flag distinguishes the two reasons the
 * list might be empty: {@code present == false} when the request
 * carried no {@code ?fields=} parameter at all (the controller
 * routes to its standard non-projected handler), {@code
 * present == true && fieldNames().isEmpty()} when the parameter
 * was present but contained no usable values (the framework
 * argument resolver rejects this with a 400 before the controller
 * sees it; the flag is here for completeness and to support
 * hand-written controllers that bypass the resolver).
 * </p>
 *
 * @param  fieldNames the parsed field names in request order;
 *                    duplicates not yet collapsed (the registry
 *                    {@code resolveAll} call collapses them).
 * @param  present    {@code true} when the request carried at
 *                    least one {@code ?fields=} parameter,
 *                    regardless of value.
 * @author            Malcolm Rozé
 * @see               FieldsParamArgumentResolver
 * @since             0.9.0
 */
public record FieldsParam(List<String> fieldNames, boolean present) {

    /** Shared empty instance returned when the request carried no {@code ?fields=} parameter. */
    private static final FieldsParam EMPTY = new FieldsParam(List.of(), false);

    /**
     * Canonical constructor performing null validation and
     * defensively copying {@link #fieldNames()} while preserving
     * its insertion order.
     */
    public FieldsParam {

        Objects.requireNonNull(fieldNames, "fieldNames");
        fieldNames = Collections.unmodifiableList(new ArrayList<>(fieldNames));
    }

    /**
     * Returns the shared empty {@code FieldsParam} representing
     * a request that carried no {@code ?fields=} parameter.
     *
     * @return the shared empty instance.
     */
    public static FieldsParam empty() {

        return EMPTY;
    }
}
