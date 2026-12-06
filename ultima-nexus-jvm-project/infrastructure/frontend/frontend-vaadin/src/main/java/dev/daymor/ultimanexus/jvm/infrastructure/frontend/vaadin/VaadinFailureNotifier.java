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

import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.notification.NotificationVariant;
import com.vaadin.flow.server.ErrorEvent;
import com.vaadin.flow.server.ErrorHandler;
import com.vaadin.flow.server.ServiceInitEvent;
import com.vaadin.flow.server.VaadinServiceInitListener;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import dev.daymor.ultimanexus.jvm.adapter.input.web.exception.WebAdapterException;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiFailure;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiTextResolver;
import dev.daymor.ultimanexus.jvm.application.exception.BaseException;

/**
 * Shows a failed action as a notification rather than as an internal error.
 *
 * <p>
 * The Vaadin peer of the rendered error advice, and necessary for the same
 * reason: an exception escaping a view otherwise reaches the framework's own
 * handler, which replaces the page with a developer-facing overlay naming the
 * exception. A person who pressed *Save* learns only that something broke, in
 * words meant for whoever wrote the code.
 * </p>
 *
 * <p>
 * Registered as a {@link VaadinServiceInitListener}, which is how a session
 * acquires an error handler without every view installing one. The real
 * exception is logged at {@code ERROR}: this hides the detail from the screen,
 * not from the operator.
 * </p>
 *
 * {@snippet :
 *
 * // Registered automatically; a failed action shows a notification instead.
 * }
 *
 * @author Malcolm Rozé
 * @see    UiFailure
 * @since  0.9.0
 */
public final class VaadinFailureNotifier implements VaadinServiceInitListener {

    /** How long the notification stays on screen, in milliseconds. */
    private static final int DURATION_MILLIS = 6000;

    /** Records the exceptions this listener hides from the screen. */
    private static final Logger LOGGER = LoggerFactory.getLogger(VaadinFailureNotifier.class);

    /** Serialization version. */
    private static final long serialVersionUID = 1L;

    /** Translates the sentence before it reaches the notification. */
    private final UiTextResolver text;

    /**
     * Wires the notifier to the resolver that translates its messages.
     *
     * @param textResolver resolves the failure's key against the UI's locale.
     */
    public VaadinFailureNotifier(final UiTextResolver textResolver) {

        this.text = textResolver;
    }

    /**
     * The handler this listener installs on a session.
     *
     * <p>
     * Exposed rather than built inline so the behaviour a person actually sees can be
     * driven directly: Vaadin's own session-init firing is not public, so a test that
     * could only call {@link #serviceInit} would install nothing and silently assert
     * against Vaadin's default handler instead of this one.
     * </p>
     *
     * @return the error handler showing a failure as a notification.
     */
    public ErrorHandler handler() {

        return new NotifyingHandler(text);
    }

    @Override
    public void serviceInit(final ServiceInitEvent event) {

        event.getSource().addSessionInitListener(sessionInit -> sessionInit.getSession().setErrorHandler(handler()));
    }

    /**
     * The handler a session installs, showing the failure and logging the cause.
     *
     * <p>
     * Nested rather than separate because it is the one thing this listener
     * exists to install, and it carries no state of its own.
     * </p>
     */
    private static final class NotifyingHandler implements ErrorHandler {

        /** Serialization version. */
        private static final long serialVersionUID = 1L;

        /** Translates the sentence shown. */
        private final UiTextResolver text;

        NotifyingHandler(final UiTextResolver textResolver) {

            this.text = textResolver;
        }

        @Override
        public void error(final ErrorEvent event) {

            if (LOGGER.isErrorEnabled()) {

                LOGGER.error("Unhandled failure in a view", event.getThrowable());
            }
            // The update has to be scheduled onto the UI rather than run here: the error may
            // surface on a background thread, where touching the component tree is unsafe.
            final UI ui = UI.getCurrent();

            if (ui != null) {

                final UiFailure failure = classify(event.getThrowable());
                ui.access(() -> show(failure));
            }
        }

        // Vaadin wraps what a listener threw, so the framework exception is looked for along the
        // cause chain; its status comes from the one table the REST layer answers with.
        private static UiFailure classify(final Throwable thrown) {

            for (Throwable cause = thrown; cause != null; cause = cause.getCause()) {

                if (cause instanceof final BaseException framework) {

                    return classifyFramework(framework);
                }
            }

            return UiFailure.UNKNOWN;
        }

        private static UiFailure classifyFramework(final BaseException framework) {

            return UiFailure.ofStatus(new WebAdapterException(framework).getStatus());
        }

        private void show(final UiFailure failure) {

            final Notification notification
                = Notification.show(text.resolve(failure), DURATION_MILLIS, Notification.Position.BOTTOM_START);
            notification.addThemeVariants(NotificationVariant.LUMO_ERROR);
        }
    }
}
