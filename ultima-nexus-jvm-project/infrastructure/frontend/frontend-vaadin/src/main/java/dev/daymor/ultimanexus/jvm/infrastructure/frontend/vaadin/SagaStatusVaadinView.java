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

package dev.daymor.ultimanexus.jvm.infrastructure.frontend.vaadin;

import java.io.Serial;

import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;

import dev.daymor.ultimanexus.jvm.application.contract.saga.SagaStatusView;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiOpsText;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiText;

/**
 * Read-only admin view listing recent saga executions and how each one
 * ended.
 *
 * <p>
 * The Vaadin rendering of the neutral {@link SagaStatusView} snapshot.
 * When a business transaction did not take effect, this answers which
 * step stopped it and whether anything was left half-applied — without a
 * log dive.
 * </p>
 *
 * <p>
 * The snapshot is passed in rather than read here, so the view holds no
 * saga logic and renders identically whether the log is in memory or in
 * a database.
 * </p>
 *
 * {@snippet :
 *
 * SagaStatusView snapshot = SagaStatusView.of(log, SagaStatusView.DEFAULT_LIMIT);
 *
 * SagaStatusVaadinView view = new SagaStatusVaadinView(snapshot);
 * }
 *
 * @author Malcolm Rozé
 * @see    SagaStatusView
 * @since  0.9.0
 */
public final class SagaStatusVaadinView extends VerticalLayout {

    /** The stable DOM id of the saga grid, for tests and styling. */
    public static final String GRID_ID = "un-saga-status";

    /** Serialization version. */
    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * Builds the saga-status view over the given snapshot.
     *
     * @param snapshot the recent executions and their outcomes.
     */
    public SagaStatusVaadinView(final SagaStatusView snapshot) {

        super();

        final Grid<SagaStatusView.Entry> grid = new Grid<>(SagaStatusView.Entry.class, false);
        grid.setId(GRID_ID);
        grid.addColumn(SagaStatusView.Entry::sagaName).setHeader(VaadinText.of(UiOpsText.SAGA));
        grid.addColumn(SagaStatusView.Entry::status).setHeader(VaadinText.of(UiText.STATUS));
        grid.addColumn(SagaStatusView::describeConsistency).setHeader(VaadinText.of(UiOpsText.CONSISTENCY));
        grid.addColumn(SagaStatusView.Entry::failedStep).setHeader(VaadinText.of(UiOpsText.FAILED_STEP));
        grid.setItems(snapshot.executions());

        add(new H2(VaadinText.of(UiOpsText.SAGA_EXECUTIONS)), grid);
    }
}
