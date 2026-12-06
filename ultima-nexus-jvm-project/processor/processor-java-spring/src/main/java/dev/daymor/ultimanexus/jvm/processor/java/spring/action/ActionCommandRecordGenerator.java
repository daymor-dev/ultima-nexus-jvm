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

package dev.daymor.ultimanexus.jvm.processor.java.spring.action;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.action.ActionDescriptor;
import dev.daymor.ultimanexus.jvm.processor.source.SourceElement;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;

/**
 * Generates the immutable command record an action's REST endpoint binds
 * its request to.
 *
 * <p>
 * The command carries the action's target identifier — present for every
 * instance shape, absent for a static factory that creates a new entity —
 * followed by one component per declared action parameter, in source
 * order. The generated controller method assembles the command from the
 * path id and the request body, then hands it to the action's use case.
 * </p>
 *
 * <p>
 * The record is vendor-neutral: it imports only {@code java.*}, the
 * parameter types, and {@code jspecify}. No Spring, no JPA — the same
 * command shape can be bound by any transport, which is why it carries the
 * id as data rather than relying on a path variable.
 * </p>
 *
 * <p>
 * Records are emitted as raw source text through
 * {@link dev.daymor.ultimanexus.jvm.processor.source.SourceOutput#writeSource(String, String, dev.daymor.ultimanexus.jvm.processor.source.SourceElement)}
 * because JavaPoet 1.13 has no native record support.
 * </p>
 *
 * {@snippet :
 *
 * ActionCommandRecordGenerator gen
 *     = new ActionCommandRecordGenerator("com.example", "OrderShipCommand", idType, action, "proc.Name");
 *
 * gen.write(environment, origin);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class ActionCommandRecordGenerator {

    /** Wire-form component name carrying the action's target identifier. */
    static final String ID_COMPONENT = "id";

    /** Wire-form component name carrying a bulk action's request filter. */
    static final String FILTER_COMPONENT = "filter";

    /** Fully qualified {@code @Generated} from JSR-269. */
    private static final String GENERATED_FQN = "javax.annotation.processing.Generated";

    /** The package the generated command record will live in. */
    private final String packageName;

    /** The simple name of the generated command record. */
    private final String simpleName;

    /** The action's target id type, or {@code null} for a static factory. */
    @Nullable
    private final TypeName idType;

    /** The action whose parameters become the command components. */
    private final ActionDescriptor action;

    /** Canonical processor name for {@code @Generated}. */
    private final String processorName;

    /**
     * Creates a new command-record generator.
     *
     * @param packageName   the package the record will live in.
     * @param simpleName    the simple name of the generated record.
     * @param idType        the target id type, or {@code null} when the
     *                      action is a static factory with no target.
     * @param action        the action whose parameters become components.
     * @param processorName the canonical processor name for
     *                      {@code @Generated}.
     */
    public ActionCommandRecordGenerator(
        final String packageName, final String simpleName, @Nullable final TypeName idType,
        final ActionDescriptor action, final String processorName) {

        this.packageName = packageName;
        this.simpleName = simpleName;
        this.idType = idType;
        this.action = action;
        this.processorName = processorName;
    }

    /**
     * Generates the command record source and writes it through the given
     * environment.
     *
     * @param environment the environment the record is written through.
     * @param origin      the declaration the record was generated from.
     */
    public void write(final SourceEnvironment environment, final SourceElement origin) {

        environment.output().writeSource(packageName + '.' + simpleName, renderSource(), origin);
    }

    /**
     * Renders the command record source as a string, without writing it.
     * Exposed so unit tests can assert on the emitted content.
     *
     * @return the generated record source.
     */
    public String renderSource() {

        final List<Component> components = buildComponents();
        final StringBuilder out = new StringBuilder(512);
        out.append("package ").append(packageName).append(";\n\n");

        for (final String fqn: collectImports(components)) {

            out.append("import ").append(fqn).append(";\n");
        }
        out.append("\n@Generated(\"")
            .append(processorName)
            .append("\")\npublic record ")
            .append(simpleName)
            .append('(');
        renderComponents(out, components);
        out.append(") {\n}\n");
        return out.toString();
    }

    private List<Component> buildComponents() {

        final List<Component> components = new ArrayList<>();

        if (action.isBulk()) {

            components.add(new Component(FILTER_COMPONENT, ActionClassNames.FILTER_REQUEST, false));
        } else if (idType != null) {

            components.add(new Component(ID_COMPONENT, idType, true));
        }

        for (final ActionDescriptor.Parameter parameter: action.parameters()) {

            components.add(new Component(parameter.name(), parameter.type(), false));
        }
        return components;
    }

    private Set<String> collectImports(final List<Component> components) {

        final Set<String> imports = new LinkedHashSet<>();
        imports.add(GENERATED_FQN);

        for (final Component component: components) {

            if (component.nullable()) {

                imports.add("org.jspecify.annotations.Nullable");
            }
            collectTypeImports(component.type(), imports);
        }
        return imports;
    }

    private static void collectTypeImports(final TypeName type, final Set<String> sink) {

        if (type instanceof final ClassName className) {

            final String pkg = className.packageName();

            if (!pkg.isEmpty() && !"java.lang".equals(pkg)) {

                sink.add(pkg + '.' + className.simpleName());
            }
            return;
        }

        if (type instanceof final ParameterizedTypeName parameterized) {

            collectTypeImports(parameterized.rawType, sink);

            for (final TypeName argument: parameterized.typeArguments) {

                collectTypeImports(argument, sink);
            }
        }
    }

    private static void renderComponents(final StringBuilder out, final List<Component> components) {

        if (components.isEmpty()) {

            return;
        }
        out.append('\n');

        for (int idx = 0; idx < components.size(); idx++) {

            final Component component = components.get(idx);
            out.append("        ");

            if (component.nullable()) {

                out.append("@Nullable ");
            }
            out.append(renderType(component.type())).append(' ').append(component.name());

            if (idx < components.size() - 1) {

                out.append(',');
            }
            out.append('\n');
        }
        out.append("    ");
    }

    private static String renderType(final TypeName type) {

        if (type instanceof final ClassName className) {

            return className.simpleName();
        }

        if (type instanceof final ParameterizedTypeName parameterized) {

            final StringBuilder out = new StringBuilder();
            out.append(renderType(parameterized.rawType)).append('<');

            for (int idx = 0; idx < parameterized.typeArguments.size(); idx++) {

                out.append(renderType(parameterized.typeArguments.get(idx)));

                if (idx < parameterized.typeArguments.size() - 1) {

                    out.append(", ");
                }
            }
            out.append('>');
            return out.toString();
        }
        return type.toString();
    }

    /**
     * A single command record component.
     *
     * @param  name     the component name.
     * @param  type     the component type.
     * @param  nullable whether the component is {@code @Nullable} (the
     *                  path-injected id).
     * @author          Malcolm Rozé
     * @since           0.9.0
     */
    private record Component(String name, TypeName type, boolean nullable) {}
}
