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

package dev.daymor.ultimanexus.jvm.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Exposes an entity's write use cases over a command-line transport — a
 * driving input adapter that is the peer of {@link ExposeRest} and
 * {@link ExposeMessaging}.
 *
 * <p>
 * A CLI adapter drives the same write use cases a controller or a
 * broker message would, from arguments passed on the command line: the
 * framework generates a command group with one subcommand per carried
 * write operation, each rebuilding the model from the supplied argument
 * and calling the matching input port. It is the transport of choice
 * for scripting, cron jobs, CI pipelines, and local administration —
 * driving a write without an HTTP surface or a running broker.
 * </p>
 *
 * {@snippet :
 * // A CLI-driven entity: reachable as `<app> dispatch save --body '{...}'`
 * @GenerateStack
 * @ExposeCli(command = "dispatch")
 * public record Dispatch(@Nullable UUID id, String reference) {}
 * }
 *
 * <p>
 * Naming {@code @ExposeCli} adds the CLI input adapter without removing
 * any other transport or the default JPA persistence: an entity can
 * accept the same writes over REST, messaging, and the command line at
 * once. The command surface and the persistence output are independent —
 * the CLI adapter drives the transport-neutral use cases and never
 * couples to a specific store.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    ExposeRest
 * @see    ExposeMessaging
 * @since  0.9.0
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.CLASS)
public @interface ExposeCli {

    /**
     * The name of the generated command group the entity's write
     * subcommands are nested under.
     *
     * <p>
     * When empty (the default), the command name is auto-derived from the
     * entity name in lower-case (for example {@code Dispatch} becomes
     * {@code dispatch}). The write subcommands ({@code save},
     * {@code update}, {@code delete}, ...) are nested under it, so a save
     * is invoked as {@code <app> <command> save}.
     * </p>
     *
     * @return the command-group name, or empty for auto-derivation
     */
    String command() default "";

    /**
     * Which lifecycle operations the CLI adapter carries.
     *
     * <p>
     * {@code "SAVE"}, {@code "UPDATE_BY_ID"}, {@code "DELETE_BY_ID"},
     * and the other {@link CrudOperation} names. Empty (the default)
     * carries every write operation enabled on the core, so the CLI
     * surface matches the REST surface; a non-empty set carries only the
     * named subset, letting a core expose full CRUD over REST while
     * accepting only, say, {@code SAVE} over the command line.
     * </p>
     *
     * @return the operation names, or empty for all
     */
    String[] operations() default {};
}
