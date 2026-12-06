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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.deprecation;

import java.lang.reflect.Method;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.web.method.HandlerMethod;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doReturn;

/**
 * Unit tests for {@link DeprecationHeaderInterceptor}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class DeprecationHeaderInterceptorTest {

    /** ISO-8601 deprecation date shared by every fixture controller. */
    private static final String DEPRECATED_SINCE_DATE = "2026-06-01";

    /** Unix-epoch seconds for {@code 2026-06-01T00:00:00Z}. */
    private static final long DEPRECATED_SINCE_EPOCH = 1_780_272_000L;

    /** Successor URL shared across multiple assertions. */
    private static final String SUCCESSOR_URL = "https://api.example.com/v2/tags";

    /** Expected IMF-fixdate rendering of {@code 2026-12-31} (class-level sunset fixture). */
    private static final String CLASS_SUNSET_IMF = "Thu, 31 Dec 2026 00:00:00 GMT";

    /** Expected IMF-fixdate rendering of {@code 2029-06-30} (method-level sunset fixture). */
    private static final String METHOD_SUNSET_IMF = "Sat, 30 Jun 2029 00:00:00 GMT";

    /** Format string for the {@code Link; rel="successor-version"} header value. */
    private static final String LINK_HEADER_TEMPLATE = "<%s>; rel=\"successor-version\"";

    @Test
    void shouldSkipWhenHandlerIsNotHandlerMethod() {

        final DeprecationHeaderInterceptor interceptor = new DeprecationHeaderInterceptor();
        final HttpServletRequest request = Mockito.mock(HttpServletRequest.class);
        final HttpServletResponse response = Mockito.mock(HttpServletResponse.class);

        final boolean proceed = interceptor.preHandle(request, response, new Object());

        assertThat(proceed).isTrue();
        Mockito.verifyNoInteractions(response);
    }

    @Test
    void shouldSkipWhenControllerIsNotDeprecated() throws NoSuchMethodException {

        final DeprecationHeaderInterceptor interceptor = new DeprecationHeaderInterceptor();
        final HandlerMethod handlerMethod = handlerMethodOn(PlainController.class);
        final HttpServletRequest request = Mockito.mock(HttpServletRequest.class);
        final HttpServletResponse response = Mockito.mock(HttpServletResponse.class);

        final boolean proceed = interceptor.preHandle(request, response, handlerMethod);

        assertThat(proceed).isTrue();
        Mockito.verifyNoInteractions(response);
    }

    @Test
    void shouldEmitDeprecationAndSunsetAndLinkHeadersWhenAllAttributesSet() throws NoSuchMethodException {

        final DeprecationHeaderInterceptor interceptor = new DeprecationHeaderInterceptor();
        final HandlerMethod handlerMethod = handlerMethodOn(FullyDeprecatedController.class);
        final HttpServletRequest request = Mockito.mock(HttpServletRequest.class);
        final HttpServletResponse response = Mockito.mock(HttpServletResponse.class);

        interceptor.preHandle(request, response, handlerMethod);

        Mockito.verify(response)
            .setHeader(DeprecationHeaderInterceptor.DEPRECATION_HEADER, "@" + DEPRECATED_SINCE_EPOCH);
        Mockito.verify(response).setHeader(DeprecationHeaderInterceptor.SUNSET_HEADER, CLASS_SUNSET_IMF);
        Mockito.verify(response)
            .addHeader(DeprecationHeaderInterceptor.LINK_HEADER, LINK_HEADER_TEMPLATE.formatted(SUCCESSOR_URL));
    }

    @Test
    void shouldEmitDeprecationOnlyWhenSunsetAndReplacedByAreEmpty() throws NoSuchMethodException {

        final DeprecationHeaderInterceptor interceptor = new DeprecationHeaderInterceptor();
        final HandlerMethod handlerMethod = handlerMethodOn(MinimallyDeprecatedController.class);
        final HttpServletRequest request = Mockito.mock(HttpServletRequest.class);
        final HttpServletResponse response = Mockito.mock(HttpServletResponse.class);

        interceptor.preHandle(request, response, handlerMethod);

        Mockito.verify(response)
            .setHeader(DeprecationHeaderInterceptor.DEPRECATION_HEADER, "@" + DEPRECATED_SINCE_EPOCH);
        Mockito.verify(response, Mockito.never())
            .setHeader(Mockito.eq(DeprecationHeaderInterceptor.SUNSET_HEADER), Mockito.anyString());
        Mockito.verify(response, Mockito.never())
            .addHeader(Mockito.eq(DeprecationHeaderInterceptor.LINK_HEADER), Mockito.anyString());
    }

    @Test
    void shouldSwallowMalformedDateAndContinueProcessingRequest() throws NoSuchMethodException {

        final DeprecationHeaderInterceptor interceptor = new DeprecationHeaderInterceptor();
        final HandlerMethod handlerMethod = handlerMethodOn(MalformedDateController.class);
        final HttpServletRequest request = Mockito.mock(HttpServletRequest.class);
        final HttpServletResponse response = Mockito.mock(HttpServletResponse.class);

        final boolean proceed = interceptor.preHandle(request, response, handlerMethod);

        assertThat(proceed).isTrue();
        Mockito.verify(response, Mockito.never())
            .setHeader(Mockito.eq(DeprecationHeaderInterceptor.DEPRECATION_HEADER), Mockito.anyString());
    }

    @Test
    void shouldEmitMethodLevelHeadersWhenMethodCarriesAnnotationOnPlainController() throws NoSuchMethodException {

        final DeprecationHeaderInterceptor interceptor = new DeprecationHeaderInterceptor();
        final HandlerMethod handlerMethod = handlerMethodOn(PlainController.class, "deprecatedHandle");
        final HttpServletRequest request = Mockito.mock(HttpServletRequest.class);
        final HttpServletResponse response = Mockito.mock(HttpServletResponse.class);

        interceptor.preHandle(request, response, handlerMethod);

        Mockito.verify(response)
            .setHeader(DeprecationHeaderInterceptor.DEPRECATION_HEADER, "@" + DEPRECATED_SINCE_EPOCH);
        Mockito.verify(response).setHeader(DeprecationHeaderInterceptor.SUNSET_HEADER, CLASS_SUNSET_IMF);
        Mockito.verify(response)
            .addHeader(DeprecationHeaderInterceptor.LINK_HEADER, LINK_HEADER_TEMPLATE.formatted(SUCCESSOR_URL));
    }

    @Test
    void shouldPreferMethodLevelAnnotationOverClassLevelAnnotation() throws NoSuchMethodException {

        final DeprecationHeaderInterceptor interceptor = new DeprecationHeaderInterceptor();
        final HandlerMethod handlerMethod = handlerMethodOn(MixedDeprecationController.class, "methodLevel");
        final HttpServletRequest request = Mockito.mock(HttpServletRequest.class);
        final HttpServletResponse response = Mockito.mock(HttpServletResponse.class);

        interceptor.preHandle(request, response, handlerMethod);

        Mockito.verify(response).setHeader(DeprecationHeaderInterceptor.SUNSET_HEADER, METHOD_SUNSET_IMF);
        Mockito.verify(response, Mockito.never())
            .setHeader(DeprecationHeaderInterceptor.SUNSET_HEADER, CLASS_SUNSET_IMF);
    }

    @Test
    void shouldFallBackToClassLevelAnnotationWhenMethodHasNone() throws NoSuchMethodException {

        final DeprecationHeaderInterceptor interceptor = new DeprecationHeaderInterceptor();
        final HandlerMethod handlerMethod = handlerMethodOn(MixedDeprecationController.class, "classLevelFallback");
        final HttpServletRequest request = Mockito.mock(HttpServletRequest.class);
        final HttpServletResponse response = Mockito.mock(HttpServletResponse.class);

        interceptor.preHandle(request, response, handlerMethod);

        Mockito.verify(response).setHeader(DeprecationHeaderInterceptor.SUNSET_HEADER, CLASS_SUNSET_IMF);
    }

    @Test
    void shouldAllowMethodToOptOutOfClassLevelDeprecationViaEmptyAnnotation() throws NoSuchMethodException {

        final DeprecationHeaderInterceptor interceptor = new DeprecationHeaderInterceptor();
        final HandlerMethod handlerMethod = handlerMethodOn(MixedDeprecationController.class, "optOut");
        final HttpServletRequest request = Mockito.mock(HttpServletRequest.class);
        final HttpServletResponse response = Mockito.mock(HttpServletResponse.class);

        interceptor.preHandle(request, response, handlerMethod);

        Mockito.verify(response, Mockito.never())
            .setHeader(Mockito.eq(DeprecationHeaderInterceptor.DEPRECATION_HEADER), Mockito.anyString());
        Mockito.verify(response, Mockito.never())
            .setHeader(Mockito.eq(DeprecationHeaderInterceptor.SUNSET_HEADER), Mockito.anyString());
        Mockito.verify(response, Mockito.never())
            .addHeader(Mockito.eq(DeprecationHeaderInterceptor.LINK_HEADER), Mockito.anyString());
    }

    private static HandlerMethod handlerMethodOn(final Class<?> controller) throws NoSuchMethodException {

        return handlerMethodOn(controller, "handle");
    }

    private static HandlerMethod handlerMethodOn(final Class<?> controller, final String methodName)
        throws NoSuchMethodException {

        final Method method = controller.getDeclaredMethod(methodName);
        final HandlerMethod handlerMethod = Mockito.mock(HandlerMethod.class);
        doReturn(controller).when(handlerMethod).getBeanType();
        doReturn(method.getAnnotation(DeprecatedApi.class)).when(handlerMethod)
            .getMethodAnnotation(DeprecatedApi.class);
        return handlerMethod;
    }

    static class PlainController {

        void handle() {

            // No-op
        }

        @DeprecatedApi(
            deprecatedSince = DEPRECATED_SINCE_DATE,
            sunsetAt = "2026-12-31",
            replacedBy = "https://api.example.com/v2/tags")
        void deprecatedHandle() {

            // No-op
        }
    }

    @DeprecatedApi(deprecatedSince = DEPRECATED_SINCE_DATE, sunsetAt = "2026-12-31")
    static class MixedDeprecationController {

        @DeprecatedApi(deprecatedSince = "2029-06-01", sunsetAt = "2029-06-30")
        void methodLevel() {

            // No-op
        }

        void classLevelFallback() {

            // No-op
        }

        @DeprecatedApi
        void optOut() {

            // No-op
        }
    }

    @DeprecatedApi(
        deprecatedSince = DEPRECATED_SINCE_DATE,
        sunsetAt = "2026-12-31",
        replacedBy = "https://api.example.com/v2/tags")
    static class FullyDeprecatedController {

        void handle() {

            // No-op
        }
    }

    @DeprecatedApi(deprecatedSince = DEPRECATED_SINCE_DATE)
    static class MinimallyDeprecatedController {

        void handle() {

            // No-op
        }
    }

    @DeprecatedApi(deprecatedSince = "not-a-real-date")
    static class MalformedDateController {

        void handle() {

            // No-op
        }
    }
}
