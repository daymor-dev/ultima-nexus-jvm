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

package dev.daymor.ultimanexus.jvm.configuration.spring.privacy.r2dbc;

import java.time.Clock;
import java.util.List;

import io.r2dbc.spi.ConnectionFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnSingleCandidate;
import org.springframework.context.annotation.Bean;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.transaction.reactive.TransactionalOperator;

import dev.daymor.ultimanexus.jvm.application.contract.privacy.LegalHoldPort;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.ReactiveSubjectDataPort;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.ReactiveSubjectErasureListener;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectCipherPort;
import dev.daymor.ultimanexus.jvm.infrastructure.r2dbc.privacy.R2dbcSubjectKeyStore;
import dev.daymor.ultimanexus.jvm.infrastructure.r2dbc.privacy.R2dbcSubjectTrailErasure;
import dev.daymor.ultimanexus.jvm.infrastructure.r2dbc.privacy.ReactiveSubjectDataContribution;
import dev.daymor.ultimanexus.jvm.infrastructure.r2dbc.privacy.ReactiveSubjectErasureOrchestrator;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.privacy.AesGcmSubjectCipher;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.privacy.PrivacyPortBeans;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.privacy.SubjectKeyGenerator;

/**
 * Wires the reactive relational data-privacy store.
 *
 * <p>
 * Publishes the reactive peers of the blocking privacy beans over the same
 * framework-owned tables, so a reactive application shreds a subject
 * exactly as a blocking one does — and does it through reactive operators
 * end to end, never blocking the event loop to complete an erasure.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    ReactiveSubjectErasureOrchestrator
 * @since  0.9.0
 */
// Ordered by name so this module needs no spring-boot-r2dbc dependency; the ordering is what makes the bean
// condition reliable, and the condition is required because r2dbc on the classpath does not imply the application
// defines a connection factory.
@AutoConfiguration(afterName = "org.springframework.boot.r2dbc.autoconfigure.R2dbcAutoConfiguration")
@ConditionalOnClass({
    DatabaseClient.class, ConnectionFactory.class
})
@ConditionalOnSingleCandidate(ConnectionFactory.class)
public class R2dbcPrivacyAutoConfig {

    /**
     * Publishes the cipher a subject's encrypted fields are protected
     * with.
     *
     * @return the AES-GCM cipher.
     */
    @Bean
    @ConditionalOnMissingBean(SubjectCipherPort.class)
    public SubjectCipherPort ultimaNexusReactiveSubjectCipher() {

        return new AesGcmSubjectCipher();
    }

    /**
     * Publishes the reactive per-subject key store.
     *
     * @param  connectionFactory the application's connection factory.
     * @return                   the key store.
     */
    @Bean
    @ConditionalOnMissingBean(R2dbcSubjectKeyStore.class)
    public R2dbcSubjectKeyStore ultimaNexusReactiveSubjectKeyStore(final ConnectionFactory connectionFactory) {

        final SubjectKeyGenerator generator = new SubjectKeyGenerator();
        return new R2dbcSubjectKeyStore(DatabaseClient.create(connectionFactory), generator::generate,
            Clock.systemUTC());
    }

    /**
     * Publishes the reactive audit-trail eraser.
     *
     * @param  connectionFactory the application's connection factory.
     * @return                   the trail eraser.
     */
    @Bean
    @ConditionalOnMissingBean(R2dbcSubjectTrailErasure.class)
    public R2dbcSubjectTrailErasure ultimaNexusReactiveSubjectTrailErasure(final ConnectionFactory connectionFactory) {

        return new R2dbcSubjectTrailErasure(DatabaseClient.create(connectionFactory));
    }

    /**
     * Publishes the reactive orchestrator answering both rights.
     *
     * <p>
     * Conditional on at least one reactive contribution existing: an
     * application with no {@code @PersonalData} entity on the reactive
     * stack has no data subject to answer about.
     * </p>
     *
     * <p>
     * Registered under its own name and not primary: ordinary injections receive the authorizing port below. A
     * trusted system caller with no signed-in user injects this one by that name.
     * </p>
     *
     * @param  contributions the generated per-entity contributions.
     * @param  legalHolds    the application's legal-hold declarations.
     * @param  keyStore      the reactive key store.
     * @param  trailErasure  the reactive trail eraser.
     * @param  listeners     the application's pre-erase guards and post-erase hooks.
     * @param  transactions  the operator running the erasure in a transaction that joins the caller's, when the
     *                       application has a reactive transaction manager.
     * @return               the reactive orchestrator.
     */
    @Bean(PrivacyPortBeans.RAW_REACTIVE_SUBJECT_DATA_PORT)
    @ConditionalOnBean(ReactiveSubjectDataContribution.class)
    @ConditionalOnMissingBean(name = PrivacyPortBeans.RAW_REACTIVE_SUBJECT_DATA_PORT)
    public ReactiveSubjectDataPort ultimaNexusRawReactiveSubjectDataPort(
        final List<ReactiveSubjectDataContribution> contributions, final ObjectProvider<LegalHoldPort> legalHolds,
        final ObjectProvider<R2dbcSubjectKeyStore> keyStore,
        final ObjectProvider<R2dbcSubjectTrailErasure> trailErasure,
        final ObjectProvider<ReactiveSubjectErasureListener> listeners,
        final ObjectProvider<TransactionalOperator> transactions) {

        return new ReactiveSubjectErasureOrchestrator(contributions, legalHolds.getIfAvailable(),
            keyStore.getIfAvailable(), trailErasure.getIfAvailable(), listeners.orderedStream().toList(),
            transactions.getIfAvailable(), Clock.systemUTC());
    }
}
