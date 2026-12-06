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

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.ModelAndView;

import dev.daymor.ultimanexus.jvm.application.contract.ui.UiFailure;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiTextResolver;
import dev.daymor.ultimanexus.jvm.application.exception.NotFoundException;
import dev.daymor.ultimanexus.jvm.application.exception.RowOwnershipViolationException;
import dev.daymor.ultimanexus.jvm.application.exception.TenantRequiredException;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the rendered-failure advice.
 *
 * <p>
 * The wording is the contract: a vendor's own message must never reach the model,
 * and a failure carrying a status must be classified by it. Which controllers the
 * advice applies to is decided by the {@link HtmxView} marker at registration, so
 * that is covered where a context exists rather than here.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class HtmxErrorAdviceTest {

    /** The path the requests in these tests fail on. */
    private static final String PATH = "/ui/depots";

    /** The entity the framework's failures in these tests are about. */
    private static final String ENTITY = "Depot";

    /** A vendor message that must never reach a page. */
    private static final String VENDOR_MESSAGE = "could not execute statement";

    /** The advice under test, translating nothing so the wording is the enum's. */
    private final HtmxErrorAdvice advice = new HtmxErrorAdvice(UiTextResolver.identity());

    private ModelAndView renderFailure(final Exception raised) {

        return advice.handleFailure(raised, new MockHttpServletRequest("GET", PATH));
    }

    @Test
    void shouldRenderTheErrorViewForOnePageRequest() {

        final ModelAndView view = renderFailure(new IllegalStateException(VENDOR_MESSAGE));

        assertThat(view.getViewName()).isEqualTo(HtmxErrorAdvice.ERROR_VIEW);
        assertThat(view.getModel()).containsEntry(HtmxErrorAdvice.FAILURE_KEY, UiFailure.UNKNOWN);
        assertThat(view.getStatus()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
    }

    // The vendor's own words must never reach the page — the whole reason this advice renders a
    // closed vocabulary instead of the exception's message.
    @Test
    void shouldNeverPutTheExceptionMessageInTheModel() {

        final ModelAndView view = renderFailure(new IllegalStateException(VENDOR_MESSAGE));

        assertThat(view.getModel().values())
            .noneSatisfy(value -> assertThat(String.valueOf(value)).contains(VENDOR_MESSAGE));
        assertThat(view.getModel()).containsEntry(HtmxErrorAdvice.MESSAGE_KEY, UiFailure.UNKNOWN.message());
    }

    @Test
    void shouldClassifyTheFailureFromItsStatus() {

        final ModelAndView view = renderFailure(new ResponseStatusException(HttpStatus.NOT_FOUND));

        assertThat(view.getModel()).containsEntry(HtmxErrorAdvice.FAILURE_KEY, UiFailure.NOT_FOUND);
        assertThat(view.getStatus()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    // A framework exception carries no Spring status of its own; the page must answer it with the status the
    // REST layer answers it with, or an unknown row renders as a server failure.
    @Test
    void shouldAnswerUnknownRowAsNotFoundWhenTheFrameworkReportsIt() {

        final ModelAndView view = renderFailure(new NotFoundException(ENTITY, "d-1"));

        assertThat(view.getModel()).containsEntry(HtmxErrorAdvice.FAILURE_KEY, UiFailure.NOT_FOUND);
        assertThat(view.getStatus()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    // A transaction manager opening a tenant-scoped JPA session reports the missing tenant wrapped in its own
    // exception; the page must still answer it as the caller's mistake, like the REST layer does.
    @Test
    void shouldAnswerMissingTenantAsBadRequestWhenItArrivesWrapped() {

        final ModelAndView view = renderFailure(
            new IllegalStateException("Could not open JPA EntityManager", new TenantRequiredException()));

        assertThat(view.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void shouldAnswerForbiddenRowAsForbiddenWhenTheFrameworkReportsIt() {

        final ModelAndView view = renderFailure(new RowOwnershipViolationException(ENTITY));

        assertThat(view.getModel()).containsEntry(HtmxErrorAdvice.FAILURE_KEY, UiFailure.FORBIDDEN);
        assertThat(view.getStatus()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void shouldOfferTheRetryPathSoOnePageCanRepeatTheRequest() {

        final ModelAndView view = renderFailure(new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE));

        assertThat(view.getModel()).containsEntry(HtmxErrorAdvice.RETRY_PATH_KEY, PATH);
    }
}
