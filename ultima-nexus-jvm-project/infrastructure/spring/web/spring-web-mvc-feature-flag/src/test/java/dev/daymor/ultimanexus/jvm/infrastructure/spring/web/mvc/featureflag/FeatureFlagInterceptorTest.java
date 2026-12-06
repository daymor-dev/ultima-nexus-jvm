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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.featureflag;

import java.lang.reflect.Method;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.method.HandlerMethod;

import dev.daymor.ultimanexus.jvm.application.contract.featureflag.FeatureFlagPort;
import dev.daymor.ultimanexus.jvm.application.contract.featureflag.FeatureGated;
import dev.daymor.ultimanexus.jvm.application.contract.featureflag.FlagRule;
import dev.daymor.ultimanexus.jvm.infrastructure.featureflag.ConfigFeatureFlagProvider;
import dev.daymor.ultimanexus.jvm.infrastructure.featureflag.TenantFlagContextFactory;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link FeatureFlagInterceptor}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FeatureFlagInterceptorTest {

    /** The flag gating the controller under test. */
    private static final String ENTITY_FLAG = "new-checkout";

    /** The flag gating one action under test. */
    private static final String ACTION_FLAG = "beta-search";

    /** The not-found status a closed capability answers with. */
    private static final int NOT_FOUND = 404;

    /** The ok status an open capability leaves untouched. */
    private static final int OK = 200;

    /** The endpoint governed by the class-level flag. */
    private static final String CLASS_GATED_METHOD = "gatedByClass";

    /** The endpoint governed by its own flag. */
    private static final String METHOD_GATED_METHOD = "gatedByMethod";

    @Test
    void shouldLetTheRequestThroughWhenTheFlagIsOn() throws NoSuchMethodException {

        final MockHttpServletResponse response = new MockHttpServletResponse();

        final boolean proceeded = interceptorWith(Map.of(ENTITY_FLAG, FlagRule.on()))
            .preHandle(new MockHttpServletRequest(), response, handlerFor(CLASS_GATED_METHOD));

        assertThat(proceeded).isTrue();
        assertThat(response.getStatus()).isEqualTo(OK);
    }

    @Test
    void shouldReportNotFoundWhenTheFlagIsOff() throws NoSuchMethodException {

        final MockHttpServletResponse response = new MockHttpServletResponse();

        final boolean proceeded = interceptorWith(Map.of(ENTITY_FLAG, FlagRule.off()))
            .preHandle(new MockHttpServletRequest(), response, handlerFor(CLASS_GATED_METHOD));

        assertThat(proceeded).isFalse();
        assertThat(response.getStatus()).isEqualTo(NOT_FOUND);
    }

    @Test
    void shouldPreferTheMethodMarkerOverTheClassMarker() throws NoSuchMethodException {

        final MockHttpServletResponse response = new MockHttpServletResponse();

        final boolean proceeded = interceptorWith(Map.of(ENTITY_FLAG, FlagRule.off(), ACTION_FLAG, FlagRule.on()))
            .preHandle(new MockHttpServletRequest(), response, handlerFor(METHOD_GATED_METHOD));

        assertThat(proceeded).isTrue();
    }

    @Test
    void shouldCloseTheActionWhenOnlyItsOwnFlagIsOff() throws NoSuchMethodException {

        final MockHttpServletResponse response = new MockHttpServletResponse();

        final boolean proceeded = interceptorWith(Map.of(ENTITY_FLAG, FlagRule.on(), ACTION_FLAG, FlagRule.off()))
            .preHandle(new MockHttpServletRequest(), response, handlerFor(METHOD_GATED_METHOD));

        assertThat(proceeded).isFalse();
        assertThat(response.getStatus()).isEqualTo(NOT_FOUND);
    }

    @Test
    void shouldIgnoreAnUngatedHandler() throws NoSuchMethodException {

        final boolean proceeded = interceptorWith(Map.of()).preHandle(new MockHttpServletRequest(),
            new MockHttpServletResponse(), ungatedHandler());

        assertThat(proceeded).isTrue();
    }

    @Test
    void shouldIgnoreHandlerThatIsNotControllerMethod() {

        final boolean proceeded = interceptorWith(Map.of()).preHandle(new MockHttpServletRequest(),
            new MockHttpServletResponse(), "a-resource-handler");

        assertThat(proceeded).isTrue();
    }

    @Test
    void shouldCloseTheCapabilityWhenNoRuleDefinesTheFlag() throws NoSuchMethodException {

        final MockHttpServletResponse response = new MockHttpServletResponse();

        final boolean proceeded = interceptorWith(Map.of()).preHandle(new MockHttpServletRequest(), response,
            handlerFor(CLASS_GATED_METHOD));

        assertThat(proceeded).isFalse();
        assertThat(response.getStatus()).isEqualTo(NOT_FOUND);
    }

    private static FeatureFlagInterceptor interceptorWith(final Map<String, FlagRule> rules) {

        final FeatureFlagPort port = new ConfigFeatureFlagProvider(() -> rules);
        return new FeatureFlagInterceptor(port, new TenantFlagContextFactory(null));
    }

    private static HandlerMethod handlerFor(final String methodName) throws NoSuchMethodException {

        final Method method = GatedController.class.getMethod(methodName);
        return new HandlerMethod(new GatedController(), method);
    }

    private static HandlerMethod ungatedHandler() throws NoSuchMethodException {

        return new HandlerMethod(new PlainController(), PlainController.class.getMethod("open"));
    }

    /**
     * A controller gated at the class level, with one action carrying
     * its own flag.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    @FeatureGated(ENTITY_FLAG)
    public static class GatedController {

        /**
         * An endpoint governed by the class-level flag.
         */
        public void gatedByClass() {

            // A handler target; the interceptor never invokes it
        }

        /**
         * An endpoint governed by its own flag.
         */
        @FeatureGated(ACTION_FLAG)
        public void gatedByMethod() {

            // A handler target; the interceptor never invokes it
        }
    }

    /**
     * A controller carrying no gate.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    public static class PlainController {

        /**
         * An ungated endpoint.
         */
        public void open() {

            // A handler target; the interceptor never invokes it
        }
    }
}
