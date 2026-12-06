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

import java.util.List;
import java.util.Map;

import com.squareup.javapoet.TypeName;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.source.SourceElement;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;

/**
 * Rejects property types DSL-JSON has no converter for, naming the type that
 * works instead.
 *
 * <p>
 * DSL-JSON's own annotation processor reports these, but it reports them
 * against the <em>generated</em> entity — a file the user did not write and
 * cannot edit — with the advice "Register custom converter, mark property as
 * ignored or enable unknown types", none of which is actionable from the
 * annotated record. Worse, the gap is narrow and unguessable: DSL-JSON ships
 * readers and writers for every {@code java.time} type <em>except</em>
 * {@link java.time.Instant}, so the most obvious choice for a timestamp is the
 * one that fails while its siblings work untouched.
 * </p>
 *
 * <p>
 * Checking here turns that into an error on the user's own record, naming the
 * replacement. It runs only when DSL-JSON is actually the serializer, so an
 * application on Jackson keeps using {@code Instant} freely.
 * </p>
 *
 * {@snippet :
 * // Rejected, because the performance archetype serialises through DSL-JSON:
 * public record PlayEvent(@Nullable UUID id, Instant playedAt) {}
 *
 * // Accepted, and it keeps the offset a UTC instant discards:
 * public record PlayEvent(@Nullable UUID id, OffsetDateTime playedAt) {}
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class DslJsonTypeSupportPrecondition {

    /** The marker whose presence means DSL-JSON will compile a converter for the generated types. */
    private static final String COMPILED_JSON_FQN = "com.dslplatform.json.CompiledJson";

    /**
     * Types DSL-JSON cannot serialise, mapped to the supported type to use
     * instead.
     *
     * <p>
     * Only {@code Instant} today. It is listed rather than inferred because the
     * absence is arbitrary — a gap in DSL-JSON's {@code JavaTimeConverter}, not
     * a property of the type — so it can only be discovered by reading that
     * class, and a future DSL-JSON release could close it.
     * </p>
     */
    private static final Map<String, String> UNSUPPORTED_TYPES
        = Map.of("java.time.Instant", "java.time.OffsetDateTime");

    /**
     * Accessor prefixes DSL-JSON strips from a property name before matching it
     * to a constructor parameter.
     *
     * <p>
     * A record component whose own name begins with one of these is read as the
     * prefix plus a remainder, so {@code issuedAt} is taken to be the accessor
     * for a property called {@code suedAt}, which does not exist. The record
     * then has "no matching constructor" — a message that names neither the
     * property nor the rule.
     * </p>
     */
    private static final List<String> ACCESSOR_PREFIXES = List.of("is", "get", "set");

    private DslJsonTypeSupportPrecondition() {

        // Not instantiable
    }

    /**
     * Reports every property whose type DSL-JSON cannot serialise.
     *
     * @param  properties  the entity's applicable properties
     * @param  origin      the source element the diagnostic is anchored to
     * @param  environment the environment the errors are reported through
     * @return             {@code true} when every property type is supported
     */
    public static boolean check(
        final List<PropertyDescriptor> properties, final SourceElement origin, final SourceEnvironment environment) {

        if (environment.findType(COMPILED_JSON_FQN).isEmpty()) {

            return true;
        }
        boolean supported = true;

        for (final PropertyDescriptor property: properties) {

            if (!reportIfUnsupported(property, origin, environment)
                || !reportIfNameShadowsAccessor(property, origin, environment)) {

                supported = false;
            }
        }
        return supported;
    }

    /**
     * Reports a property whose name DSL-JSON mistakes for an accessor.
     *
     * <p>
     * Verified against DSL-JSON 2.0.2 by compiling one-component records:
     * {@code issuedAt}, {@code issuer}, {@code island}, {@code isolated} and
     * {@code settle} all fail, while {@code createdAt} and {@code status}
     * compile. The rule is the prefix, not the type — a {@code String} named
     * {@code issuedAt} fails exactly as an {@code OffsetDateTime} does.
     * </p>
     *
     * @param  property    the property to check.
     * @param  origin      the source element the diagnostic is anchored to.
     * @param  environment the environment the error is reported through.
     * @return             whether the name is usable.
     */
    private static boolean reportIfNameShadowsAccessor(
        final PropertyDescriptor property, final SourceElement origin, final SourceEnvironment environment) {

        final String name = property.fieldName();
        final String prefix = shadowedPrefix(name);

        if (prefix == null) {

            return true;
        }
        final String message = String.format(
            "'%s' cannot be serialised by DSL-JSON, which this application uses: it strips a leading '%s' from a "
                + "property name to find the property an accessor belongs to, so '%s' is read as the accessor for "
                + "a property named '%s', which does not exist — and the record is then reported as having no "
                + "matching constructor, naming neither the field nor the reason. Rename the field so it does not "
                + "begin with 'is', 'get' or 'set' — a synonym or a qualifier usually reads better than a "
                + "mangling ('%s', say). The prefix is what matters, not the type.",
            name, prefix, name, uncapitalised(name.substring(prefix.length())), suggestionFor(name));

        environment.error(message, origin);
        return false;
    }

    /**
     * The accessor prefix the given name begins with, or {@code null}.
     *
     * @param  name the property name.
     * @return      the shadowed prefix, or {@code null} when there is none.
     */
    @Nullable
    private static String shadowedPrefix(final String name) {

        for (final String prefix: ACCESSOR_PREFIXES) {

            if (name.length() > prefix.length() && name.startsWith(prefix)) {

                return prefix;
            }
        }

        return null;
    }

    /**
     * A rename that keeps the meaning while clearing the prefix.
     *
     * <p>
     * No mechanical transformation of the name reads well — the useful advice is
     * the shape of the fix, so the suggestion is a prefixed synonym rather than a
     * mangling of the original.
     * </p>
     *
     * @param  name the rejected property name.
     * @return      a suggested replacement.
     */
    private static String suggestionFor(final String name) {

        return "created" + Character.toUpperCase(name.charAt(0)) + name.substring(1);
    }

    /**
     * The given text with its first character lower-cased, as DSL-JSON reads it.
     *
     * @param  text the remainder after the prefix.
     * @return      the property name DSL-JSON looks for.
     */
    private static String uncapitalised(final String text) {

        if (text.isEmpty()) {

            return text;
        }

        return Character.toLowerCase(text.charAt(0)) + text.substring(1);
    }

    private static boolean reportIfUnsupported(
        final PropertyDescriptor property, final SourceElement origin, final SourceEnvironment environment) {

        final String replacement = UNSUPPORTED_TYPES.get(rawTypeName(property.type()));

        if (replacement == null) {

            return true;
        }
        final String message = String
            .format("%s cannot be serialised by DSL-JSON, which this application uses: its JavaTimeConverter ships a "
                + "reader and writer for every other java.time type but not this one. Declare '%s' as %s instead "
                + "— it carries the same moment plus the offset it was recorded in, and needs no converter. "
                + "Leaving it as-is fails later in the generated entity, where the error names a file you did "
                + "not write.", rawTypeName(property.type()), property.fieldName(), replacement);

        environment.error(message, origin);
        return false;
    }

    // A parameterised or annotated type carries the unsupported type in its own name, so the
    // comparison is made against the erased name rather than the rendered one.
    private static String rawTypeName(final TypeName type) {

        final String rendered = type.withoutAnnotations().toString();
        final int generics = rendered.indexOf('<');

        if (generics < 0) {

            return rendered;
        }
        return rendered.substring(0, generics);
    }
}
