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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.privacy;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.ObjectProvider;

import dev.daymor.ultimanexus.jvm.annotation.ErasureStrategy;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.ErasureReport;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.LegalHold;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.LegalHoldPort;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectErasureListener;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectKeyStorePort;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectRef;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectTrailErasurePort;
import dev.daymor.ultimanexus.jvm.application.contract.security.Principal;
import dev.daymor.ultimanexus.jvm.application.contract.security.SecurityContextAccessor;

/**
 * The optional collaborators an erasure consults.
 *
 * <p>
 * Each of these is present only when the application opted into the
 * capability behind it — legal holds when it declares any, a key store when
 * it crypto-shreds, a trail eraser when it keeps audit trails, a security
 * context when it authenticates. Grouping them keeps the orchestrator
 * expressing the erasure itself rather than four independent
 * availability checks.
 * </p>
 *
 * {@snippet :
 *
 * PrivacySupportPorts support = new PrivacySupportPorts(holds, keys, trails, security);
 *
 * List<LegalHold> applicable = support.applicableHolds(subject, erasedAt);
 * }
 *
 * @author Malcolm Rozé
 * @see    SubjectErasureOrchestrator
 * @since  0.9.0
 */
public class PrivacySupportPorts {

    /** Supplies the application's legal holds, when it declares any. */
    private final ObjectProvider<LegalHoldPort> legalHolds;

    /** Supplies the subject key store, when crypto-shredding is available. */
    private final ObjectProvider<SubjectKeyStorePort> keyStore;

    /** Supplies the audit-trail eraser, when the application keeps trails. */
    private final ObjectProvider<SubjectTrailErasurePort> trailErasure;

    /** Supplies the current principal, for the erasure record. */
    private final ObjectProvider<SecurityContextAccessor> securityContext;

    /** Supplies the application's pre-erase guards and post-erase hooks, in bean order. */
    private final ObjectProvider<SubjectErasureListener> listeners;

    /**
     * Groups the optional collaborators.
     *
     * @param legalHolds      the legal-hold provider.
     * @param keyStore        the subject key-store provider.
     * @param trailErasure    the audit-trail eraser provider.
     * @param securityContext the security-context provider.
     * @param listeners       the erasure-listener provider.
     */
    public PrivacySupportPorts(
        final ObjectProvider<LegalHoldPort> legalHolds, final ObjectProvider<SubjectKeyStorePort> keyStore,
        final ObjectProvider<SubjectTrailErasurePort> trailErasure,
        final ObjectProvider<SecurityContextAccessor> securityContext,
        final ObjectProvider<SubjectErasureListener> listeners) {

        this.legalHolds = legalHolds;
        this.keyStore = keyStore;
        this.trailErasure = trailErasure;
        this.securityContext = securityContext;
        this.listeners = listeners;
    }

    /**
     * Gives every application guard the chance to refuse the erasure, before anything is changed.
     *
     * @param subject  the data subject about to be erased.
     * @param strategy the requested strategy.
     */
    public void beforeErase(final SubjectRef subject, final ErasureStrategy strategy) {

        listeners.orderedStream().forEach(listener -> listener.beforeErase(subject, strategy));
    }

    /**
     * Lets every application hook finish the erasure, in the erasure's own transaction.
     *
     * @param subject  the data subject that was erased.
     * @param strategy the requested strategy.
     * @param report   what the erasure removed and withheld.
     */
    public void afterErase(final SubjectRef subject, final ErasureStrategy strategy, final ErasureReport report) {

        listeners.orderedStream().forEach(listener -> listener.afterErase(subject, strategy, report));
    }

    /**
     * Returns the retention obligations still in force for this subject.
     *
     * @param  subject  the data subject an erasure was requested for.
     * @param  erasedAt the instant the erasure runs.
     * @return          the applicable holds, empty when none apply or the
     *                  application declares none.
     */
    public List<LegalHold> applicableHolds(final SubjectRef subject, final Instant erasedAt) {

        final LegalHoldPort port = legalHolds.getIfAvailable();

        if (port == null) {

            return List.of();
        }
        return port.holdsFor(subject).stream().filter(hold -> hold.appliesAt(erasedAt)).toList();
    }

    /**
     * Destroys the subject's encryption key, if the application keeps one.
     *
     * @param subject the data subject being shredded.
     */
    public void destroyKey(final SubjectRef subject) {

        final SubjectKeyStorePort store = keyStore.getIfAvailable();

        if (store != null) {

            store.destroy(subject);
        }
    }

    /**
     * Clears the subject's recorded audit-trail values, if the application
     * keeps trails.
     *
     * @param subject the data subject being erased.
     */
    public void eraseTrail(final SubjectRef subject) {

        final SubjectTrailErasurePort port = trailErasure.getIfAvailable();

        if (port != null) {

            port.eraseTrail(subject);
        }
    }

    /**
     * Returns the principal requesting the erasure.
     *
     * @return the principal's name, or {@code null} when the erasure runs
     *         outside an authenticated context.
     */
    public @Nullable String currentPrincipal() {

        final SecurityContextAccessor accessor = securityContext.getIfAvailable();

        if (accessor == null) {

            return null;
        }
        return accessor.currentPrincipal().map(Principal::name).orElse(null);
    }

    /**
     * Returns whether the application can crypto-shred a subject.
     *
     * @return {@code true} when a key store is available.
     */
    public boolean supportsCryptoShred() {

        return Optional.ofNullable(keyStore.getIfAvailable()).isPresent();
    }
}
