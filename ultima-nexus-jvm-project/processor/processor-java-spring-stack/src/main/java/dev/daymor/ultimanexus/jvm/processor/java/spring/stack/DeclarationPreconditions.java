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

import javax.annotation.processing.Messager;
import javax.lang.model.element.Element;
import javax.lang.model.element.ElementKind;
import javax.lang.model.element.TypeElement;
import javax.lang.model.type.TypeKind;
import javax.tools.Diagnostic;

/**
 * Refuses a javac declaration that supplies no identifier, with a diagnostic
 * that names what to write instead.
 *
 * <p>
 * The alternative is worse than a compile error: a missing identifier fails at
 * runtime with a stack overflow and no indication of the type at fault. It is
 * reported against the annotated element, so the message arrives where the
 * declaration is. It is part of reading a javac declaration into metadata, not a
 * check of the {@link EntityChecks} pipeline: the Kotlin reader refuses an entity
 * whose identifier it cannot resolve, and an inner type of
 * {@code @GenerateApplication} without one is a value type rather than an entity.
 * </p>
 *
 * {@snippet :
 * DeclarationPreconditions checks = DeclarationPreconditions.reporting(messager);
 *
 * if (!checks.validateIdentity(typeElement)) {
 *
 *     return;
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    StackProcessor
 * @since  0.9.0
 */
final class DeclarationPreconditions {

    /** Reports nothing; the state before {@code init} has supplied a messager. */
    static final DeclarationPreconditions NONE = new DeclarationPreconditions(null);

    /** The record component and accessor name an identifier is looked for under. */
    private static final String ID_COMPONENT = "id";

    /** The accessor a class overrides to supply its identifier. */
    private static final String GET_ID_METHOD = "getId";

    /** Where a refusal is reported, or {@code null} before one is available. */
    private final Messager messager;

    private DeclarationPreconditions(final Messager messager) {

        this.messager = messager;
    }

    /**
     * Returns the checks reporting through the given messager.
     *
     * @param  messager where a refusal is reported.
     * @return          the checks.
     */
    static DeclarationPreconditions reporting(final Messager messager) {

        return new DeclarationPreconditions(messager);
    }

    /**
     * Rejects a type that supplies no identifier at all.
     *
     * <p>
     * {@code Identifiable} defines {@code id()} and {@code getId()} in terms of
     * each other, so a record with an {@code id} component satisfies the
     * contract for free and a class overrides one of them. Supplying neither
     * compiles cleanly and then recurses until the stack overflows on the first
     * call, which is a failure with no useful message and nothing pointing back
     * at the type that caused it.
     * </p>
     *
     * @param  typeElement the annotated type.
     * @return             whether the type supplies an identifier.
     */
    boolean validateIdentity(final TypeElement typeElement) {

        if (hasIdentifier(typeElement)) {

            return true;
        }
        report("No identifier found. Give the type an \"id\" record component, or override "
            + "\"getId()\". Declaring neither leaves the two accessors calling each other.", typeElement);
        return false;
    }

    private void report(final String message, final TypeElement typeElement) {

        if (messager == null) {

            return;
        }
        messager.printMessage(Diagnostic.Kind.ERROR, message, typeElement);
    }

    private static boolean hasIdentifier(final TypeElement typeElement) {

        for (final Element enclosed: typeElement.getEnclosedElements()) {

            if (enclosed.getKind() == ElementKind.RECORD_COMPONENT
                && ID_COMPONENT.contentEquals(enclosed.getSimpleName())) {

                return true;
            }

            if (enclosed.getKind() == ElementKind.METHOD
                && (ID_COMPONENT.contentEquals(enclosed.getSimpleName())
                    || GET_ID_METHOD.contentEquals(enclosed.getSimpleName()))) {

                return true;
            }
        }
        return typeElement.getSuperclass().getKind() != TypeKind.NONE
            && !Object.class.getCanonicalName().contentEquals(typeElement.getSuperclass().toString());
    }
}
