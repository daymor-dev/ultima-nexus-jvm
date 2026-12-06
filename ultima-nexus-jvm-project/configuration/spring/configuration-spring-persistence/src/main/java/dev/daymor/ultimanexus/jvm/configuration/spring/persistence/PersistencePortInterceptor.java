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

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.function.Supplier;

import org.aopalliance.intercept.MethodInterceptor;
import org.aopalliance.intercept.MethodInvocation;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.persistence.PersistenceBehavior;
import dev.daymor.ultimanexus.jvm.application.contract.persistence.PersistenceCallable;
import dev.daymor.ultimanexus.jvm.application.contract.persistence.PersistenceOperationKind;

/**
 * The AOP method interceptor that folds a port's resolved
 * {@link PersistenceBehavior} chain around each output-port call — the runtime
 * heart of the persistence-behavior wrap.
 *
 * <p>
 * Applied to a CGLIB proxy of a generated output-port bean, it classifies each
 * intercepted method as a {@link PersistenceOperationKind#READ read} or
 * {@link PersistenceOperationKind#WRITE write} from its name, then runs the
 * behavior chain (metrics outermost, retry, routing innermost) with the real
 * method invocation at the tail. Each behavior's callable is the next behavior in
 * line; the innermost callable is {@code invocation.proceed()}. A behavior that
 * does not apply to the call passes it through unchanged, so an inert chain adds
 * only the fold's negligible overhead.
 * </p>
 *
 * <p>
 * Method-name classification follows the generated output-port surface: the
 * mutating operations ({@code save}, {@code update*}, {@code delete*},
 * {@code restore*}, {@code patch*}) are writes; everything else ({@code findById},
 * {@code findAll}, {@code existsById}, {@code count}, {@code aggregate}) is a read.
 * A write is therefore never routed to a replica and is retried only under the
 * effect-free failure categories the policy names.
 * </p>
 *
 * {@snippet :
 * MethodInterceptor interceptor = new PersistencePortInterceptor("companyOutputPort", behaviors);
 * ProxyFactory factory = new ProxyFactory(outputPortBean);
 * factory.setProxyTargetClass(true);
 * factory.addAdvice(interceptor);
 * Object proxy = factory.getProxy();
 * }
 *
 * @author Malcolm Rozé
 * @see    PersistenceBehavior
 * @since  0.9.0
 */
public final class PersistencePortInterceptor implements MethodInterceptor {

    /** Method-name prefixes that mutate the store (everything else is a read). */
    private static final List<String> WRITE_PREFIXES
        = List.of("save", "update", "delete", "restore", "patch", "insert");

    /** The wrapped output-port bean name — the low-cardinality tag for the chain. */
    private final String portName;

    /** Resolves the behavior chain on first call, once every bean exists. */
    private final Supplier<List<PersistenceBehavior>> chainSupplier;

    /** The resolved chain, cached after the first invocation; empty means pass-through. */
    private @Nullable List<PersistenceBehavior> behaviors;

    /**
     * Creates an interceptor that folds a lazily-resolved behavior chain around a
     * port.
     *
     * <p>
     * The chain is resolved on the first intercepted call — after the context has
     * refreshed and every policy-binding bean exists — so the interceptor can be
     * installed during bean creation without triggering premature binding
     * instantiation. An empty resolved chain makes every call a straight
     * pass-through.
     * </p>
     *
     * @param portName      the wrapped output-port bean name.
     * @param chainSupplier resolves the ordered behavior chain on first use.
     */
    public PersistencePortInterceptor(final String portName, final Supplier<List<PersistenceBehavior>> chainSupplier) {

        this.portName = Objects.requireNonNull(portName, "portName");
        this.chainSupplier = Objects.requireNonNull(chainSupplier, "chainSupplier");
    }

    @Override
    @SuppressWarnings("checkstyle:IllegalThrows")
    public @Nullable Object invoke(final MethodInvocation invocation) throws Throwable {

        final List<PersistenceBehavior> chain = chain();

        if (chain.isEmpty()) {

            return invocation.proceed();
        }
        final PersistenceOperationKind kind = kindOf(invocation.getMethod().getName());
        PersistenceCallable<@Nullable Object> callable = proceedCallable(invocation);

        for (int index = chain.size() - 1; index >= 0; index--) {

            final PersistenceBehavior behavior = chain.get(index);
            final PersistenceCallable<@Nullable Object> next = callable;
            callable = () -> behavior.around(kind, portName, next);
        }
        return callable.call();
    }

    private List<PersistenceBehavior> chain() {

        List<PersistenceBehavior> current = behaviors;

        if (current == null) {

            current = List.copyOf(chainSupplier.get());
            behaviors = current;
        }
        return current;
    }

    @SuppressWarnings({
        "checkstyle:IllegalCatch", "PMD.AvoidCatchingGenericException"
    })
    private static PersistenceCallable<@Nullable Object> proceedCallable(final MethodInvocation invocation) {

        return () -> {

            try {

                return invocation.proceed();
            } catch (final Exception | Error rethrow) {

                throw rethrow;
            } catch (final Throwable other) {

                throw new IllegalStateException(other);
            }
        };
    }

    private static PersistenceOperationKind kindOf(final String methodName) {

        final String lower = methodName.toLowerCase(Locale.ROOT);

        for (final String prefix: WRITE_PREFIXES) {

            if (lower.startsWith(prefix)) {

                return PersistenceOperationKind.WRITE;
            }
        }
        return PersistenceOperationKind.READ;
    }
}
