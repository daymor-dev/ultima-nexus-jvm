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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test.functional;

import java.util.ArrayList;
import java.util.List;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.ControllerSurfaceFlags;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.OwnershipTestPlan;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.SecurityRolesResolver;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.SpringTestClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.SuiteWebStack;

/**
 * Builds the class-level {@code @Import} extra configs and the merged
 * {@code @TestPropertySource} a generated {@code {Entity}FT} needs
 * because one or more of its cross-cutting suites requires an imported
 * test config or an enabling runtime property.
 *
 * <p>
 * The Hibernate-statistics config rides the {@code @Import}; secured
 * and observability suites each add their fixture config and an
 * enabling property. Properties are merged into a single
 * {@code @TestPropertySource} so a suite combination never emits two
 * (non-repeatable) annotations.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class FtClassAnnotations {

    /** {@code @TestPropertySource} {@code properties} member name. */
    private static final String PROPERTIES_MEMBER = "properties";

    /** Property enabling the framework's opt-in security filter chain. */
    private static final String SECURITY_FILTER_CHAIN_PROPERTY = "ultima-nexus.security.filter-chain.enabled=true";

    /** Property enabling annotation-driven Micrometer observations. */
    private static final String OBSERVATIONS_ENABLED_PROPERTY = "management.observations.annotations.enabled=true";

    /**
     * Property starting Vaadin in production mode.
     *
     * <p>
     * Vaadin initialises for the whole application context, so a test that starts the application on
     * a random port reaches it even when the entity under test declares no view. Outside production
     * mode Vaadin looks for a development server the test run does not provide, and the context fails
     * to start.
     * </p>
     */
    private static final String VAADIN_PRODUCTION_PROPERTY = "vaadin.productionMode=true";

    private FtClassAnnotations() {

        // Not instantiable
    }

    /**
     * Returns the {@code @SpringBootTest} starting the application on a random port on the stack the entity's
     * controller is served by.
     *
     * @param  metadata the entity metadata
     * @return          the annotation
     */
    static AnnotationSpec springBootTest(final EntityMetadata metadata) {

        return SuiteWebStack.servingEntity(metadata.adapterPlan()).springBootTestOnRandomPort().build();
    }

    /**
     * Returns the extra {@code @Import} configs the FT needs beyond the
     * always-imported Postgres container config.
     *
     * @param  metadata     the entity metadata
     * @param  flags        the resolved surface flags
     * @param  plans        the resolved read-side seed recipes
     * @param  capabilities the resolved entity-level capability annotations
     * @return              the extra configs to import
     */
    static List<ClassName> extraImportConfigs(
        final EntityMetadata metadata, final ControllerSurfaceFlags flags, final ReadSidePlans plans,
        final FtCapabilityConfigs capabilities) {

        final List<ClassName> configs = new ArrayList<>(StatisticsImportConfigs.forEntity(metadata, flags, plans));

        if (ObservabilityAccessMethods.applies(metadata, flags)) {

            configs.add(SpringTestClassNames.OBSERVATION_FT_TEST_CONFIG);
        }

        if (FtMixinGates.eventsApply(metadata, flags, capabilities.events())) {

            configs.add(SpringTestClassNames.EVENT_RECORDER_TEST_CONFIG);
        }

        // The functional test runs the whole application, so an outbound boundary the entity's
        // adapter plan reaches — a downstream HTTP service, a model — must be provided or the write
        // path fails on a connection the test environment cannot make. An HTTP call, blocking or
        // reactive, is sent to a real downstream server, so the client's own status handling and the
        // 502 a refused call answers are exercised too; a model is stubbed, as the Postgres container
        // config provides the store.
        final AdapterPlan adapterPlan = metadata.adapterPlan();

        if (adapterPlan.hasHttpOutput() || adapterPlan.hasReactiveHttpOutput()) {

            configs.add(DownstreamTestClassNames.HTTP_DOWNSTREAM_TEST_CONFIG);
        }

        if (adapterPlan.hasAiOutput()) {

            configs.add(SpringTestClassNames.AI_STUB_TEST_CONFIG);
        }

        // Unlike a stubbed boundary, a drain is proven against a real broker: the suite publishes to
        // the topic and the generated reader consumes it.
        if (FtMixinGates.batchDrainApplies(metadata, flags, capabilities.batch())) {

            configs.add(BatchTestClassNames.KAFKA_CONTAINER_TEST_CONFIG);
        }
        return configs;
    }

    /**
     * Returns the merged {@code @TestPropertySource}, or {@code null}
     * when no suite requires an enabling property.
     *
     * @param  metadata      the entity metadata
     * @param  flags         the resolved surface flags
     * @param  securityRoles the round-wide resolved roles, which say whether
     *                       the application secures anything at all
     * @param  ownership     how the suite authenticates on this entity, which is a
     *                       reason to keep the chain on even with no role declared
     * @return               the property-source annotation, or {@code null}
     */
    static @Nullable AnnotationSpec testPropertySource(
        final EntityMetadata metadata, final ControllerSurfaceFlags flags,
        final SecurityRolesResolver.SecurityRoles securityRoles, final OwnershipTestPlan ownership) {

        final List<String> properties = new ArrayList<>();

        if (SecuredAccessMethods.needsToken(flags, securityRoles, ownership)) {

            properties.add(SECURITY_FILTER_CHAIN_PROPERTY);
        } else {

            // Keyed on the application, never on this entity: the chain is application-wide and on by
            // default, ending in anyRequest().authenticated(). An application where nothing is secured
            // has no rules for it to enforce, so leaving it on serves every endpoint behind a credential
            // the test cannot have. Deciding this per entity instead would switch the chain off for the
            // unsecured entities of an application that does secure others — refused at startup by the
            // guard that catches rules nothing enforces.
            properties.add(SecuredAccessMethods.CHAIN_DISABLED_PROPERTY);
        }

        if (ObservabilityAccessMethods.applies(metadata, flags)) {

            properties.add(OBSERVATIONS_ENABLED_PROPERTY);
        }

        if (flags.classpath().vaadin()) {

            properties.add(VAADIN_PRODUCTION_PROPERTY);
        }

        if (properties.isEmpty()) {

            return null;
        }
        final AnnotationSpec.Builder builder = AnnotationSpec.builder(SpringTestClassNames.TEST_PROPERTY_SOURCE);

        for (final String property: properties) {

            builder.addMember(PROPERTIES_MEMBER, "$S", property);
        }
        return builder.build();
    }
}
