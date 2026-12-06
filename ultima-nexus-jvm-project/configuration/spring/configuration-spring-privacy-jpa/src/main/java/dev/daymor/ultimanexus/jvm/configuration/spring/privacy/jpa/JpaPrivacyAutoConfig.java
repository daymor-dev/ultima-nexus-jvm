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

package dev.daymor.ultimanexus.jvm.configuration.spring.privacy.jpa;

import java.time.Clock;

import javax.sql.DataSource;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnSingleCandidate;
import org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.jdbc.core.JdbcTemplate;

import dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectCipherPort;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectKeyStorePort;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectTrailErasurePort;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.privacy.AesGcmSubjectCipher;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.privacy.SubjectKeyGenerator;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.privacy.jpa.JdbcSubjectKeyStore;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.privacy.jpa.JdbcSubjectTrailErasure;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.privacy.jpa.SubjectKeySchemaInitializer;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.privacy.jpa.SubjectTrailScope;

/**
 * Wires the relational data-privacy store.
 *
 * <p>
 * Publishes the per-subject key store a crypto-shred destroys keys
 * through, the cipher those keys protect fields with, and the trail eraser
 * that clears a subject's recorded audit values — plus the initializer
 * provisioning the key table at startup.
 * </p>
 *
 * <p>
 * Each bean is {@link ConditionalOnMissingBean}, so an application that
 * keeps its keys elsewhere — a hardware module, a managed key service —
 * replaces the default by declaring its own.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    JdbcSubjectKeyStore
 * @since  0.9.0
 */
// The bean condition is safe ONLY because of the explicit `after` ordering: it sees just the bean definitions
// processed so far, and without the ordering this configuration would run before DataSourceAutoConfiguration and
// silently skip itself — leaving a crypto-shred with no key store to destroy. It is also required: spring-jdbc on
// the classpath does not imply the application defines a data source, and without the condition a data-source-less
// application fails at startup on the injected DataSource.
@AutoConfiguration(after = DataSourceAutoConfiguration.class)
@ConditionalOnClass({
    JdbcTemplate.class, DataSource.class
})
@ConditionalOnSingleCandidate(DataSource.class)
public class JpaPrivacyAutoConfig {

    /**
     * Provisions the per-subject key table before anything writes to it.
     *
     * <p>
     * Not registered when {@code ultima-nexus.privacy.initialize-schema} is {@code false}, because the application's
     * generated migration chain creates the table.
     * </p>
     *
     * @param  dataSource the application's data source.
     * @return            the schema initializer.
     */
    @Bean
    @ConditionalOnProperty(prefix = "ultima-nexus.privacy", name = "initialize-schema", matchIfMissing = true)
    @ConditionalOnMissingBean(SubjectKeySchemaInitializer.class)
    public SubjectKeySchemaInitializer ultimaNexusSubjectKeySchemaInitializer(final DataSource dataSource) {

        return new SubjectKeySchemaInitializer(dataSource);
    }

    /**
     * Publishes the cipher a subject's encrypted fields are protected
     * with.
     *
     * @return the AES-GCM cipher.
     */
    @Bean
    @ConditionalOnMissingBean(SubjectCipherPort.class)
    public SubjectCipherPort ultimaNexusSubjectCipher() {

        return new AesGcmSubjectCipher();
    }

    /**
     * Publishes the per-subject key store.
     *
     * @param  dataSource the application's data source.
     * @return            the key store.
     */
    @Bean
    @ConditionalOnMissingBean(SubjectKeyStorePort.class)
    public SubjectKeyStorePort ultimaNexusSubjectKeyStore(final DataSource dataSource) {

        final SubjectKeyGenerator generator = new SubjectKeyGenerator();
        // The system clock directly rather than an injected Clock bean: another auto-configuration already publishes
        // one conditionally, and a second conditional declaration would make which of them wins depend on load order.
        return new JdbcSubjectKeyStore(new JdbcTemplate(dataSource), generator::generate, Clock.systemUTC());
    }

    /**
     * Publishes the audit-trail eraser.
     *
     * <p>
     * Conditional on a {@link SubjectTrailScope}, which the generated
     * privacy glue supplies only when the application actually audits an
     * entity holding a subject's data. Without one there is no trail to
     * clear, and publishing an eraser would suggest otherwise.
     * </p>
     *
     * @param  dataSource the application's data source.
     * @param  scope      names the rows a subject's data reaches.
     * @return            the trail eraser.
     */
    @Bean
    @ConditionalOnBean(SubjectTrailScope.class)
    @ConditionalOnMissingBean(SubjectTrailErasurePort.class)
    public SubjectTrailErasurePort ultimaNexusSubjectTrailErasure(
        final DataSource dataSource, final SubjectTrailScope scope) {

        return new JdbcSubjectTrailErasure(new JdbcTemplate(dataSource), scope)::eraseTrail;
    }
}
