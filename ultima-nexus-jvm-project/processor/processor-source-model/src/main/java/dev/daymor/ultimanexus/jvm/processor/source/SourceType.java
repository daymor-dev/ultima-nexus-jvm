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
import java.util.Optional;

import com.squareup.javapoet.ClassName;

/**
 * A language-neutral view of an annotated type declaration.
 *
 * <p>
 * This is the single input every metadata resolver reads. One implementation
 * wraps the Java annotation-processing element model and another wraps Kotlin
 * symbol processing; neither is visible past this contract, which is what lets
 * the whole generator stack be reused unchanged across both input languages.
 * </p>
 *
 * {@snippet :
 *
 * SourceType type = ...;
 * ClassName emitted = type.className();
 * List<SourceProperty> persisted = type.properties();
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public interface SourceType extends SourceElement {

    /**
     * Returns the type's fully qualified name.
     *
     * @return the qualified name
     */
    String qualifiedName();

    /**
     * Returns the package the type is declared in.
     *
     * @return the package name, empty for the default package
     */
    String packageName();

    /**
     * Returns the JavaPoet name used to refer to this type in generated code.
     *
     * @return the class name
     */
    ClassName className();

    /**
     * Returns the name the type carries in compiled bytecode, where a nested
     * type is joined to its enclosing type by {@code $} rather than {@code .}.
     *
     * <p>
     * A static-analysis filter matches the compiled class rather than the
     * source declaration, so it needs this spelling: entries built from
     * {@link #qualifiedName()} would never match a nested type. The default
     * derives it from {@link #className()}, which already carries the nesting
     * structure, so a backend only overrides this when its compiler reports a
     * binary name that reflection alone cannot reconstruct.
     * </p>
     *
     * @return the binary name, empty when the declaration has no resolvable
     *         name
     */
    default String binaryName() {

        if (simpleName().isEmpty()) {

            return "";
        }
        final ClassName name = className();
        final StringBuilder binary = new StringBuilder(name.packageName());

        if (!binary.isEmpty()) {

            binary.append('.');
        }
        binary.append(String.join("$", name.simpleNames()));
        return binary.toString();
    }

    /**
     * Returns the declaration shape.
     *
     * @return the shape of this declaration
     */
    SourceShape shape();

    /**
     * Returns the persistable members of this type, in declaration order.
     *
     * <p>
     * Order is significant: generated constructors, builders, and column
     * ordering all follow it, so an implementation must preserve the order in
     * which the members were written.
     * </p>
     *
     * @return the properties, in declaration order
     */
    List<SourceProperty> properties();

    /**
     * Returns the declared methods that are not property accessors.
     *
     * <p>
     * Business-action discovery reads this; accessors are excluded so a
     * property never presents itself as an action.
     * </p>
     *
     * @return the non-accessor methods
     */
    List<SourceMethod> methods();

    /**
     * Returns the directly implemented interfaces.
     *
     * @return the implemented interfaces
     */
    List<SourceTypeRef> interfaces();

    /**
     * Returns the direct superclass, when one is declared.
     *
     * @return the superclass, or empty for an interface or a root class
     */
    Optional<SourceTypeRef> superclass();

    /**
     * Returns the type this declaration is nested in, when it is nested.
     *
     * @return the enclosing type, or empty for a top-level declaration
     */
    Optional<SourceType> enclosingType();

    /**
     * Returns the types declared inside this one.
     *
     * @return the nested types
     */
    List<SourceType> nestedTypes();

    /**
     * Returns the names of this declaration's formal type parameters, in
     * declaration order.
     *
     * <p>
     * Walking a generic hierarchy needs these names to pair a supertype's
     * formal parameter with the argument a subtype supplied for it, which is
     * what turns an inherited type variable back into a concrete type.
     * </p>
     *
     * @return the formal type-parameter names, empty when the declaration is
     *         not generic
     */
    List<String> typeParameterNames();

    /**
     * Returns this enum's constant names, in declaration order.
     *
     * <p>
     * A constant is not a property, so it is not reachable through
     * {@link #properties()}; a generator that needs a real sample value for
     * an enum-typed field has no other way to name one.
     * </p>
     *
     * @return the constant names in declaration order, empty when the
     *         declaration is not an enum
     */
    List<String> enumConstantNames();
}
