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

package dev.daymor.ultimanexus.jvm.test.functional.spring.account;

/**
 * Writes the small JSON objects the account routes take.
 *
 * {@snippet :
 *
 * String field = JsonBodies.pair("username", "malcolm");
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class JsonBodies {

    /** The shape of a string member. */
    private static final String MEMBER = "\"%s\":\"%s\"";

    private JsonBodies() {

        // Not instantiable
    }

    /**
     * A string member of an object, with the quote and the backslash escaped.
     *
     * @param  name  the member's name.
     * @param  value the member's value.
     * @return       {@code "name":"value"}.
     */
    static String pair(final String name, final String value) {

        return MEMBER.formatted(name, value.replace("\\", "\\\\").replace("\"", "\\\""));
    }
}
