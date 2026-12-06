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

package dev.daymor.ultimanexus.jvm.processor.java.dto;

import java.util.List;
import java.util.Objects;

import com.squareup.javapoet.ClassName;

/**
 * One field-level value-object grouping, as the mapper has to see it.
 *
 * <p>
 * A grouping renames several flat members into one nested member — three
 * columns become {@code signInState.failedAttempts} and its siblings. Every
 * generator that emits a <em>type</em> reads the grouped view, but a mapper has
 * a type on each end, and when the domain is the user's own record that end is
 * still flat. MapStruct then finds a target member on one side with no source
 * on the other, in both directions at once, and refuses to generate.
 * </p>
 *
 * <p>
 * This record carries the correspondence the {@code @Mapping} pairs are built
 * from, so the grouping reaches the mappings and not only the types.
 * </p>
 *
 * {@snippet :
 * new FlattenedGroup("signInState", ClassName.get("com.example.persistence", "SignInState"),
 *     List.of("failedAttempts", "lockedUntil", "tokenVersion"));
 * // → @Mapping(source = "failedAttempts", target = "signInState.failedAttempts") and its inverse
 * }
 *
 * @param  holder  The nested member the group is reached through.
 * @param  type    The generated embeddable the group is held in.
 * @param  members The flat member names the group was built from.
 * @author         Malcolm Rozé
 * @since          0.9.0
 */
public record FlattenedGroup(String holder, ClassName type, List<String> members) {

    /**
     * Creates the grouping.
     *
     * @param holder  The nested member the group is reached through.
     * @param type    The generated embeddable the group is held in.
     * @param members The flat member names the group was built from.
     */
    public FlattenedGroup {

        Objects.requireNonNull(holder, "holder");
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(members, "members");
        members = List.copyOf(members);
    }

    /**
     * The nested path a flat member is reached by.
     *
     * @param  member The flat member name.
     * @return        The path, e.g. {@code signInState.failedAttempts}.
     */
    public String pathOf(final String member) {

        return holder + '.' + member;
    }
}
