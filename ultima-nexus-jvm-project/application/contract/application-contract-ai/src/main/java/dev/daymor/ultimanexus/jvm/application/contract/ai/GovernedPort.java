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

package dev.daymor.ultimanexus.jvm.application.contract.ai;

/**
 * An AI port bean that passes every call through a governor (a quota, a budget), and can hand back the port it
 * governs.
 *
 * <p>
 * A client built on top of another port, such as a reactive client that runs a blocking one, must be built over the
 * ungoverned port: it is governed itself, and building it over the governed one would pass each call through the
 * governor twice (two admissions, two settlements, two spacing delays for one provider request). The raw port is
 * reachable only through this interface, so it never reaches application code by accident: the one holder of a raw
 * port is the client the governor then wraps.
 * </p>
 *
 * {@snippet :
 *
 * AiCompletionPort raw = GovernedPort.ungoverned(injectedCompletionPort, AiCompletionPort.class);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public interface GovernedPort {

    /**
     * Returns the port this governed bean wraps.
     *
     * @param  port                     the port type, for example {@link AiCompletionPort}.
     * @param  <P>                      the port type.
     * @return                          the wrapped port, never governed by this bean.
     * @throws IllegalArgumentException when this bean does not govern that port.
     */
    <P> P ungoverned(Class<P> port);

    /**
     * Returns the ungoverned port behind a bean, or the bean itself when it is not governed.
     *
     * @param  port the injected port, governed or not.
     * @param  type the port type.
     * @param  <P>  the port type.
     * @return      the port without any governor.
     */
    static <P> P ungoverned(final P port, final Class<P> type) {

        if (port instanceof GovernedPort governed) {

            return governed.ungoverned(type);
        }
        return port;
    }
}
