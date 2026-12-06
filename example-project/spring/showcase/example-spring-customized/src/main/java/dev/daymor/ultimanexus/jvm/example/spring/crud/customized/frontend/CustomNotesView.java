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

package dev.daymor.ultimanexus.jvm.example.spring.crud.customized.frontend;

import java.io.Serial;

import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.router.Route;

/**
 * A hand-written Vaadin view claiming the {@code deliveryNotes} route to demonstrate the
 * frontend escape hatch.
 *
 * <p>
 * The generated {@code DeliveryNoteListView} carries {@code @Route(registerAtStartup =
 * false)}, so the framework's route registrar registers it only when no other view
 * has claimed {@code deliveryNotes}. This view claims that path with an ordinary
 * {@code @Route}, so it transparently wins and replaces the generated list view
 * with no change to any generated code — the escape hatch a real application uses
 * to override a single generated page while keeping generation for the rest.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@Route("delivery-notes")
public final class CustomNotesView extends VerticalLayout {

    /** The stable DOM id the functional test asserts on to prove this view won. */
    public static final String MARKER_ID = "custom-deliveryNotes-view";

    /** Serialization version. */
    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * Builds the hand-written deliveryNotes view.
     */
    public CustomNotesView() {

        super();
        final H1 heading = new H1("Custom deliveryNotes");
        heading.setId(MARKER_ID);
        add(heading);
    }
}
