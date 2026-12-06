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

package dev.daymor.ultimanexus.jvm.processor.java.spring.stack;

import java.util.Objects;

import com.squareup.javapoet.TypeName;

/**
 * How one entity reaches the data subject.
 *
 * <p>
 * The three values are one idea rather than three: to match a subject's
 * rows in an entity you need the path to walk, the type the request's
 * textual identifier must become to be comparable, and how far the entity
 * sits from the subject so an erasure clears it in an order the
 * constraints allow.
 * </p>
 *
 * {@snippet :
 *
 * PrivacySubjectPath path = new PrivacySubjectPath("customer.id", ClassName.get(UUID.class), 1);
 * }
 *
 * @param  expression   the path or column the entity matches the subject
 *                      through.
 * @param  idType       the data subject's identifier type, which the
 *                      request's textual identifier is converted to.
 * @param  erasureOrder how many hops separate the entity from the subject —
 *                      {@code 0} for the subject itself.
 * @author              Malcolm Rozé
 * @see                 PrivacyStackEmitter
 * @since               0.9.0
 */
record PrivacySubjectPath(String expression, TypeName idType, int erasureOrder) {

    /**
     * Creates a subject path, rejecting a {@code null} expression or type.
     *
     * @param expression   the path or column to the subject.
     * @param idType       the subject's identifier type.
     * @param erasureOrder the hop count from the subject.
     */
    PrivacySubjectPath {

        Objects.requireNonNull(expression, "expression");
        Objects.requireNonNull(idType, "idType");
    }
}
