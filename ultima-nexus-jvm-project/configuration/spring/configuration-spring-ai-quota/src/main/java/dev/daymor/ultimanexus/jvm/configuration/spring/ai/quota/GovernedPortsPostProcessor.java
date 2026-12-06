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

package dev.daymor.ultimanexus.jvm.configuration.spring.ai.quota;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.util.ClassUtils;

import dev.daymor.ultimanexus.jvm.application.contract.ai.AiCompletionPort;
import dev.daymor.ultimanexus.jvm.application.contract.ai.AiStructuredPort;
import dev.daymor.ultimanexus.jvm.application.contract.ai.EmbeddingPort;
import dev.daymor.ultimanexus.jvm.application.contract.ai.GovernedPort;
import dev.daymor.ultimanexus.jvm.application.contract.ai.ReactiveAiCompletionPort;
import dev.daymor.ultimanexus.jvm.application.contract.ai.ReactiveAiStructuredPort;
import dev.daymor.ultimanexus.jvm.application.contract.ai.ReactiveEmbeddingPort;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.quota.GovernedCalls;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.quota.GovernedChatPort;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.quota.GovernedEmbeddingPort;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.quota.GovernedReactiveChatPort;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.quota.GovernedReactiveEmbeddingPort;

/**
 * Replaces each AI port bean with its governed wrapper, so the application keeps injecting the same ports.
 *
 * <p>
 * Every port a bean implements is governed: the blocking pair {@link AiCompletionPort} and {@link AiStructuredPort}
 * becomes one {@link GovernedChatPort}, an {@link EmbeddingPort} a {@link GovernedEmbeddingPort}, and the reactive
 * counterparts a {@link GovernedReactiveChatPort} and a {@link GovernedReactiveEmbeddingPort}. A bean that implements
 * several of these (or other public interfaces besides) is replaced by one proxy that implements all of its public
 * interfaces, routing each governed port to its wrapper and every other interface to the original bean; the proxy is
 * no longer an instance of the bean's class, so inject the ports, not the class. A bean that implements only one of
 * completion and structured of a pair cannot be wrapped as a pair and stays ungoverned for that pair, with a warning.
 * The runner is resolved lazily, so declaring this processor never creates the governor early.
 * </p>
 *
 * {@snippet :
 *
 * @Bean
 * static BeanPostProcessor governedPorts(ObjectProvider<GovernedCalls> calls) {
 *
 *     return new GovernedPortsPostProcessor(calls);
 * }
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class GovernedPortsPostProcessor implements BeanPostProcessor {

    /** The log. */
    private static final Logger LOGGER = LoggerFactory.getLogger(GovernedPortsPostProcessor.class);

    /** The lazily resolved runner. */
    private final ObjectProvider<GovernedCalls> calls;

    /**
     * Creates the processor.
     *
     * @param governedCalls the lazily resolved governor-backed runner.
     */
    public GovernedPortsPostProcessor(final ObjectProvider<GovernedCalls> governedCalls) {

        this.calls = governedCalls;
    }

    @Override
    public Object postProcessAfterInitialization(final Object bean, final String beanName) {

        if (isGoverned(bean)) {

            return bean;
        }
        final Map<Class<?>, Object> roles = new LinkedHashMap<>();
        governBlockingChat(bean, beanName, roles);
        governReactiveChat(bean, beanName, roles);

        if (bean instanceof EmbeddingPort embedding) {

            roles.put(EmbeddingPort.class, new GovernedEmbeddingPort(calls.getObject(), embedding));
        }

        if (bean instanceof ReactiveEmbeddingPort embedding) {

            roles.put(ReactiveEmbeddingPort.class, new GovernedReactiveEmbeddingPort(calls.getObject(), embedding));
        }

        if (roles.isEmpty()) {

            return bean;
        }
        return replacement(bean, roles);
    }

    private void governBlockingChat(final Object bean, final String beanName, final Map<Class<?>, Object> roles) {

        if (bean instanceof AiCompletionPort completion && bean instanceof AiStructuredPort structured) {

            final GovernedChatPort chat = new GovernedChatPort(calls.getObject(), completion, structured);
            roles.put(AiCompletionPort.class, chat);
            roles.put(AiStructuredPort.class, chat);
        } else if (bean instanceof AiCompletionPort || bean instanceof AiStructuredPort) {

            warnHalfPair(beanName, "AiCompletionPort and AiStructuredPort");
        }
    }

    private void governReactiveChat(final Object bean, final String beanName, final Map<Class<?>, Object> roles) {

        if (bean instanceof ReactiveAiCompletionPort completion
            && bean instanceof ReactiveAiStructuredPort structured) {

            final GovernedReactiveChatPort chat
                = new GovernedReactiveChatPort(calls.getObject(), completion, structured);
            roles.put(ReactiveAiCompletionPort.class, chat);
            roles.put(ReactiveAiStructuredPort.class, chat);
        } else if (bean instanceof ReactiveAiCompletionPort || bean instanceof ReactiveAiStructuredPort) {

            warnHalfPair(beanName, "ReactiveAiCompletionPort and ReactiveAiStructuredPort");
        }
    }

    private static void warnHalfPair(final String beanName, final String pair) {

        LOGGER.warn("The AI port bean '{}' implements only one of {}, so the quota governor cannot wrap it and its"
            + " calls on that pair are not governed.", beanName, pair);
    }

    private static boolean isGoverned(final Object bean) {

        return bean instanceof GovernedChatPort
            || bean instanceof GovernedEmbeddingPort
            || bean instanceof GovernedReactiveChatPort
            || bean instanceof GovernedReactiveEmbeddingPort
            || Proxy.isProxyClass(bean.getClass()) && Proxy.getInvocationHandler(bean) instanceof RoleRouter;
    }

    private static Object replacement(final Object bean, final Map<Class<?>, Object> roles) {

        final Set<Class<?>> others = publicInterfacesOf(bean);
        others.removeAll(roles.keySet());
        others.remove(GovernedPort.class);

        if (others.isEmpty() && new LinkedHashSet<>(roles.values()).size() == 1) {

            return roles.values().iterator().next();
        }
        final List<Class<?>> interfaces = new ArrayList<>(roles.keySet());
        interfaces.add(GovernedPort.class);
        interfaces.addAll(others);

        return Proxy.newProxyInstance(ClassUtils.getDefaultClassLoader(), interfaces.toArray(Class<?>[]::new),
            new RoleRouter(bean, roles));
    }

    private static Set<Class<?>> publicInterfacesOf(final Object bean) {

        final Set<Class<?>> interfaces = new LinkedHashSet<>();

        for (final Class<?> candidate: ClassUtils.getAllInterfacesForClassAsSet(bean.getClass())) {

            if (Modifier.isPublic(candidate.getModifiers())) {

                interfaces.add(candidate);
            }
        }
        return interfaces;
    }

    /**
     * Routes each call to the wrapper of the governed port it belongs to, and every other call to the original bean.
     */
    private static final class RoleRouter implements InvocationHandler {

        /** The original bean. */
        private final Object bean;

        /** The wrapper of each governed port. */
        private final Map<Class<?>, Object> roles;

        RoleRouter(final Object original, final Map<Class<?>, Object> governed) {

            this.bean = original;
            this.roles = governed;
        }

        private Object ungoverned(final Class<?> port) {

            final Object wrapper = roles.get(port);

            if (wrapper instanceof GovernedPort governed) {

                return governed.ungoverned(port);
            }

            if (wrapper == null && port.isInstance(bean)) {

                return bean;
            }
            throw new IllegalArgumentException(port.getName() + " is not a port this bean governs.");
        }

        @Override
        public Object invoke(final Object proxy, final Method method, final Object[] args) throws Throwable {

            if (method.getDeclaringClass() == GovernedPort.class) {

                return ungoverned((Class<?>) args[0]);
            }

            if (method.getDeclaringClass() == Object.class) {

                return switch (method.getName()) {

                    case "equals" -> System.identityHashCode(proxy) == System.identityHashCode(args[0]);
                    case "hashCode" -> System.identityHashCode(proxy);
                    default -> "Governed(" + bean + ")";
                };
            }

            try {

                return method.invoke(roles.getOrDefault(method.getDeclaringClass(), bean), args);
            } catch (final InvocationTargetException failure) {

                throw failure.getCause();
            }
        }
    }
}
