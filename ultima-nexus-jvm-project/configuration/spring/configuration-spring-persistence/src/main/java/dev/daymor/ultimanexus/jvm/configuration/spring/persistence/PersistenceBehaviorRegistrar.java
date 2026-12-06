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

package dev.daymor.ultimanexus.jvm.configuration.spring.persistence;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Supplier;

import org.jspecify.annotations.Nullable;
import org.springframework.aop.framework.ProxyFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.OrderUtils;

import dev.daymor.ultimanexus.jvm.application.contract.metrics.MetricsRecorder;
import dev.daymor.ultimanexus.jvm.application.contract.persistence.PersistenceBehavior;
import dev.daymor.ultimanexus.jvm.application.contract.persistence.PersistenceBehaviorOrder;
import dev.daymor.ultimanexus.jvm.application.contract.persistence.PersistencePortBinding;
import dev.daymor.ultimanexus.jvm.configuration.spring.persistence.PersistencePolicyResolver.Availability;
import dev.daymor.ultimanexus.jvm.configuration.spring.persistence.PersistencePolicyResolver.ResolvedPolicy;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.persistence.PortMetricsPersistenceBehavior;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.persistence.RetryPersistenceBehavior;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.persistence.RetryPolicyFactory;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.persistence.routing.ReplicaRoutingPersistenceBehavior;

/**
 * The bean post-processor that wraps each generated output-port bean with the
 * persistence behaviors its entity's {@code @PersistencePolicy} selected — the
 * additive, no-codegen-change seam that changes how persistence behaves without
 * touching the use case.
 *
 * <p>
 * The registrar wraps every generated persistence-adapter bean — a bean whose name
 * ends with {@code PersistenceAdapter} or {@code OutputPortImpl} — with a JDK
 * interface proxy exposing the adapter's composed {@code {Entity}OutputPort} port
 * interface and carrying a {@link PersistencePortInterceptor}. Because the generated
 * service injects the port by its interface, it receives the proxy transparently and
 * the adapter class is free to be {@code final}. Wrapping
 * by name at post-processing time avoids consulting the policy-binding beans while
 * the context is still being built (which would re-enter bean creation); the
 * interceptor resolves its behavior chain lazily on the first store call — after
 * the context has refreshed and every {@link PersistencePortBinding} exists. A
 * port with no binding resolves to an empty chain and the proxy is a straight
 * pass-through, so an entity without {@code @PersistencePolicy} pays only a single
 * no-op interceptor hop and a hand-written custom output port keeps its behavior.
 * </p>
 *
 * <p>
 * The chain merges the framework's policy-derived behaviors with every
 * application-supplied {@link PersistenceBehavior} bean and sorts them by order
 * (see {@code PersistenceBehaviorOrder}): metrics outermost, then the custom
 * band, then retry, then replica-routing innermost, so the store round-trip a
 * retry re-runs is the one the router already targeted and the metrics time the
 * whole attempt. An application behavior applies to every port globally, unless
 * it opts out per call; the framework's own replica-routing bean is folded in via
 * policy and excluded from the custom band so it is never added twice.
 * </p>
 *
 * {@snippet :
 *
 * BeanPostProcessor registrar = new PersistenceBehaviorRegistrar(bindingsProvider, resolver, metricsProvider,
 *     routingProvider, behaviorsProvider, replicaEnabled);
 * }
 *
 * @author Malcolm Rozé
 * @see    PersistencePortInterceptor
 * @since  0.9.0
 */
public final class PersistenceBehaviorRegistrar implements BeanPostProcessor {

    /** Lazy provider of the generated port-binding beans. */
    private final ObjectProvider<PersistencePortBinding> bindingsProvider;

    /** Resolves a binding + config into an effective policy. */
    private final PersistencePolicyResolver resolver;

    /** Lazy provider of the metrics recorder (may be the no-op). */
    private final ObjectProvider<MetricsRecorder> metricsProvider;

    /** Lazy provider of the read-replica routing behavior, when routing is installed. */
    private final ObjectProvider<ReplicaRoutingPersistenceBehavior> replicaRoutingProvider;

    /** Lazy provider of every application-supplied {@link PersistenceBehavior} bean. */
    private final ObjectProvider<PersistenceBehavior> userBehaviorsProvider;

    /** Whether replica routing is configured and installed. */
    private final boolean replicaEnabled;

    /** Whether a real (non-no-op) metrics backend is present; resolved lazily. */
    private @Nullable Boolean metricsAvailable;

    /** The application-supplied behaviors, resolved once with their orders. */
    private @Nullable List<OrderedBehavior> resolvedUserBehaviors;

    /** The port-bean-name to binding map, built lazily on first port encountered. */
    private @Nullable Map<String, PersistencePortBinding> bindingsByPort;

    /**
     * Creates the registrar.
     *
     * @param bindingsProvider       provider of the generated port-binding beans.
     * @param resolver               the policy resolver.
     * @param metricsProvider        provider of the metrics recorder.
     * @param replicaRoutingProvider provider of the replica-routing behavior.
     * @param userBehaviorsProvider  provider of the application-supplied behaviors.
     * @param replicaEnabled         whether replica routing is installed.
     */
    public PersistenceBehaviorRegistrar(
        final ObjectProvider<PersistencePortBinding> bindingsProvider, final PersistencePolicyResolver resolver,
        final ObjectProvider<MetricsRecorder> metricsProvider,
        final ObjectProvider<ReplicaRoutingPersistenceBehavior> replicaRoutingProvider,
        final ObjectProvider<PersistenceBehavior> userBehaviorsProvider, final boolean replicaEnabled) {

        this.bindingsProvider = Objects.requireNonNull(bindingsProvider, "bindingsProvider");
        this.resolver = Objects.requireNonNull(resolver, "resolver");
        this.metricsProvider = Objects.requireNonNull(metricsProvider, "metricsProvider");
        this.replicaRoutingProvider = Objects.requireNonNull(replicaRoutingProvider, "replicaRoutingProvider");
        this.userBehaviorsProvider = Objects.requireNonNull(userBehaviorsProvider, "userBehaviorsProvider");
        this.replicaEnabled = replicaEnabled;
    }

    @Override
    public Object postProcessAfterInitialization(final Object bean, final String beanName) {

        if (bean instanceof PersistencePortBinding || !isOutputPortName(beanName)) {

            return bean;
        }
        return wrap(bean, beanName, () -> resolveChain(beanName));
    }

    private static boolean isOutputPortName(final String beanName) {

        // Match only the CRUD persistence-adapter beans — every backend emits
        // {Entity}PersistenceAdapter, and a custom-base-type entity emits
        // {Entity}OutputPortImpl. The bare {Entity}OutputPort beans are either the
        // composed port interface (not a bean) or a concrete many-to-many link
        // port, which is a relationship concern and not a @PersistencePolicy target.
        return beanName.endsWith("PersistenceAdapter") || beanName.endsWith("OutputPortImpl");
    }

    private List<PersistenceBehavior> resolveChain(final String beanName) {

        final List<OrderedBehavior> chain = new ArrayList<>(userBehaviors());
        addFrameworkBehaviors(chain, beanName);

        if (chain.isEmpty()) {

            return List.of();
        }
        chain.sort(Comparator.comparingInt(OrderedBehavior::order));
        final List<PersistenceBehavior> resolved = new ArrayList<>(chain.size());

        for (final OrderedBehavior ordered: chain) {

            resolved.add(ordered.behavior());
        }
        return resolved;
    }

    private void addFrameworkBehaviors(final List<OrderedBehavior> chain, final String beanName) {

        final PersistencePortBinding binding = bindings().get(beanName);

        if (binding == null) {

            return;
        }
        final ResolvedPolicy resolved
            = resolver.resolve(binding, new Availability(replicaEnabled, hasMetricsBackend()));

        if (resolved.policy().portMetrics()) {

            chain.add(new OrderedBehavior(new PortMetricsPersistenceBehavior(metricsProvider.getObject()),
                PersistenceBehaviorOrder.METRICS));
        }

        if (resolved.policy().retry().enabled()) {

            chain.add(new OrderedBehavior(
                new RetryPersistenceBehavior(
                    RetryPolicyFactory.toRetryTemplate(resolved.policy().retry(), resolved.retryOn())),
                PersistenceBehaviorOrder.RETRY));
        }

        if (resolved.policy().readReplica()) {

            final ReplicaRoutingPersistenceBehavior routing = replicaRoutingProvider.getIfAvailable();

            if (routing != null) {

                chain.add(new OrderedBehavior(routing, PersistenceBehaviorOrder.ROUTING));
            }
        }
    }

    // Identity comparison is intentional: the framework's own replica-routing
    // bean also implements PersistenceBehavior, so it appears in this provider;
    // it is folded in via policy instead, and excluded here by that exact instance.
    @SuppressWarnings("PMD.CompareObjectsWithEquals")
    private List<OrderedBehavior> userBehaviors() {

        List<OrderedBehavior> current = resolvedUserBehaviors;

        if (current == null) {

            final ReplicaRoutingPersistenceBehavior routing = replicaRoutingProvider.getIfAvailable();
            current = new ArrayList<>();

            for (final PersistenceBehavior behavior: userBehaviorsProvider.stream().toList()) {

                if (behavior != routing) {

                    current.add(new OrderedBehavior(behavior, orderOf(behavior)));
                }
            }
            resolvedUserBehaviors = current;
        }
        return current;
    }

    private static int orderOf(final PersistenceBehavior behavior) {

        if (behavior instanceof final Ordered ordered) {

            return ordered.getOrder();
        }
        final Integer order = OrderUtils.getOrder(behavior.getClass());

        if (order != null) {

            return order;
        }
        return PersistenceBehaviorOrder.DEFAULT;
    }

    private static
        Object wrap(final Object bean, final String beanName, final Supplier<List<PersistenceBehavior>> chainSupplier) {

        final ProxyFactory factory = new ProxyFactory(bean);
        factory.addAdvice(new PersistencePortInterceptor(beanName, chainSupplier));
        return factory.getProxy();
    }

    private Map<String, PersistencePortBinding> bindings() {

        Map<String, PersistencePortBinding> current = bindingsByPort;

        if (current == null) {

            current = new LinkedHashMap<>();

            for (final PersistencePortBinding binding: bindingsProvider) {

                current.put(binding.portBeanName(), binding);
            }
            bindingsByPort = current;
        }
        return current;
    }

    private boolean hasMetricsBackend() {

        Boolean current = metricsAvailable;

        if (current == null) {

            current = metricsProvider.getIfAvailable() != null;
            metricsAvailable = current;
        }
        return current;
    }

    private record OrderedBehavior(PersistenceBehavior behavior, int order) {

    }
}
