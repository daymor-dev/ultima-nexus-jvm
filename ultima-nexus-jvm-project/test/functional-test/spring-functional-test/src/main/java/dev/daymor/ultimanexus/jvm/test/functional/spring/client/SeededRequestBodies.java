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

package dev.daymor.ultimanexus.jvm.test.functional.spring.client;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/**
 * The request body a functional test creates a seeded row with, taken from the row its test-data builder produces.
 *
 * <p>
 * The builder produces the entity, whose representation carries the identifier and every member the application
 * assigns itself. The create representation of an entity served through a request type of its own names none of
 * them, and the application rejects a member its request type does not declare, so the body keeps only the members
 * that hold a value and drops the identifier.
 * </p>
 *
 * {@snippet :
 *
 * Object body = SeededRequestBodies.of(WinchTestDataBuilder.aWinch(0));
 * // {"name":"Sample Name"}, not {"id":null,"name":"Sample Name"}
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class SeededRequestBodies {

    /** The member holding the identifier. */
    private static final String ID = "id";

    /** The mapper turning a row into its members. */
    private static final JsonMapper MAPPER = JsonMapper.builder().build();

    /** The members of a row, in declaration order. */
    private static final TypeReference<Map<String, Object>> MEMBERS = new TypeReference<>() {};

    private SeededRequestBodies() {

        // Not instantiable
    }

    /**
     * Returns the create body of a row: its members that hold a value, without the identifier.
     *
     * {@snippet :
     *
     * Map<String, Object> body = SeededRequestBodies.of(row);
     * }
     *
     * @param  row the row the test-data builder produced.
     * @return     the members to send.
     */
    public static Map<String, Object> of(final Object row) {

        final Map<String, Object> members = new LinkedHashMap<>(MAPPER.convertValue(row, MEMBERS));
        members.remove(ID);
        members.values().removeIf(Objects::isNull);
        return members;
    }
}
