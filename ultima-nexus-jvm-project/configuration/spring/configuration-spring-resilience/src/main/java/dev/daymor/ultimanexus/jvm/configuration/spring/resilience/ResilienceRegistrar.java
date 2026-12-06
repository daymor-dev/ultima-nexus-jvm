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

package dev.daymor.ultimanexus.jvm.configuration.spring.resilience;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.aop.framework.ProxyFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.context.ApplicationListener;
import org.springframework.context.event.ContextRefreshedEvent;

import dev.daymor.ultimanexus.jvm.application.contract.resilience.ResilienceGate;
import dev.daymor.ultimanexus.jvm.application.contract.resilience.ResilienceOperationBinding;
import dev.daymor.ultimanexus.jvm.application.contract.resilience.ResiliencePolicy;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.resilience.ReactiveResilienceGuard;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.resilience.ResilienceServiceInterceptor;

/**
 * The bean post-processor that wraps each generated service bean named by a
 * {@link ResilienceOperationBinding} with the limits its entity's
 * {@code @Resilience} selected — the additive, no-codegen-change seam that
 * bounds inbound load without touching the use case.
 *
 * <p>
 * Wrapping happens by bean name at post-processing time, so the registrar never
 * consults the binding beans while the context is still being built (which
 * would re-enter bean creation). The bindings are read once on context refresh
 * instead — late enough that every bean exists, early enough that no guarded
 * call ever triggers the lookup, which would re-enter the very proxy making the
 * call. A service with no binding resolves to a policy with no limits, which
 * short-circuits, so it pays only one no-op hop.
 * </p>
 *
 * <p>
 * The proxy targets the service, which every input transport funnels through,
 * so REST, messaging, CLI, and the reactive stack all draw on one shared
 * allowance rather than each getting a private one.
 * </p>
 *
 * {@snippet :
 *
 * BeanPostProcessor registrar = new ResilienceRegistrar(bindingsProvider, resolver, gate, reactiveGuard);
 * }
 *
 * @author Malcolm Rozé
 * @see    ResilienceServiceInterceptor
 * @since  0.9.0
 */
public final class ResilienceRegistrar implements BeanPostProcessor, ApplicationListener<ContextRefreshedEvent> {

    /** Reports a declared policy that never reached a service bean. */
    private static final Logger LOGGER = LoggerFactory.getLogger(ResilienceRegistrar.class);

    /** Bean-name suffix of every generated service the registrar may guard. */
    private static final String SERVICE_SUFFIX = "Service";

    /** The package every framework service port lives under. */
    private static final String SERVICE_PORT_PACKAGE = "dev.daymor.ultimanexus.jvm.infrastructure.spring.service";

    /** Lazy provider of the generated binding beans. */
    private final ObjectProvider<ResilienceOperationBinding> bindingsProvider;

    /** Resolves a policy name plus config into an effective policy. */
    private final ResiliencePolicyResolver resolver;

    /** The gate enforcing the resolved policy on a blocking call. */
    private final ResilienceGate gate;

    /** The guard enforcing the resolved policy on a reactive pipeline. */
    private final ReactiveResilienceGuard reactiveGuard;

    /** The service-bean-name to binding map, resolved once the context has refreshed. */
    private @Nullable Map<String, ResilienceOperationBinding> bindingsByService;

    /** Names of the service beans actually wrapped, checked against the bindings at refresh. */
    private final Set<String> guardedServices = ConcurrentHashMap.newKeySet();

    /**
     * Creates the registrar.
     *
     * @param bindingsProvider provider of the generated binding beans.
     * @param resolver         the policy resolver.
     * @param gate             the gate enforcing the policy on a blocking call.
     * @param reactiveGuard    the guard enforcing the policy on a reactive
     *                         pipeline.
     */
    public ResilienceRegistrar(
        final ObjectProvider<ResilienceOperationBinding> bindingsProvider, final ResiliencePolicyResolver resolver,
        final ResilienceGate gate, final ReactiveResilienceGuard reactiveGuard) {

        this.bindingsProvider = Objects.requireNonNull(bindingsProvider, "bindingsProvider");
        this.resolver = Objects.requireNonNull(resolver, "resolver");
        this.gate = Objects.requireNonNull(gate, "gate");
        this.reactiveGuard = Objects.requireNonNull(reactiveGuard, "reactiveGuard");
    }

    /**
     * Wraps a service bean that a binding names, leaving every other bean
     * untouched.
     *
     * @param  bean     the bean being initialised.
     * @param  beanName the bean's name.
     * @return          the bean, or a guarding proxy around it.
     */
    @Override
    public Object postProcessAfterInitialization(final Object bean, final String beanName) {

        if (bean instanceof ResilienceOperationBinding || !isFrameworkService(bean, beanName)) {

            return bean;
        }
        guardedServices.add(beanName);
        final ProxyFactory factory = new ProxyFactory(bean);
        // A generated service is a concrete class that its controller and adapter inject by
        // concrete type, so an interface proxy would not satisfy those injection points.
        factory.setProxyTargetClass(true);
        factory.addAdvice(new ResilienceServiceInterceptor(gate, reactiveGuard, () -> policyFor(beanName)));
        return factory.getProxy();
    }

    // Matching on the type rather than consulting the binding beans keeps this post-processor
    // from resolving them while the context is still being built, which would re-enter bean
    // creation. A service with no binding resolves to an inert policy and the proxy is a
    // straight pass-through.
    //
    // The name suffix alone is NOT enough: it also matches third-party beans that happen to end
    // in "Service" — Spring's own `executionGraphQlService`, for one — and proxying those with a
    // CGLIB subclass leaves their final fields null, because the subclass never runs the original
    // constructor. Requiring a framework service port narrows this to the beans it is meant for.
    private static boolean isFrameworkService(final Object bean, final String beanName) {

        return beanName.endsWith(SERVICE_SUFFIX) && implementsFrameworkServicePort(bean.getClass());
    }

    // The whole hierarchy is walked, not just the directly declared interfaces: by the time this
    // post-processor runs, the service is usually ALREADY a CGLIB proxy created for @Transactional,
    // and a CGLIB subclass declares only Spring's own proxy interfaces — the framework service
    // ports sit on the superclass it extends. Looking one level deep therefore skips exactly the
    // beans this is meant to guard, silently leaving a declared policy unenforced.
    private static boolean implementsFrameworkServicePort(final Class<?> type) {

        for (Class<?> current = type; current != null; current = current.getSuperclass()) {

            if (declaresFrameworkServicePort(current)) {

                return true;
            }
        }
        return false;
    }

    private static boolean declaresFrameworkServicePort(final Class<?> type) {

        for (final Class<?> implemented: type.getInterfaces()) {

            if (implemented.getName().startsWith(SERVICE_PORT_PACKAGE) || declaresFrameworkServicePort(implemented)) {

                return true;
            }
        }
        return false;
    }

    private ResiliencePolicy policyFor(final String beanName) {

        final Map<String, ResilienceOperationBinding> resolved = bindingsByService;

        if (resolved == null) {

            return ResiliencePolicy.inert();
        }
        final ResilienceOperationBinding binding = resolved.get(beanName);

        if (binding == null) {

            return ResiliencePolicy.inert();
        }
        return resolver.resolve(binding.policyName());
    }

    /**
     * Resolves the generated bindings once the context is built, so no
     * guarded call ever triggers the lookup itself.
     *
     * @param event the refresh that signals every bean is available.
     */
    @Override
    public void onApplicationEvent(final ContextRefreshedEvent event) {

        final Map<String, ResilienceOperationBinding> resolved = new LinkedHashMap<>();

        for (final ResilienceOperationBinding binding: bindingsProvider) {

            resolved.put(binding.serviceBeanName(), binding);
        }
        bindingsByService = resolved;
        warnOnUnguardedBindings(resolved.keySet());
    }

    // A policy that was declared but never attached is the one failure this component can have that
    // looks exactly like success: every call simply runs unguarded. Reporting it at startup turns a
    // silent pass-through into something the operator sees before it matters in production.
    private void warnOnUnguardedBindings(final Set<String> boundServices) {

        final Set<String> unguarded = new LinkedHashSet<>(boundServices);

        unguarded.removeAll(guardedServices);

        if (!unguarded.isEmpty()) {

            LOGGER.warn(
                "Resilience policies were declared for {} but no matching service bean was guarded; "
                    + "calls to those services run unbounded. Check that each names an existing service bean.",
                unguarded);
        }
    }
}
