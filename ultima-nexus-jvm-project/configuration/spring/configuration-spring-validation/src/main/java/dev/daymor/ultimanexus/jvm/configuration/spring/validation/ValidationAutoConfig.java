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

package dev.daymor.ultimanexus.jvm.configuration.spring.validation;

import jakarta.validation.Validator;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.MessageSource;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

import dev.daymor.ultimanexus.jvm.application.contract.writable.CommandValidator;
import dev.daymor.ultimanexus.jvm.infrastructure.validation.BeanCommandValidator;

/**
 * Spring Boot auto-configuration that registers a
 * Spring-bean-aware Jakarta Bean Validation
 * {@link Validator} via
 * {@link LocalValidatorFactoryBean}.
 *
 * <p>
 * Activation is conditional: the auto-configuration is applied only
 * when a {@code jakarta.validation} implementation is on the
 * classpath ({@link Validator}), the context does not already
 * declare a {@link Validator} bean, and the runtime toggle
 * {@code ultima-nexus.validation.enabled} is left at its default
 * (or set to {@code true}). Setting the property to {@code false}
 * suppresses the auto-config entirely so an application can opt
 * out of framework-managed validation without classpath surgery.
 * </p>
 *
 * <p>
 * The registered {@link LocalValidatorFactoryBean} resolves
 * constraint validators as Spring beans, so a custom
 * {@code ConstraintValidator} can declare its dependencies through
 * constructor injection and the framework will satisfy them — no
 * field-injected {@code @Autowired} needed. A
 * {@link MessageSource} bean, when present, is wired so validation
 * messages can be externalised to the application's standard
 * message bundles.
 * </p>
 *
 * <p>
 * The same validator backs the {@link CommandValidator} the generated message
 * consumers and command-line commands check their models with, so a value
 * refused over REST is refused when it arrives over a broker or on the
 * command line.
 * </p>
 *
 * <p>
 * <b>Why this lives in the configuration layer</b> and not in the
 * annotation processor: registering the validator is a per-application
 * infrastructure concern, not a per-entity code-generation concern.
 * The processor only emits {@code @Valid} / {@code @Validated}
 * markers on generated controllers; the validator bean those
 * markers ultimately call lives here.
 * </p>
 *
 * {@snippet :
 * // Include this module (directly or transitively via a starter)
 * // on the classpath:
 * // implementation(projects.configurationSpringValidation)
 * //
 * // The framework then wires a Spring-bean-aware Validator so
 * // generated controllers' @Valid @RequestBody parameters fire
 * // Jakarta Bean Validation against the request type's
 * // @NotBlank / @Size / @Min ... constraints.
 * //
 * // To override, declare your own Validator bean — this auto-config
 * // backs off via @ConditionalOnMissingBean.
 * //
 * // To disable, set in application.properties:
 * // ultima-nexus.validation.enabled=false
 * }
 *
 * @author Malcolm Rozé
 * @see    Validator
 * @see    LocalValidatorFactoryBean
 * @since  0.9.0
 */
@AutoConfiguration
@ConditionalOnClass(Validator.class)
@ConditionalOnProperty(prefix = "ultima-nexus.validation", name = "enabled", matchIfMissing = true)
public class ValidationAutoConfig {

    /**
     * Registers a {@link LocalValidatorFactoryBean} as the
     * application's {@link Validator} when none is already defined.
     *
     * @param  messageSource the application {@link MessageSource},
     *                       wired into the validator when present
     *                       so {@code {message.key}} placeholders
     *                       in constraint messages resolve against
     *                       the application bundles
     * @return               the configured factory bean
     */
    // Marked primary because Spring MVC contributes its own `mvcValidator` later in the context, which the
    // condition above cannot see. Any consumer asking for a single Validator — Spring for GraphQL's annotated
    // controller configurer, for one — would otherwise fail startup on an ambiguous bean.
    @Bean
    @Primary
    @ConditionalOnMissingBean(Validator.class)
    public LocalValidatorFactoryBean ultimaNexusValidator(final ObjectProvider<MessageSource> messageSource) {

        final LocalValidatorFactoryBean factory = new LocalValidatorFactoryBean();
        messageSource.ifAvailable(factory::setValidationMessageSource);
        return factory;
    }

    /**
     * Registers the {@link CommandValidator} the command transports validate
     * their models with, over the application's {@link Validator}.
     *
     * @param  validator the application's validator
     * @return           the command validator
     */
    @Bean
    @ConditionalOnMissingBean(CommandValidator.class)
    public CommandValidator ultimaNexusCommandValidator(final Validator validator) {

        return new BeanCommandValidator(validator);
    }
}
