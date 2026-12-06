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

package dev.daymor.ultimanexus.jvm.processor.common.kmp;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

import com.squareup.javapoet.ArrayTypeName;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.WildcardTypeName;

/**
 * Renders a generated Java type as the Kotlin type a multiplatform source
 * should declare.
 *
 * <p>
 * The endpoint descriptors the client generators consume carry their types
 * as JavaPoet {@link TypeName}s, because the first emitter over them
 * produced Java. A multiplatform emitter reads the same descriptors, so it
 * needs the Kotlin spelling of each type: {@code java.lang.String} becomes
 * {@code kotlin.String}, {@code int} becomes {@code kotlin.Int},
 * {@code java.util.List<T>} becomes {@code List<T>},
 * and so on.
 * </p>
 *
 * <p>
 * Types with no multiplatform equivalent are the interesting case.
 * {@code java.util.UUID} and the {@code java.time} types do not exist
 * outside the JVM, so a common source set cannot name them; they are
 * rendered as {@code kotlin.String}, which is how they travel over the
 * wire in JSON anyway. Anything else — an application's own generated
 * request and response types — keeps its qualified name, since those are
 * emitted into the multiplatform module too.
 * </p>
 *
 * {@snippet :
 *
 * String rendered = KotlinTypeNames.render(TypeName.get(String.class));
 * // rendered is "String"
 * }
 *
 * @author Malcolm Rozé
 * @see    KmpOutput
 * @since  0.9.0
 */
public final class KotlinTypeNames {

    /**
     * The Kotlin type a value with no multiplatform peer travels as.
     *
     * <p>
     * Unqualified, like every name {@link #render(TypeName)} produces: an
     * emitter writes this constant straight into a generated file, and spelling
     * the same type two ways in one file would read as two types.
     * </p>
     */
    public static final String STRING = "String";

    /** The Kotlin type an absent response is rendered as. */
    public static final String UNIT = "Unit";

    /** The Kotlin list type a collection response is rendered as, as it is written in a file. */
    public static final String LIST_NAME = "List";

    /** The qualified Kotlin string type, as the mapping tables name it. */
    private static final String QUALIFIED_STRING = "kotlin.String";

    /** The qualified Kotlin unit type, as the mapping tables name it. */
    private static final String QUALIFIED_UNIT = "kotlin.Unit";

    /** The Kotlin list type a collection response is rendered as. */
    private static final String LIST = "kotlin.collections.List";

    /** The Kotlin map type a map-valued member is rendered as. */
    private static final String MAP = "kotlin.collections.Map";

    /** The Kotlin set type a set-valued member is rendered as. */
    private static final String SET = "kotlin.collections.Set";

    /** The Kotlin spelling of an unbounded wildcard type argument. */
    private static final String STAR_PROJECTION = "*";

    /** The Java types whose Kotlin peer is spelled differently. */
    private static final Map<String, String> BUILT_INS = builtInMappings();

    /**
     * The JVM-only types that carry no multiplatform peer and therefore
     * travel as text.
     */
    private static final Map<String, String> WIRE_TEXT = wireTextMappings();

    /** The Java collection types whose Kotlin peer is spelled differently. */
    private static final Map<String, String> COLLECTIONS = collectionMappings();

    /**
     * Framework contract types that have a hand-written Kotlin peer in the
     * multiplatform runtime. A generated client returns the peer rather than the
     * Java type, which the shared source set cannot see at all.
     */
    private static final Map<String, String> RUNTIME_PEERS = runtimePeerMappings();

    /**
     * Every Java-to-Kotlin renaming, as one lookup.
     *
     * <p>
     * The three sources stay separate above because each answers a
     * different question a caller may ask, but rendering consults them as a
     * single vocabulary.
     * </p>
     */
    private static final Map<String, String> KOTLIN_NAMES = merge(BUILT_INS, WIRE_TEXT, COLLECTIONS, RUNTIME_PEERS);

    /**
     * The packages Kotlin imports into every file, whose members therefore need
     * no qualification.
     *
     * <p>
     * Taken from the language's own default-import list. {@code java.lang} is a
     * low-priority default on the JVM only, so it is deliberately absent: a
     * generated common-source file may be compiled for a native or JS target
     * where it does not apply.
     * </p>
     */
    private static final Set<String> DEFAULT_IMPORTED_PACKAGES = Set.of("kotlin", "kotlin.annotation",
        "kotlin.collections", "kotlin.comparisons", "kotlin.io", "kotlin.ranges", "kotlin.sequences", "kotlin.text");

    private KotlinTypeNames() {

        // Not instantiable
    }

    /**
     * Renders a Java type as its Kotlin spelling.
     *
     * @param  type the generated Java type, or {@code null} for no value.
     * @return      the qualified Kotlin type name.
     */
    public static String render(final TypeName type) {

        final String rendered;

        if (type.isPrimitive() || type.isBoxedPrimitive()) {

            rendered = primitive(type);
        } else if (type instanceof final ParameterizedTypeName parameterized) {

            rendered = parameterized(parameterized);
        } else if (type instanceof final ArrayTypeName array) {

            rendered = simplify(LIST) + '<' + render(array.componentType) + '>';
        } else if (type instanceof WildcardTypeName) {

            rendered = STAR_PROJECTION;
        } else {

            rendered = declared(type.toString());
        }

        return rendered;
    }

    /**
     * Renders a Java type as its Kotlin spelling, marked nullable.
     *
     * @param  type the generated Java type.
     * @return      the qualified Kotlin type name followed by {@code ?}.
     */
    public static String renderNullable(final TypeName type) {

        return render(type) + '?';
    }

    /**
     * Whether Kotlin imports a package into every file by default, so its types are named without an
     * import.
     *
     * {@snippet :
     *
     * boolean implicit = KotlinTypeNames.isDefaultImported("kotlin.collections");
     * }
     *
     * @param  packageName the package.
     * @return             {@code true} for {@code kotlin}, {@code kotlin.collections} and the other
     *                     default imports.
     */
    public static boolean isDefaultImported(final String packageName) {

        return DEFAULT_IMPORTED_PACKAGES.contains(packageName);
    }

    private static String primitive(final TypeName type) {

        if (type.isPrimitive()) {

            return declared(type.box().toString());
        }

        return declared(type.toString());
    }

    private static String parameterized(final ParameterizedTypeName type) {

        final String raw = declared(type.rawType.toString());

        if (type.typeArguments.isEmpty()) {

            return raw;
        }
        final StringBuilder rendered = new StringBuilder(raw).append('<');

        for (int index = 0; index < type.typeArguments.size(); index++) {

            if (index > 0) {

                rendered.append(", ");
            }
            rendered.append(render(type.typeArguments.get(index)));
        }

        return rendered.append('>').toString();
    }

    private static String declared(final String qualifiedName) {

        return simplify(KOTLIN_NAMES.getOrDefault(qualifiedName, qualifiedName));
    }

    /**
     * Drops the package from a name Kotlin imports into every file anyway.
     *
     * <p>
     * The Kotlin language imports {@code kotlin.*}, {@code kotlin.collections.*},
     * {@code kotlin.text.*} and their siblings into every file, so writing
     * {@code kotlin.String} rather than {@code String} is noise in a generated
     * file a consumer reads and edits. Only the exact default-imported packages
     * are stripped — a nested package such as {@code kotlin.time.Duration} is
     * left qualified, because it is not among them.
     * </p>
     *
     * @param  kotlinName the Kotlin spelling, possibly qualified.
     * @return            the name as it is written in a Kotlin file.
     */
    private static String simplify(final String kotlinName) {

        final int lastDot = kotlinName.lastIndexOf('.');

        if (lastDot < 0) {

            return kotlinName;
        }

        if (DEFAULT_IMPORTED_PACKAGES.contains(kotlinName.substring(0, lastDot))) {

            return kotlinName.substring(lastDot + 1);
        }

        return kotlinName;
    }

    @SafeVarargs
    private static Map<String, String> merge(final Map<String, String>... sources) {

        final Map<String, String> merged = new LinkedHashMap<>();

        for (final Map<String, String> source: sources) {

            merged.putAll(source);
        }

        return Collections.unmodifiableMap(merged);
    }

    private static Map<String, String> builtInMappings() {

        final Map<String, String> names = new LinkedHashMap<>();

        names.put("java.lang.String", QUALIFIED_STRING);
        names.put("java.lang.CharSequence", "kotlin.CharSequence");
        names.put("java.lang.Boolean", "kotlin.Boolean");
        names.put("java.lang.Byte", "kotlin.Byte");
        names.put("java.lang.Short", "kotlin.Short");
        names.put("java.lang.Integer", "kotlin.Int");
        names.put("java.lang.Long", "kotlin.Long");
        names.put("java.lang.Float", "kotlin.Float");
        names.put("java.lang.Double", "kotlin.Double");
        names.put("java.lang.Character", "kotlin.Char");
        names.put("java.lang.Object", "kotlin.Any");
        names.put("java.lang.Void", QUALIFIED_UNIT);
        names.put("void", QUALIFIED_UNIT);

        return Collections.unmodifiableMap(names);
    }

    private static Map<String, String> wireTextMappings() {

        final Map<String, String> names = new LinkedHashMap<>();

        names.put("java.util.UUID", QUALIFIED_STRING);
        names.put("java.math.BigDecimal", QUALIFIED_STRING);
        names.put("java.math.BigInteger", QUALIFIED_STRING);
        names.put("java.time.Instant", QUALIFIED_STRING);
        names.put("java.time.LocalDate", QUALIFIED_STRING);
        names.put("java.time.LocalDateTime", QUALIFIED_STRING);
        names.put("java.time.LocalTime", QUALIFIED_STRING);
        names.put("java.time.OffsetDateTime", QUALIFIED_STRING);
        names.put("java.time.ZonedDateTime", QUALIFIED_STRING);
        names.put("java.time.Duration", QUALIFIED_STRING);
        names.put("java.net.URI", QUALIFIED_STRING);

        return Collections.unmodifiableMap(names);
    }

    private static Map<String, String> collectionMappings() {

        final Map<String, String> names = new LinkedHashMap<>();

        names.put("java.util.List", LIST);
        names.put("java.util.Collection", LIST);
        names.put("java.util.Set", SET);
        names.put("java.util.Map", MAP);

        return Collections.unmodifiableMap(names);
    }

    private static Map<String, String> runtimePeerMappings() {

        final Map<String, String> names = new LinkedHashMap<>();

        names.put("dev.daymor.ultimanexus.jvm.application.contract.client.ClientFile",
            "dev.daymor.ultimanexus.kmp.client.KmpStoredFile");
        names.put("dev.daymor.ultimanexus.jvm.application.contract.job.JobStatus",
            "dev.daymor.ultimanexus.kmp.client.KmpJobStatus");
        names.put("dev.daymor.ultimanexus.jvm.application.contract.history.HistoryRevisionView",
            "dev.daymor.ultimanexus.kmp.client.KmpHistoryRevision");
        names.put("dev.daymor.ultimanexus.jvm.application.contract.webhook.SubscriptionRequest",
            "dev.daymor.ultimanexus.kmp.client.KmpSubscriptionRequest");
        names.put("dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookRegistration",
            "dev.daymor.ultimanexus.kmp.client.KmpWebhookRegistration");
        names.put("dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookSecret",
            "dev.daymor.ultimanexus.kmp.client.KmpWebhookSecret");
        names.put("dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookSubscription",
            "dev.daymor.ultimanexus.kmp.client.KmpWebhookSubscription");
        names.put("dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookDelivery",
            "dev.daymor.ultimanexus.kmp.client.KmpWebhookDelivery");
        names.put("dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectExport",
            "dev.daymor.ultimanexus.kmp.client.KmpSubjectExport");
        names.put("dev.daymor.ultimanexus.jvm.application.contract.privacy.ErasureReport",
            "dev.daymor.ultimanexus.kmp.client.KmpErasureReport");
        names.put("dev.daymor.ultimanexus.jvm.application.contract.privacy.ErasureRequest",
            "dev.daymor.ultimanexus.kmp.client.KmpErasureRequest");

        return Collections.unmodifiableMap(names);
    }
}
