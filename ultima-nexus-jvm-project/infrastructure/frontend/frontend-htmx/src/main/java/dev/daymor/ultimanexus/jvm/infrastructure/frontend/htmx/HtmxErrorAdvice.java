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

import java.util.OptionalInt;

import jakarta.servlet.http.HttpServletRequest;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.servlet.ModelAndView;

import dev.daymor.ultimanexus.jvm.adapter.input.web.exception.WebAdapterException;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiFailure;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiTextResolver;
import dev.daymor.ultimanexus.jvm.application.exception.BaseException;
import dev.daymor.ultimanexus.jvm.application.exception.TenantRequiredException;

/**
 * Renders a failed page request as a message rather than as an error page.
 *
 * <p>
 * The rendered peer of the REST layer's own catch-all, and necessary for the
 * same reason: without it a failure leaves the generated controller, reaches
 * the container's default error page, and shows whoever is looking at the
 * screen a stack trace. Scoped to {@code @Controller} so it governs the
 * rendered pages only — a REST controller keeps answering with a problem
 * detail, which is what its callers parse.
 * </p>
 *
 * <p>
 * The failure is classified from its HTTP status where it carries one, so a
 * rejected credential and a refused value read differently, and falls back to
 * {@link UiFailure#UNKNOWN} otherwise. A framework exception carries the status
 * the REST layer answers it with, so an unknown row renders as "not found" with
 * a {@code 404} on both surfaces. The real exception is logged at
 * {@code ERROR}: this hides the detail from the page, not from the operator.
 * </p>
 *
 * {@snippet :
 *
 * // Registered automatically; the shared layout renders ${unFailure}.
 * }
 *
 * @author Malcolm Rozé
 * @see    UiFailure
 * @since  0.9.0
 */
@ControllerAdvice(annotations = HtmxView.class)
public class HtmxErrorAdvice {

    /** The model key carrying the failure a page renders. */
    public static final String FAILURE_KEY = "unFailure";

    /** The view rendering a failure on its own page. */
    public static final String ERROR_VIEW = "ultima-nexus-frontend/error";

    /** The model key carrying the path a retry repeats. */
    public static final String RETRY_PATH_KEY = "unRetryPath";

    /** The model key carrying the already-translated sentence a page shows. */
    public static final String MESSAGE_KEY = "unFailureMessage";

    /** Records the exceptions this advice hides from the page. */
    private static final Logger LOGGER = LoggerFactory.getLogger(HtmxErrorAdvice.class);

    /** Translates the sentence before it reaches the template. */
    private final UiTextResolver text;

    /**
     * Wires the advice to the resolver that translates its messages.
     *
     * @param textResolver resolves the failure's key against the request locale.
     */
    public HtmxErrorAdvice(final UiTextResolver textResolver) {

        this.text = textResolver;
    }

    /**
     * Renders any failure a page request raised.
     *
     * @param  exception the failure raised while handling the request.
     * @param  request   the request that failed, supplying the path a retry
     *                   repeats.
     * @return           the error view carrying a message and, where retrying
     *                   could help, the offer to.
     */
    @ExceptionHandler(Exception.class)
    public ModelAndView handleFailure(final Exception exception, final HttpServletRequest request) {

        if (LOGGER.isErrorEnabled()) {

            LOGGER.error("Unhandled failure rendering a page", exception);
        }
        final UiFailure failure = classify(exception);
        final ModelAndView view = new ModelAndView(ERROR_VIEW);
        view.addObject(FAILURE_KEY, failure);
        // Resolved here rather than in the template: a Thymeleaf expression calling the resolver
        // would put the lookup — and its fallback rule — into every page that renders a failure.
        view.addObject(MESSAGE_KEY, text.resolve(failure));
        // The path travels through the model rather than being read from the template, because
        // Thymeleaf no longer exposes the request object to an expression.
        view.addObject(RETRY_PATH_KEY, request.getRequestURI());
        view.setStatus(statusOf(exception));

        return view;
    }

    private static UiFailure classify(final Exception exception) {

        final OptionalInt status = statusCarriedBy(exception);

        if (status.isPresent()) {

            return UiFailure.ofStatus(status.getAsInt());
        }

        return UiFailure.UNKNOWN;
    }

    private static HttpStatus statusOf(final Exception exception) {

        return HttpStatus.valueOf(statusCarriedBy(exception).orElse(HttpStatus.INTERNAL_SERVER_ERROR.value()));
    }

    // Spring's own ErrorResponse reports a status without this module knowing the exception's type,
    // and the framework's exceptions take theirs from the one table the REST layer answers with,
    // so a failure reads the same on a page as it does to an API caller.
    // A transaction manager opening a tenant-scoped JPA session reports a missing tenant wrapped in its own exception.
    private static OptionalInt statusCarriedBy(final Exception exception) {

        final TenantRequiredException missingTenant = TenantRequiredException.foundIn(exception).orElse(null);

        if (missingTenant != null) {

            return OptionalInt.of(new WebAdapterException(missingTenant).getStatus());
        }
        return switch (exception) {

            case final ErrorResponse response -> OptionalInt.of(response.getStatusCode().value());
            case final BaseException framework -> OptionalInt.of(new WebAdapterException(framework).getStatus());
            default -> OptionalInt.empty();
        };
    }
}
