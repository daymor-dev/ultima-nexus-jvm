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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.exception;

/**
 * The names of the members every typed error body carries besides {@code status}, {@code title} and {@code detail}.
 *
 * {@snippet :
 *
 * problem.setProperty(ProblemMembers.CODE, "not_found");
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class ProblemMembers {

    /** The stable code a client branches on, equal to the problem's {@code title}. */
    public static final String CODE = "code";

    private ProblemMembers() {

        // Not instantiable
    }
}
