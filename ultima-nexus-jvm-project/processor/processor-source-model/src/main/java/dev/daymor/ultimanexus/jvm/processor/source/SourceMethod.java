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

package dev.daymor.ultimanexus.jvm.processor.source;

import java.util.List;

/**
 * A language-neutral view of a method declared on a source type.
 *
 * <p>
 * Business-action discovery is the main consumer: a domain method on a record
 * becomes a generated action endpoint, so the readers need the method's name,
 * parameters, and return type without caring which language declared it.
 * </p>
 *
 * {@snippet :
 *
 * for (SourceMethod method: type.methods()) {
 *
 *     if (method.hasAnnotation("dev.daymor.ultimanexus.jvm.annotation.Action")) {
 *
 *         registerAction(method.simpleName());
 *     }
 * }
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public interface SourceMethod extends SourceElement {

    /**
     * Returns the method's declared return type.
     *
     * @return the return type
     */
    SourceTypeRef returnType();

    /**
     * Returns the method's parameters, in declaration order.
     *
     * @return the parameters
     */
    List<SourceProperty> parameters();

    /**
     * Indicates whether the method is declared without a body.
     *
     * @return {@code true} when the method is abstract
     */
    boolean isAbstract();

    /**
     * Indicates whether the method is declared static.
     *
     * @return {@code true} when the method is static
     */
    boolean isStatic();

    /**
     * Indicates whether the method is visible outside its declaring type.
     *
     * <p>
     * Business-action discovery only considers the public surface, so this is
     * the gate that keeps an internal helper from becoming an endpoint.
     * </p>
     *
     * @return {@code true} when the method is public
     */
    boolean isPublic();
}
