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
 * Generates a JVM frontend for an entity's generated stack.
 *
 * <p>
 * The framework already knows every field, operation, and DTO of a
 * {@link GenerateStack} entity — that is how it emits the controllers.
 * {@code @GenerateFrontend} turns that same internal model into a set of views —
 * a list of the entity, a detail page, and a create-or-edit form — rendered by
 * each frontend backend on the classpath. The frontend-logic layer (what views,
 * fields, and actions exist) and the UI/UX layer (theme and design tokens) stay
 * separate, so a theme swap needs no logic regeneration. Shape what the views
 * contain with {@link ListView} and {@link DetailView}.
 * </p>
 *
 * <p>
 * The same neutral model renders on every JVM backend. Vaadin Flow emits Java
 * view classes; htmx with Thymeleaf emits server-rendered fragments for the
 * views within its ceiling and declares any view beyond it unsupported rather
 * than approximating it. {@link #backends()} selects which renderers emit — an
 * empty value emits for every renderer present. {@link #dataAccess()} chooses
 * whether the views bind to the in-process services (the fullstack monorepo
 * case) or to the generated typed client over HTTP (the frontend-only multi-repo
 * case). Generating a frontend is independent of generating the server: an
 * entity may generate both, or a downstream module may generate only the
 * frontend against an entity it consumes.
 * </p>
 *
 * {@snippet :
 * // Generates a Vaadin and an htmx frontend bound to the in-process BlogPost service
 * @GenerateStack
 * @GenerateFrontend
 * public record BlogPost(@Nullable UUID id, String title, String body) {}
 * }
 *
 * @author Malcolm Rozé
 * @see    GenerateStack
 * @see    GenerateClient
 * @see    ListView
 * @see    DetailView
 * @since  0.9.0
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.CLASS)
public @interface GenerateFrontend {

    /**
     * The route the entity's list page is served at, overriding the derived
     * route. Defaults to the empty string, which derives the route from the
     * entity's REST path (for example {@code /blog-posts} for {@code BlogPost}).
     *
     * @return the route override, or the empty string to derive it.
     */
    String route() default "";

    /**
     * How the generated views reach their data — bound to the in-process
     * services or to the generated typed client over HTTP.
     *
     * @return the data-access strategy; {@link FrontendDataAccess#SERVICE} by
     *         default.
     */
    FrontendDataAccess dataAccess() default FrontendDataAccess.SERVICE;

    /**
     * The frontend backends that emit for this entity, named by their keys (for
     * example {@code "vaadin"}, {@code "htmx"}). Defaults to an empty array,
     * which emits for every in-process frontend renderer present on the
     * classpath.
     *
     * <p>
     * The {@code "compose"} renderer is the exception: it emits Kotlin
     * Multiplatform screens compiled by a separate toolchain, so it is never
     * part of the default set and must be named here. It additionally requires
     * the build to name a multiplatform source root — without one, nothing is
     * written — and the entity to carry {@link GenerateClient}, because the
     * generated screens call the generated multiplatform client; naming
     * {@code "compose"} without a client declaration is a compile error.
     * </p>
     *
     * @return the selected backend keys, or an empty array to emit for every
     *         in-process renderer.
     */
    String[] backends() default {};

    /**
     * Whether the generated views update themselves in real time from the entity's
     * change feed. Requires the entity to expose a stream with
     * {@link ExposeStream}: the Vaadin list view enables server push and reloads
     * when the entity changes, and the htmx list subscribes to the change-feed
     * endpoint over Server-Sent Events and reloads. Defaults to {@code false}, which
     * renders static views that refresh only on navigation.
     *
     * @return {@code true} to generate live-updating views; {@code false} by
     *         default.
     */
    boolean live() default false;

    /**
     * Whether the generated multiplatform screens read from a local store
     * instead of calling the server directly.
     *
     * <p>
     * With an offline store the screen's source of truth is the local store:
     * reads are served from it, a write is accepted into it immediately and
     * queued, and reaching the server becomes a background cycle that reports
     * separately from loading. That is what lets the application be used with
     * no connection, at the cost of the screen showing local truth that may not
     * have reached the server yet.
     * </p>
     *
     * <p>
     * Applies to the {@code "compose"} renderer, whose targets are the ones
     * that lose connectivity; the in-process renderers run beside the server
     * and are unaffected. Defaults to {@code false}, which calls the server
     * directly.
     * </p>
     *
     * @return {@code true} to generate an offline store and sync; {@code false}
     *         by default.
     */
    boolean offline() default false;

    /**
     * Whether the offline repository only queues writes, for an entity the
     * device appends to and never reads back.
     *
     * <p>
     * An append-only record such as a play event or a measurement has no list
     * to browse and no row to edit: pulling its whole history onto the device
     * and storing it would cost time and space for nothing. With this set the
     * generated repository holds only the durable write queue and the push —
     * {@code save}, the pending count and {@code sync} — and the screens, the
     * state holder and the local store are not generated. Queued creates are
     * sent in batches when the entity exposes a bulk create.
     * </p>
     *
     * <p>
     * Implies an offline repository, so {@link #offline()} need not be set
     * beside it. Requires a {@code "compose"} backend and a create the entity
     * exposes; the build fails otherwise. Queued rows survive a restart only on
     * targets with a durable queue (Android, iOS, desktop); in
     * a browser the queue lives in memory.
     * </p>
     *
     * @return {@code true} to generate a write-only offline repository;
     *         {@code false} by default.
     */
    boolean queueOnly() default false;

    /**
     * Whether the multiplatform screens are generated.
     *
     * <p>
     * The {@code "compose"} renderer writes two kinds of file for an entity: the logic an application builds on
     * (the screen state holder and, with {@link #offline()}, the offline repository) and the screens drawn over it
     * (the list, detail and form, their navigation, the screen file scaffolded once for the application to edit, and
     * the theme those screens share). An application that draws its own screens — a player, a custom editor — uses
     * the first and never calls the second, yet every unused screen file is code it compiles, reads and keeps in step.
     * With {@code screens = false} only the state holder and the repository are written; the screen defaults, the
     * navigation graph, the scaffolded screens and the theme are not.
     * </p>
     *
     * <p>
     * Switching it off does not delete files already written: the scaffolded screen file belongs to the
     * application, so the build never removes it. Delete the old {@code *Screens.kt} file (and the shared theme file
     * when no other entity uses it) by hand. Applies to the {@code "compose"} renderer only; naming it without
     * {@code "compose"} among the backends has no effect and is reported as a note. Defaults to {@code true}.
     * </p>
     *
     * @return {@code false} to generate the state holder and repository only; {@code true} by default.
     */
    boolean screens() default true;
}
