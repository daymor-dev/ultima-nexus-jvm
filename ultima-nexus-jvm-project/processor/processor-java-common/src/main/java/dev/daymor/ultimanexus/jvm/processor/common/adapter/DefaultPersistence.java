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

import java.util.Locale;
import java.util.Map;

import org.jspecify.annotations.Nullable;

/**
 * The persistence backend an entity gets when it names none of its own.
 *
 * <p>
 * An entity that carries no {@code @Persist*} annotation still needs a
 * store, so the generator applies a conventional default. Which default
 * is correct is a property of the application's stack, not of the
 * entity: an application built on the JPA stack wants a Spring Data
 * repository, one built on the jOOQ stack wants a jOOQ adapter, and one
 * built on the reactive stack wants R2DBC. Hard-coding {@link
 * OutputAdapterKind#JPA} makes an entity generate a repository whose
 * runtime support the application does not even have on its classpath.
 * </p>
 *
 * <p>
 * The build knows which stack it assembled, so it passes that answer in
 * through the {@value #OPTION} processor option and the generator
 * applies it. An entity naming its own {@code @Persist*} annotation is
 * unaffected — an explicit choice always wins over the default.
 * </p>
 *
 * <p>
 * The same answer settles the default <em>input</em> transport, because
 * the two halves of a stack cannot disagree: a reactive store is
 * reached over a reactive controller, and a blocking store over an MVC
 * one. Defaulting the input to blocking REST on a reactive stack emits
 * a servlet input adapter against a {@code Flow.Publisher}-returning
 * service, which does not compile. An entity naming its own
 * {@code @Expose*} annotation keeps that choice here too.
 * </p>
 *
 * {@snippet :
 *
 * DefaultPersistence persistence = DefaultPersistence.from(processingEnv.getOptions());
 *
 * AdapterPlan plan = SourceAdapterPlanReader.resolve(source, persistence);
 * }
 *
 * @author Malcolm Rozé
 * @see    OutputAdapterKind
 * @see    PersistPhase
 * @since  0.9.0
 */
public enum DefaultPersistence {

    /** A Spring Data JPA repository — the default when the option is absent. */
    JPA(OutputAdapterKind.JPA, InputAdapterKind.REST),

    /** A jOOQ adapter over the generated {@code Tables.*} classes. */
    JOOQ(OutputAdapterKind.JOOQ, InputAdapterKind.REST),

    /** A blocking Spring Data JDBC adapter over {@code JdbcAggregateTemplate}. */
    JDBC(OutputAdapterKind.JDBC, InputAdapterKind.REST),

    /** A reactive Spring Data R2DBC adapter. */
    R2DBC(OutputAdapterKind.R2DBC, InputAdapterKind.REACTIVE_REST);

    /** The processor option selecting the default persistence backend. */
    public static final String OPTION = "ultimanexus.persist.default";

    /** The output adapter this default resolves to. */
    private final OutputAdapterKind adapterKind;

    /** The input transport this default pairs with. */
    private final InputAdapterKind inputKind;

    DefaultPersistence(final OutputAdapterKind kind, final InputAdapterKind input) {

        this.adapterKind = kind;
        this.inputKind = input;
    }

    /**
     * Resolves the default backend from the processor options,
     * defaulting to {@link #JPA} when the {@value #OPTION} option is
     * absent or holds a value naming no known backend.
     *
     * <p>
     * An unrecognised value falls back rather than failing: the option
     * is set by the build's convention plugin, and a stack the running
     * processor does not know about must not break a compilation that
     * would otherwise succeed.
     * </p>
     *
     * @param  options the processor options.
     * @return         the resolved default, never {@code null}.
     */
    public static DefaultPersistence from(final Map<String, String> options) {

        final @Nullable String value = options.get(OPTION);

        if (value == null) {

            return JPA;
        }
        final String token = value.trim().toUpperCase(Locale.ROOT);

        for (final DefaultPersistence candidate: values()) {

            if (candidate.name().equals(token)) {

                return candidate;
            }
        }
        return JPA;
    }

    /**
     * Returns the output adapter this default selects.
     *
     * @return the output adapter kind, never {@code null}.
     */
    public OutputAdapterKind outputAdapterKind() {

        return adapterKind;
    }

    /**
     * Returns the input transport this stack's entities get when they
     * name no {@code @Expose*} adapter of their own.
     *
     * @return the input adapter kind, never {@code null}.
     */
    public InputAdapterKind inputAdapterKind() {

        return inputKind;
    }
}
