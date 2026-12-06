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

package dev.daymor.ultimanexus.jvm.processor.common.adapter;

import java.util.Map;

import org.jspecify.annotations.Nullable;

/**
 * The build phase a stack generation runs in, breaking the
 * code-generation cycle created by a backend whose Java types are
 * themselves derived from a generated schema.
 *
 * <p>
 * Two backends have this shape. A jOOQ output adapter is written against
 * the {@code Tables.*} classes the jOOQ code generator derives from the
 * generated migration; a gRPC service implementation is written against
 * the message and stub classes the protobuf compiler derives from the
 * generated {@code .proto}. In both cases the schema is itself emitted by
 * the annotation processor, so a single compilation cannot both produce
 * the schema and compile against types that do not exist yet. The build
 * resolves this with two processor passes selected by the
 * {@value #OPTION} processor option:
 * </p>
 * <ul>
 * <li>{@link #MIGRATIONS} — the first pass emits the schema artefacts
 * (the migration and the {@code .proto}) but withholds the adapters that
 * depend on the tools' output, so it compiles with neither
 * {@code Tables.*} nor the protobuf stubs on the classpath. The
 * schema-consuming code generators then run against what it emitted.</li>
 * <li>{@link #FULL} — the second pass, the default, emits everything
 * including those adapters, now that the generated types are on the
 * classpath.</li>
 * </ul>
 *
 * <p>
 * The phase affects only those schema-derived adapters; every other
 * generated artefact is identical in both passes, so a build using
 * neither backend never sets the option and always runs as
 * {@link #FULL}.
 * </p>
 *
 * {@snippet :
 * PersistPhase phase = PersistPhase.from(processingEnv.getOptions());
 *
 * if (phase.emitsJooqAdapter()) {
 *
 *     // emit the {Entity}OutputPort over Tables.*
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    OutputAdapterKind#JOOQ
 * @since  0.9.0
 */
public enum PersistPhase {

    /**
     * The migration-emitting pass that withholds the jOOQ output adapter
     * so the compilation needs no generated {@code Tables.*}.
     */
    MIGRATIONS,

    /**
     * The full pass — the default — that emits every artefact including
     * the jOOQ output adapter against the generated tables.
     */
    FULL;

    /** The processor option selecting the phase. */
    public static final String OPTION = "ultimanexus.persist.phase";

    /** The option value selecting {@link #MIGRATIONS}. */
    private static final String MIGRATIONS_TOKEN = "migrations";

    /**
     * Resolves the phase from the processor options, defaulting to
     * {@link #FULL} when the {@value #OPTION} option is absent or holds
     * any value other than {@code "migrations"}.
     *
     * @param  options the processor options.
     * @return         the resolved phase, never {@code null}.
     */
    public static PersistPhase from(final Map<String, String> options) {

        final @Nullable String value = options.get(OPTION);

        if (MIGRATIONS_TOKEN.equals(value)) {

            return MIGRATIONS;
        }
        return FULL;
    }

    /**
     * Returns whether this phase emits the jOOQ output adapter.
     *
     * @return {@code true} for {@link #FULL}, {@code false} for
     *         {@link #MIGRATIONS}.
     */
    public boolean emitsJooqAdapter() {

        return this == FULL;
    }

    /**
     * Returns whether this phase emits the adapters written against a
     * code generator's output — the jOOQ tables and the protobuf stubs.
     *
     * <p>
     * The same answer as {@link #emitsJooqAdapter()}, named for the
     * general rule rather than one backend, so an emission site gated on
     * "the generated types exist by now" reads as such.
     * </p>
     *
     * @return {@code true} for {@link #FULL}, {@code false} for
     *         {@link #MIGRATIONS}.
     */
    public boolean emitsSchemaDerivedAdapter() {

        return this == FULL;
    }
}
