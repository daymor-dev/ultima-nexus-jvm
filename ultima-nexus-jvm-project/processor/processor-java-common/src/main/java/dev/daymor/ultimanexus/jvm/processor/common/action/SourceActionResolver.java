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

package dev.daymor.ultimanexus.jvm.processor.common.action;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import com.squareup.javapoet.TypeName;

import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.SourceMethod;
import dev.daymor.ultimanexus.jvm.processor.source.SourceProperty;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Resolves business actions from a language-neutral declaration.
 *
 * <p>
 * A business action is a domain method the framework turns into a generated
 * endpoint. This is the input-language-independent peer of the element-based
 * resolver alongside it, so a Kotlin {@code data class} and a Java record yield
 * the same catalog from the same method shapes.
 * </p>
 *
 * <p>
 * Self-mutation is detected by comparing qualified type names rather than
 * through a compiler's type utilities, matching how type identity is already
 * decided elsewhere in this package and keeping the resolver free of any
 * compiler API.
 * </p>
 *
 * {@snippet :
 *
 * ActionCatalog catalog = SourceActionResolver.resolve(type, environment);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
// PMD reads the compiler-diagnostic error(..) calls below as unguarded logger calls.
@SuppressWarnings("PMD.GuardLogStatement")
public final class SourceActionResolver {

    /** Marks a method as deliberately not an action. */
    private static final String EXCLUDE_FQN = "dev.daymor.ultimanexus.jvm.annotation.Action.Exclude";

    /** Marks a method as explicitly an action. */
    private static final String ACTION_FQN = "dev.daymor.ultimanexus.jvm.annotation.Action";

    /** An overridden contract method is never a business action. */
    private static final String OVERRIDE_FQN = "java.lang.Override";

    /** Object-contract methods that are never business actions. */
    private static final Set<String> SKIPPED_METHODS = Set.of("getClass", "hashCode", "equals", "toString", "notify",
        "notifyAll", "wait", "clone", "finalize", "compareTo", "toBuilder");

    /** Names the generated CRUD surface already owns. */
    private static final Set<String> RESERVED_CRUD_NAMES
        = Set.of("save", "update", "patch", "delete", "findById", "findAll", "count", "existsById");

    /** Prefix shared by this resolver's diagnostics. */
    private static final String ACTION_METHOD_PREFIX = "@GenerateStack action method '";

    /** Length of the {@code get} accessor prefix. */
    private static final int GET_PREFIX_LENGTH = 3;

    /** Length of the {@code is} accessor prefix. */
    private static final int IS_PREFIX_LENGTH = 2;

    private SourceActionResolver() {

        // Not instantiable
    }

    /**
     * Resolves the business actions a type declares.
     *
     * @param  sourceType  the annotated declaration
     * @param  environment the environment used to report unsupported actions
     * @return             the resolved catalog, or {@link ActionCatalog#NONE}
     *                     when the type declares no actions
     */
    public static ActionCatalog resolve(final SourceType sourceType, final SourceEnvironment environment) {

        final Set<String> accessorNames = accessorNames(sourceType);
        final List<ActionDescriptor> actions = new ArrayList<>();
        final Set<String> seenNames = new HashSet<>();

        for (final SourceMethod method: sourceType.methods()) {

            if (!isCandidate(method, accessorNames)) {

                continue;
            }
            final String name = method.simpleName();

            if (RESERVED_CRUD_NAMES.contains(name)) {

                environment.error(ACTION_METHOD_PREFIX
                    + name
                    + "' clashes with a generated CRUD operation of the same name. Rename "
                    + "the method or mark it @Action.Exclude.", method);
                continue;
            }

            if (!seenNames.add(name)) {

                environment.error(ACTION_METHOD_PREFIX
                    + name
                    + "' is overloaded. Business actions must have unique names; rename "
                    + "one overload or mark it @Action.Exclude.", method);
                continue;
            }
            actions.add(describe(method, sourceType, environment));
        }
        return ActionCatalog.of(actions);
    }

    /**
     * Returns the names the type's own state already occupies.
     *
     * <p>
     * Only a record-shaped type has component accessors; for any other shape
     * the set is empty, matching how the element-based resolver reads record
     * components and nothing else.
     * </p>
     *
     * @param  sourceType the declaration to read
     * @return            the names its own state occupies
     */
    private static Set<String> accessorNames(final SourceType sourceType) {

        if (sourceType.shape() != SourceShape.RECORD) {

            return Set.of();
        }
        final Set<String> names = new HashSet<>();

        for (final SourceProperty property: sourceType.properties()) {

            names.add(property.simpleName());
        }
        return names;
    }

    private static boolean isCandidate(final SourceMethod method, final Set<String> accessorNames) {

        final String name = method.simpleName();

        if (!method.isPublic()
            || method.hasAnnotation(EXCLUDE_FQN)
            || method.hasAnnotation(OVERRIDE_FQN)
            || SKIPPED_METHODS.contains(name)) {

            return false;
        }

        return method.hasAnnotation(ACTION_FQN) || isAutoDiscovered(method, name, accessorNames);
    }

    /**
     * Returns whether an unannotated method reads as a business action.
     *
     * <p>
     * A static method is a factory or helper rather than state the entity
     * carries, so it is never discovered without an explicit
     * {@code @Action} — otherwise a generated {@code builder()} would become
     * an action. A method taking arguments always is one; a no-arg method
     * only when its name is not an accessor.
     * </p>
     *
     * @param  method        the method under inspection.
     * @param  name          the method's simple name.
     * @param  accessorNames the names the type's own state occupies.
     * @return               {@code true} when the method is a business action.
     */
    private static
        boolean isAutoDiscovered(final SourceMethod method, final String name, final Set<String> accessorNames) {

        if (method.isStatic()) {

            return false;
        }
        return !method.parameters().isEmpty() || !accessorNames.contains(name) && !isJavaBeanAccessor(name);
    }

    private static boolean isJavaBeanAccessor(final String name) {

        return name.length() > GET_PREFIX_LENGTH && name.startsWith("get")
            || name.length() > IS_PREFIX_LENGTH && name.startsWith("is");
    }

    private static ActionDescriptor describe(
        final SourceMethod method, final SourceType sourceType, final SourceEnvironment environment) {

        final String name = method.simpleName();
        final boolean isStatic = method.isStatic();
        final String returnTypeName = method.returnType().qualifiedName();
        final boolean returnsVoid = "void".equals(returnTypeName);
        final boolean returnsSelf = sourceType.qualifiedName().equals(returnTypeName);
        final ActionShape shape = classify(isStatic, returnsVoid, returnsSelf, method, environment);

        final List<ActionDescriptor.Parameter> parameters = new ArrayList<>();

        for (final SourceProperty parameter: method.parameters()) {

            parameters.add(new ActionDescriptor.Parameter(parameter.simpleName(), parameter.type().typeName()));
        }
        final TypeName returnType = method.returnType().typeName();
        final ActionEndpoint endpoint
            = ActionEndpointResolver.resolve(SourceActionAnnotationReader.of(method), name, shape);

        if (!ActionEndpointResolver.SUPPORTED_METHODS.contains(endpoint.httpMethod())) {

            environment.error(ACTION_METHOD_PREFIX
                + name
                + "' declares the HTTP method '"
                + endpoint.httpMethod()
                + "', which an action endpoint cannot be served with. Use one of "
                + String.join(", ", new TreeSet<>(ActionEndpointResolver.SUPPORTED_METHODS))
                + ".", method);
        }
        return new ActionDescriptor(name, shape, parameters, returnType, endpoint,
            SourceActionPresentationReader.read(method));
    }

    private static ActionShape classify(
        final boolean isStatic, final boolean returnsVoid, final boolean returnsSelf, final SourceMethod method,
        final SourceEnvironment environment) {

        if (SourceActionAnnotationReader.of(method).bool("bulk")) {

            return classifyBulk(isStatic, returnsSelf, method, environment);
        }
        return classifySignature(isStatic, returnsVoid, returnsSelf);
    }

    private static ActionShape classifyBulk(
        final boolean isStatic, final boolean returnsSelf, final SourceMethod method,
        final SourceEnvironment environment) {

        if (isStatic || !returnsSelf) {

            environment.error(ACTION_METHOD_PREFIX
                + method.simpleName()
                + "' is marked @Action(bulk = true) but is not a self-mutation. A bulk action must be an "
                + "instance method that returns the entity type, applied across the filtered set.", method);
        }
        return ActionShape.BULK_MUTATION;
    }

    private static
        ActionShape classifySignature(final boolean isStatic, final boolean returnsVoid, final boolean returnsSelf) {

        final ActionShape shape;

        if (isStatic && returnsSelf) {

            shape = ActionShape.STATIC_FACTORY;
        } else if (isStatic) {

            shape = ActionShape.STATIC_QUERY;
        } else if (returnsVoid) {

            shape = ActionShape.VOID;
        } else if (returnsSelf) {

            shape = ActionShape.SELF_MUTATION;
        } else {

            shape = ActionShape.QUERY;
        }
        return shape;
    }
}
