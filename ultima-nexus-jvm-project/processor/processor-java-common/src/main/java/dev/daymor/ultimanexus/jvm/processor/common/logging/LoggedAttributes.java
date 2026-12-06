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

package dev.daymor.ultimanexus.jvm.processor.common.logging;

/**
 * Per-attribute resolved state of the four scalar {@code @Logged}
 * flags paired with whether the user explicitly set each one.
 *
 * <p>
 * The {@code *Set} fields drive the framework observation
 * convention: a tag is emitted only when the user explicitly set the
 * matching attribute on the annotation, so the runtime property
 * controls behaviour for attributes left at their annotation
 * defaults.
 * </p>
 *
 * @param  levelSet     whether the user explicitly set
 *                      {@code @Logged(level = ...)}.
 * @param  arguments    the resolved arguments flag.
 * @param  argumentsSet whether the user explicitly set
 *                      {@code @Logged(arguments = ...)}.
 * @param  entry        the resolved entry flag.
 * @param  entrySet     whether the user explicitly set
 *                      {@code @Logged(entry = ...)}.
 * @param  exit         the resolved exit flag.
 * @param  exitSet      whether the user explicitly set
 *                      {@code @Logged(exit = ...)}.
 * @author              Malcolm Rozé
 * @see                 LoggedConfig
 * @since               0.9.0
 */
public record LoggedAttributes(
    boolean levelSet, boolean arguments, boolean argumentsSet, boolean entry, boolean entrySet, boolean exit,
    boolean exitSet) {

    /** Shared "nothing set" instance used by {@link LoggedConfig#disabled()}. */
    private static final LoggedAttributes UNSET = new LoggedAttributes(false, false, false, true, false, true, false);

    /**
     * Returns the shared instance representing "no attribute was
     * explicitly set" — values are at their annotation defaults
     * (entry / exit on, arguments off) and every {@code *Set} flag is
     * {@code false} so the convention emits no tags.
     *
     * @return the shared unset attributes.
     */
    public static LoggedAttributes unset() {

        return UNSET;
    }
}
