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

package dev.daymor.ultimanexus.jvm.processor.java.spring.stack;

import java.util.List;
import java.util.Objects;

import com.squareup.javapoet.JavaFile;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.common.persistence.PersistencePolicyDirective;
import dev.daymor.ultimanexus.jvm.processor.common.resilience.ResilienceDirective;
import dev.daymor.ultimanexus.jvm.processor.java.spring.DomainTypes;

/**
 * Emits the additive policy-binding beans that link an entity's generated beans
 * to the policies it selected by name.
 *
 * <p>
 * Both bindings are pure metadata: they carry a bean name plus a policy name and
 * change neither the port nor the service shape, so the framework's registrars
 * can wrap the right bean at runtime while the custom-bean escape hatches stay
 * intact. {@code @PersistencePolicy} binds the outbound store call (one binding
 * per port, so a CQRS entity yields two); {@code @Resilience} binds the entity's
 * service, which every input transport funnels through, so one allowance covers
 * REST, messaging, CLI, and the reactive stack together.
 * </p>
 *
 * {@snippet :
 *
 * PolicyBindingEmitter emitter = new PolicyBindingEmitter(metadata, "proc.Name", policies);
 *
 * emitter.appendAll(sink, adapterPlan, cqrs);
 * }
 *
 * @author Malcolm Rozé
 * @see    PolicyOptions
 * @since  0.9.0
 */
public final class PolicyBindingEmitter {

    /** Suffix forming the generated service's simple name. */
    private static final String SERVICE_SUFFIX = "Service";

    /** The entity metadata driving the generation. */
    private final EntityMetadata metadata;

    /** The canonical name of the invoking processor for {@code @Generated}. */
    private final String processorName;

    /** The entity's resolved policy selections. */
    private final PolicyOptions policies;

    /**
     * Creates an emitter for one entity's policy selections.
     *
     * @param metadata      the entity metadata.
     * @param processorName the canonical processor name for {@code @Generated}.
     * @param policies      the resolved policy selections.
     */
    public PolicyBindingEmitter(
        final EntityMetadata metadata, final String processorName, final PolicyOptions policies) {

        this.metadata = Objects.requireNonNull(metadata, "metadata");
        this.processorName = Objects.requireNonNull(processorName, "processorName");
        this.policies = Objects.requireNonNull(policies, "policies");
    }

    /**
     * Appends the {@code {Entity}PersistencePolicyBinding} when the entity
     * carries a {@code @PersistencePolicy} and persists to a relational store
     * (so there is a real output port to wrap).
     *
     * <p>
     * A store-free entity (messaging- or HTTP-only output) has no persistence
     * port for retry / replica routing / port metrics to wrap, so no binding is
     * emitted; the runtime {@code default} policy also skips it. A CQRS entity
     * has two ports (read and write), so two bindings are emitted, each naming
     * its port bean and carrying the same policy selection.
     * </p>
     *
     * @param sink        the destination list of Java files.
     * @param adapterPlan the entity's resolved adapter plan.
     * @param cqrsSplit   whether the CQRS read/write split applies.
     */
    public void appendPersistencePolicyBinding(
        final List<JavaFile> sink, final AdapterPlan adapterPlan, final CqrsSplit cqrsSplit) {

        final PersistencePolicyDirective directive = policies.persistencePolicy();

        if (!directive.present() || !adapterPlan.hasRelationalStore()) {

            return;
        }

        if (cqrsSplit == CqrsSplit.SPLIT) {

            sink.add(bindingFor(directive, "Read"));
            sink.add(bindingFor(directive, "Write"));
            return;
        }
        sink.add(bindingFor(directive, ""));
    }

    private JavaFile bindingFor(final PersistencePolicyDirective directive, final String discriminator) {

        // The binding targets the concrete persistence-adapter @Component bean —
        // {Entity}[Read|Write]PersistenceAdapter — which the registrar wraps, not
        // the composed {Entity}OutputPort interface the service injects.
        final String portBeanName
            = NamingConventions.decapitalize(DomainTypes.persistenceAdapterSimpleName(metadata, discriminator));
        return new PersistencePolicyBindingGenerator(metadata, processorName, directive, portBeanName, discriminator)
            .generate();
    }

    /**
     * Appends the {@code {Entity}ResilienceBinding} when the entity carries a
     * {@code @Resilience}.
     *
     * <p>
     * The binding names the entity's service bean, not a transport handler, so
     * one allowance is shared by every input transport that reaches it. An
     * entity without the annotation emits nothing and runs unguarded.
     * </p>
     *
     * @param sink the destination list of Java files.
     */
    public void appendResilienceBinding(final List<JavaFile> sink) {

        final ResilienceDirective directive = policies.resilience();

        if (!directive.present()) {

            return;
        }
        final String serviceBeanName = NamingConventions.decapitalize(metadata.entitySimpleName() + SERVICE_SUFFIX);
        sink.add(new ResilienceBindingGenerator(metadata, processorName, directive, serviceBeanName).generate());
    }

    /**
     * Whether an entity's ports are split into a CQRS read/write pair, which
     * decides how many persistence bindings are emitted.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    public enum CqrsSplit {

        /** One unified port — a single binding. */
        UNIFIED,

        /** Separate read and write ports — one binding each. */
        SPLIT
    }
}
