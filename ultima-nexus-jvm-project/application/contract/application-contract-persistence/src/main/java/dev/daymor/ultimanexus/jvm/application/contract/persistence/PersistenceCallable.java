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

package dev.daymor.ultimanexus.jvm.application.contract.persistence;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import org.jspecify.annotations.Nullable;

/**
 * A single persistence-port invocation a {@link PersistenceBehavior} wraps —
 * a deferred call to the real output port that the behavior may run once, retry,
 * time, or route.
 *
 * <p>
 * It is the neutral equivalent of a checked {@link java.util.concurrent.Callable}
 * whose {@code call} yields the port method's return value (which may be
 * {@code null} — {@code findById} legitimately returns {@code null} for a missing
 * row). Declaring {@code throws Exception} lets a behavior propagate the store's
 * own checked or unchecked failure unchanged when it decides not to (or has
 * exhausted) a retry, so the caller sees the original exception rather than a
 * wrapper.
 * </p>
 *
 * {@snippet :
 *
 * PersistenceCallable<Company> call = () -> repository.findById(id);
 *
 * Company result = behavior.around(PersistenceOperationKind.READ, "companyOutputPort", call);
 * }
 *
 * @param  <T> the port method's return type
 * @author     Malcolm Rozé
 * @see        PersistenceBehavior
 * @since      0.9.0
 */
@FunctionalInterface
public interface PersistenceCallable<T extends @Nullable Object> {

    /**
     * Invokes the wrapped port method.
     *
     * @return           the port method's result, which may be {@code null}
     * @throws Exception the store failure raised by the port method, propagated
     *                   unchanged
     */
    @SuppressWarnings({
        "checkstyle:IllegalThrows", "PMD.SignatureDeclareThrowsException"
    })
    @SuppressFBWarnings(
        value = "THROWS_METHOD_THROWS_CLAUSE_BASIC_EXCEPTION",
        justification = "The deferred port call must propagate any store failure unchanged.")
    T call() throws Exception;
}
