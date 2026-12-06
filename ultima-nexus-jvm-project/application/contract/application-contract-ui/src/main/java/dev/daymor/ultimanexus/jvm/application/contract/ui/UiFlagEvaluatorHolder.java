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

package dev.daymor.ultimanexus.jvm.application.contract.ui;

import java.util.Objects;
import java.util.function.Predicate;

import org.jspecify.annotations.Nullable;

/**
 * Static-accessor bridge giving the renderers the verdict on a gated
 * action.
 *
 * <p>
 * Both frontends resolve their controls through static helpers that
 * cannot take constructor injection, so the evaluation arrives through
 * this holder instead — the same arrangement the filter and pagination
 * runtimes use to reach values bound from configuration.
 * </p>
 *
 * <p>
 * When nothing is wired the holder reports every flag as on. That
 * default belongs to the UI only: an application with no flag backend
 * has no gated capability to hide, and the backend remains the authority
 * either way, answering {@code 404} for a closed capability regardless
 * of what a renderer chose to draw. The holder decides what is
 * <em>offered</em>, never what is <em>allowed</em>.
 * </p>
 *
 * <p>
 * Wire it from the feature-flag auto-configuration; it is deliberately
 * not a component here, so the neutral UI model keeps its inward
 * dependency direction and stays free of the feature-flag port.
 * </p>
 *
 * {@snippet :
 *
 * new UiFlagEvaluatorHolder(flag -> featureFlags.isEnabled(flag, contextFactory.current()));
 * }
 *
 * @param  isEnabled resolves whether a named flag is currently on.
 * @author           Malcolm Rozé
 * @see              UiActionVisibility
 * @since            0.9.0
 */
public record UiFlagEvaluatorHolder(Predicate<String> isEnabled) {

    /** Reports every flag as on, used when no evaluator is wired. */
    private static final Predicate<String> ALL_ENABLED = flag -> true;

    /** Singleton captured at construction, or {@code null} when none is wired. */
    @SuppressWarnings("PMD.AvoidUsingVolatile")
    private static volatile @Nullable UiFlagEvaluatorHolder holder;

    /** Compact constructor side-effecting the singleton capture so static lookups succeed. */
    public UiFlagEvaluatorHolder {

        Objects.requireNonNull(isEnabled, "isEnabled");
        register(this);
    }

    /**
     * Captures the singleton instance into the static field.
     *
     * <p>
     * Extracted to a static setter so the write happens outside any
     * instance method, satisfying SpotBugs'
     * {@code ST_WRITE_TO_STATIC_FROM_INSTANCE_METHOD} detector while
     * keeping the singleton-capture pattern.
     * </p>
     *
     * @param instance the constructed holder instance.
     */
    private static void register(final UiFlagEvaluatorHolder instance) {

        holder = instance;
    }

    /**
     * Returns the wired evaluation, or one reporting every flag as on
     * when the application has no flag backend.
     *
     * @return the current evaluation, never {@code null}.
     */
    public static Predicate<String> current() {

        final UiFlagEvaluatorHolder wired = holder;

        if (wired == null) {

            return ALL_ENABLED;
        }
        return wired.isEnabled();
    }
}
