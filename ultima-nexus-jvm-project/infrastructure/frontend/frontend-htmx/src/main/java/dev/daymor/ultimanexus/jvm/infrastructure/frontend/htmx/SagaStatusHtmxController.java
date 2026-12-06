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

package dev.daymor.ultimanexus.jvm.infrastructure.frontend.htmx;

import java.util.Objects;

import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import dev.daymor.ultimanexus.jvm.application.contract.saga.SagaLogPort;
import dev.daymor.ultimanexus.jvm.application.contract.saga.SagaStatusView;

/**
 * Serves the read-only saga-status admin page for the htmx frontend.
 *
 * <p>
 * The htmx peer of the Vaadin saga view, rendering the same neutral
 * {@link SagaStatusView} snapshot. When a business transaction did not
 * take effect, this answers which step stopped it and whether anything
 * was left half-applied.
 * </p>
 *
 * <p>
 * The snapshot is taken per request rather than cached: a page whose
 * whole purpose is showing what is happening right now would be actively
 * misleading if it answered from a stale copy.
 * </p>
 *
 * {@snippet :
 * // GET /ui/saga-status renders the most recent saga executions.
 * }
 *
 * @author Malcolm Rozé
 * @see    SagaStatusView
 * @since  0.9.0
 */
@HtmxView
public class SagaStatusHtmxController {

    /** The path the saga page is served at. */
    private static final String PATH = "/ui/saga-status";

    /** The Thymeleaf view rendering the snapshot. */
    private static final String TEMPLATE = "ultima-nexus-frontend/saga-status";

    /** The model attribute carrying the page title. */
    private static final String TITLE_ATTRIBUTE = "title";

    /** The model attribute carrying the executions. */
    private static final String EXECUTIONS_ATTRIBUTE = "unSagaExecutions";

    /** The model attribute carrying the count needing attention. */
    private static final String ATTENTION_ATTRIBUTE = "unSagasNeedingAttention";

    /** The page title. */
    private static final String TITLE = "Saga executions";

    /** Where saga executions are recorded. */
    private final SagaLogPort log;

    /**
     * Creates the controller over the active saga log.
     *
     * @param sagaLog where saga executions are recorded, never
     *                {@code null}.
     */
    public SagaStatusHtmxController(final SagaLogPort sagaLog) {

        this.log = Objects.requireNonNull(sagaLog, "sagaLog");
    }

    /**
     * Renders the most recent saga executions and how each one ended.
     *
     * @param  model the model the template renders from.
     * @return       the view name.
     */
    @GetMapping(PATH)
    public String sagaStatus(final Model model) {

        final SagaStatusView snapshot = SagaStatusView.of(log, SagaStatusView.DEFAULT_LIMIT);

        model.addAttribute(TITLE_ATTRIBUTE, TITLE);
        model.addAttribute(EXECUTIONS_ATTRIBUTE, snapshot.executions());
        model.addAttribute(ATTENTION_ATTRIBUTE, snapshot.needingAttention());
        return TEMPLATE;
    }
}
