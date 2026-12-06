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

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * The neutral reading of an entity's {@code @GenerateFrontend}.
 *
 * <p>
 * Carried on {@link AdapterPlan} when a frontend is requested, this record holds
 * the {@code route} override, the {@code dataAccess} strategy (the enum constant
 * name — {@code SERVICE} or {@code CLIENT} — kept as a string so no annotation
 * type leaks into the neutral layer), and the selected backend keys. An empty
 * {@code route} defers to the entity's derived route; an empty {@code backends}
 * list emits for every frontend renderer present.
 * </p>
 *
 * {@snippet :
 * AdapterPlan plan = SourceAdapterPlanReader.resolve(typeElement);
 * FrontendDirective frontend = plan.frontendDirective();
 *
 * if (frontend != null) {
 *
 *     // emit the neutral UI model, bound per frontend.dataAccess()
 * }
 * }
 *
 * @param  route      the list-page route override, empty to derive it.
 * @param  dataAccess the data-access strategy name — {@code SERVICE} or
 *                    {@code CLIENT}.
 * @param  backends   the selected backend keys, empty to emit for all present.
 * @param  live       whether the generated views update in real time from the
 *                    entity's change feed.
 * @param  output     what the multiplatform renderer writes: how data is kept on the device and whether the screens
 *                    are generated over it.
 * @param  shape      which fields the list and detail views show, from the
 *                    entity's {@code @ListView} and {@code @DetailView}.
 * @param  fields     each field's {@code @UiField} declaration, keyed by field name
 * @author            Malcolm Rozé
 * @see               AdapterPlan
 * @since             0.9.0
 */
public record FrontendDirective(
    String route, String dataAccess, List<String> backends, boolean live, ComposeOutput output, FrontendViewShape shape,
    Map<String, UiFieldDeclaration> fields) {

    /** The {@code CLIENT} data-access strategy name. */
    public static final String CLIENT_ACCESS = "CLIENT";

    /**
     * Canonical constructor enforcing non-null components and defensively copying
     * {@code backends} while preserving its order.
     *
     * @param route      the list-page route override.
     * @param dataAccess the data-access strategy name.
     * @param backends   the selected backend keys.
     * @param live       whether the generated views live-update.
     * @param output     what the multiplatform renderer writes.
     * @param shape      which fields the list and detail views show.
     * @param fields     each field's {@code @UiField} declaration.
     */
    public FrontendDirective {

        Objects.requireNonNull(route, "route");
        Objects.requireNonNull(dataAccess, "dataAccess");
        Objects.requireNonNull(backends, "backends");
        Objects.requireNonNull(shape, "shape");
        Objects.requireNonNull(output, "output");
        backends = Collections.unmodifiableList(new ArrayList<>(backends));
        fields = Collections.unmodifiableMap(new LinkedHashMap<>(fields));
    }

    /**
     * Creates a directive whose fields declare no {@code @UiField}.
     *
     * @param route      the frontend route.
     * @param dataAccess the data access binding.
     * @param backends   the renderers.
     * @param live       whether the views refresh from a change stream.
     * @param offline    whether the multiplatform screens keep a local store.
     * @param shape      the declared view shape.
     */
    public FrontendDirective(
        final String route, final String dataAccess, final List<String> backends, final boolean live,
        final boolean offline, final FrontendViewShape shape) {

        this(route, dataAccess, backends, live, ComposeOutput.of(OfflineMode.of(offline, false)), shape, Map.of());
    }

    /**
     * Creates a directive whose views take their default shape.
     *
     * @param  route      the list-page route override.
     * @param  dataAccess the data-access strategy name.
     * @param  backends   the selected backend keys.
     * @param  live       whether the generated views live-update.
     * @param  offline    whether the generated multiplatform screens read from a
     *                    local store.
     * @return            the directive.
     */
    public static FrontendDirective of(
        final String route, final String dataAccess, final List<String> backends, final boolean live,
        final boolean offline) {

        return new FrontendDirective(route, dataAccess, backends, live, offline, FrontendViewShape.UNSTATED);
    }

    /**
     * Returns this directive with its views taking the given shape.
     *
     * <p>
     * The view annotations are read independently of {@code @GenerateFrontend}
     * and may appear either side of it, so whichever is read last joins the two
     * rather than either one owning the order.
     * </p>
     *
     * @param  newShape the shape the views take.
     * @return          the directive, shaped.
     */
    public FrontendDirective withShape(final FrontendViewShape newShape) {

        return new FrontendDirective(route, dataAccess, backends, live, output, newShape, fields);
    }

    /**
     * Returns this directive with the fields' {@code @UiField} declarations.
     *
     * {@snippet :
     *
     * FrontendDirective declared = directive.withFields(Map.of("trackNumber", declaration));
     * }
     *
     * @param  declarations the declarations, keyed by field name.
     * @return              the directive carrying them.
     */
    public FrontendDirective withFields(final Map<String, UiFieldDeclaration> declarations) {

        return new FrontendDirective(route, dataAccess, backends, live, output, shape, declarations);
    }

    /**
     * Returns this directive with the offline repository only queuing writes.
     *
     * @param  queueing whether the repository queues writes and keeps no rows.
     * @return          the directive.
     */
    public FrontendDirective withQueueOnly(final boolean queueing) {

        return new FrontendDirective(route, dataAccess, backends, live,
            output.withOfflineMode(OfflineMode.of(offline(), queueing)), shape, fields);
    }

    /**
     * Returns this directive with the multiplatform screens generated or left out.
     *
     * @param  generated whether the screens are generated.
     * @return           the directive.
     */
    public FrontendDirective withScreens(final boolean generated) {

        return new FrontendDirective(route, dataAccess, backends, live, output.withScreens(generated), shape, fields);
    }

    /**
     * How the multiplatform frontend keeps data on the device.
     *
     * @return the offline mode.
     */
    public OfflineMode offlineMode() {

        return output.offlineMode();
    }

    /**
     * Whether the multiplatform screens are generated over the logic layer.
     *
     * @return {@code false} when only the state holder and the repository are written.
     */
    public boolean screens() {

        return output.screens();
    }

    /**
     * Whether the multiplatform screens keep a local store or queue.
     *
     * @return {@code true} unless the screens call the server directly.
     */
    public boolean offline() {

        return output.offlineMode().offline();
    }

    /**
     * Whether the offline repository only queues writes.
     *
     * @return {@code true} for the write-only repository.
     */
    public boolean queueOnly() {

        return output.offlineMode() == OfflineMode.QUEUE_ONLY;
    }

    /**
     * Returns one field's {@code @UiField} declaration.
     *
     * @param  field the field's name.
     * @return       the declaration, {@link UiFieldDeclaration#NONE} when the field declares none.
     */
    public UiFieldDeclaration fieldDeclaration(final String field) {

        return fields.getOrDefault(field, UiFieldDeclaration.NONE);
    }

    /**
     * Returns whether the generated frontend binds to the typed client rather
     * than the in-process services.
     *
     * {@snippet :
     *
     * if (frontend.isClientBound()) {
     *
     *     // render against the generated {Entity}Client
     * }
     * }
     *
     * @return {@code true} when the data-access strategy is {@code CLIENT}.
     */
    public boolean isClientBound() {

        return CLIENT_ACCESS.equals(dataAccess);
    }

    /**
     * Returns whether the given backend key should emit for this entity.
     *
     * @param  backendKey the renderer key, for example {@code "vaadin"}.
     * @return            {@code true} when no backends are named (emit for all)
     *                    or the key is among the selected backends.
     */
    public boolean emitsFor(final String backendKey) {

        return backends.isEmpty() || backends.contains(backendKey);
    }
}
