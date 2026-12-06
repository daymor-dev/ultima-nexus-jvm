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

package dev.daymor.ultimanexus.jvm.configuration.spring.frontend;

import java.util.Locale;

import com.vaadin.flow.i18n.I18NProvider;
import com.vaadin.flow.server.VaadinServiceInitListener;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.MessageSource;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.i18n.LocaleContextHolder;
import org.thymeleaf.spring6.templateresolver.SpringResourceTemplateResolver;
import org.thymeleaf.templatemode.TemplateMode;
import org.thymeleaf.templateresolver.ITemplateResolver;

import dev.daymor.ultimanexus.jvm.application.contract.ui.UiAppearanceSource;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiBaseTheme;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiColorScheme;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiLocaleSource;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiTextResolver;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiTheme;
import dev.daymor.ultimanexus.jvm.infrastructure.frontend.htmx.HtmxErrorAdvice;
import dev.daymor.ultimanexus.jvm.infrastructure.frontend.htmx.HtmxNavAdvice;
import dev.daymor.ultimanexus.jvm.infrastructure.frontend.htmx.HtmxNavRegistry;
import dev.daymor.ultimanexus.jvm.infrastructure.frontend.htmx.HtmxThemeController;
import dev.daymor.ultimanexus.jvm.infrastructure.frontend.htmx.MessageSourceUiTextResolver;
import dev.daymor.ultimanexus.jvm.infrastructure.frontend.vaadin.VaadinFailureNotifier;
import dev.daymor.ultimanexus.jvm.infrastructure.frontend.vaadin.VaadinLocaleSupport;
import dev.daymor.ultimanexus.jvm.infrastructure.frontend.vaadin.VaadinThemeInjector;

/**
 * Spring Boot auto-configuration that themes the framework's generated frontend.
 *
 * <p>
 * Exposes the {@link UiTheme}, base theme, and color scheme the generated Vaadin
 * and htmx views render with, resolved from {@code ultima-nexus.frontend.*} over
 * the framework default palette, so a monorepo application restyles its whole
 * generated frontend from configuration with no code. The theme bean is
 * conditional on the absence of an application-supplied one, so a custom
 * {@link UiTheme} bean transparently takes over. Each backend's applier is
 * registered only when that backend is on the classpath: a Vaadin
 * {@code VaadinThemeInjector} injects the resolved theme into every served page,
 * and an htmx {@code HtmxThemeController} serves it as a stylesheet — so the same
 * resolved theme reaches whichever backend the app generated.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    FrontendProperties
 * @since  0.9.0
 */
@AutoConfiguration
@EnableConfigurationProperties(FrontendProperties.class)
public class FrontendAutoConfig {

    /**
     * Registers the resolved {@link UiTheme} the generated views theme with.
     *
     * @param  properties the bound {@code ultima-nexus.frontend.*} properties.
     * @return            the resolved theme.
     */
    @Bean
    @ConditionalOnMissingBean
    public UiTheme ultimaNexusUiTheme(final FrontendProperties properties) {

        return properties.resolveTheme();
    }

    /**
     * Registers the resolver every renderer translates its text through.
     *
     * <p>
     * One bean rather than one per rendering backend, because the framework
     * supports both on a single classpath and two beans of the same type would
     * make which one wins depend on configuration order. Spring's
     * {@link MessageSource} is the backend chosen when it is available: it is
     * always present in a Spring Boot application, an application already keeps
     * its own copy there, and a Vaadin frontend contributes only the locale
     * lookup that is correct for it — so both renderers read one set of bundles.
     * </p>
     *
     * @param  messageSource the application's bundles, absent only outside Spring
     *                       Boot's own auto-configuration.
     * @param  localeSource  where the locale comes from, contributed by whichever
     *                       renderer is on the classpath.
     * @return               the resolver, falling back to the framework's own
     *                       wording for any key no bundle defines.
     */
    @Bean
    @ConditionalOnMissingBean
    public UiTextResolver ultimaNexusUiTextResolver(
        final ObjectProvider<MessageSource> messageSource, final ObjectProvider<UiLocaleSource> localeSource) {

        // The provider is asked per lookup rather than once here, so the resolver holds no live
        // bean: a Vaadin session carrying it can be serialized, and the bundles are found again on
        // the other side.
        return new MessageSourceUiTextResolver(messageSource::getIfAvailable,
            localeSource.getIfAvailable(UiLocaleSource::ofDefault));
    }

    /**
     * Wires the Vaadin theme applier, active only when the Vaadin backend is on the
     * classpath.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass(VaadinServiceInitListener.class)
    public static class VaadinThemeConfiguration {

        /**
         * Registers the listener that injects the resolved theme, base theme, and
         * color scheme into every served Vaadin page.
         *
         * @param  theme       the resolved theme.
         * @param  properties  the bound {@code ultima-nexus.frontend.*} properties.
         * @param  appearances where a person's own appearance choice is read from,
         *                     absent when the application offers no switch.
         * @return             the Vaadin theme injector.
         */
        @Bean
        @ConditionalOnMissingBean
        public VaadinThemeInjector ultimaNexusVaadinThemeInjector(
            final UiTheme theme, final FrontendProperties properties,
            final ObjectProvider<UiAppearanceSource> appearances) {

            final UiColorScheme scheme = properties.resolveColorScheme();
            final UiBaseTheme baseTheme = properties.resolveBaseTheme();
            // Falls back to following the device rather than requiring the bean: an application that
            // offers no switch must still start, and SYSTEM is the behaviour it had before one existed.
            return new VaadinThemeInjector(theme, scheme, baseTheme,
                appearances.getIfAvailable(UiAppearanceSource::ofSystem));
        }

        /**
         * Registers the listener that shows a failed action as a notification.
         * Without it an exception escaping a view reaches Vaadin's own handler,
         * which replaces the page with an overlay naming the exception.
         *
         * @param  textResolver resolves the failure's message for the UI's locale.
         * @return              the failure notifier.
         */
        @Bean
        @ConditionalOnMissingBean
        public VaadinFailureNotifier ultimaNexusVaadinFailureNotifier(final UiTextResolver textResolver) {

            return new VaadinFailureNotifier(textResolver);
        }

        /**
         * Bridges Vaadin's own translation lookup onto Spring's message bundles.
         *
         * <p>
         * Without it a Vaadin application would keep a second copy of every
         * translation, and the same key could answer differently on a Vaadin view
         * and an htmx page. Conditional on the application declaring no
         * {@link I18NProvider} of its own, so a custom one still wins.
         * </p>
         *
         * @param  messageSource the application's bundles.
         * @param  properties    the bound {@code ultima-nexus.frontend.*} properties.
         * @return               the bridging provider.
         */
        @Bean
        @ConditionalOnMissingBean(I18NProvider.class)
        public I18NProvider ultimaNexusVaadinTranslations(
            final ObjectProvider<MessageSource> messageSource, final FrontendProperties properties) {

            // The provider is asked per lookup rather than captured, so the returned provider
            // holds no live bean and a serialized Vaadin session can be restored.
            return new MessageSourceTranslations(messageSource::getIfAvailable, properties.resolveLocales());
        }

        /**
         * Contributes the locale lookup a Vaadin frontend translates against.
         *
         * <p>
         * A Vaadin view outlives the request that created it, so its locale lives
         * on the UI rather than on a request — reading the request-bound default
         * there would answer with the server's locale whatever the user chose.
         * </p>
         *
         * @return the Vaadin locale source.
         */
        @Bean
        @ConditionalOnMissingBean
        public UiLocaleSource ultimaNexusVaadinLocaleSource() {

            return VaadinLocaleSupport.localeSource(Locale.getDefault());
        }
    }

    /**
     * Wires the htmx theme applier, active only when the htmx backend is on the
     * classpath.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass({
        HtmxThemeController.class, SpringResourceTemplateResolver.class
    })
    public static class HtmxThemeConfiguration {

        /** The classpath location holding both shipped and user-supplied templates. */
        private static final String TEMPLATE_PREFIX = "classpath:/templates/";

        /** The template-file suffix the resolver appends to a view name. */
        private static final String TEMPLATE_SUFFIX = ".html";

        /** The resolver order that runs before the framework's shipped templates. */
        private static final int USER_OVERRIDE_ORDER = 1;

        /**
         * Registers the controller that serves the resolved theme and color scheme
         * as the stylesheet the shared htmx layout links.
         *
         * @param  theme      the resolved theme.
         * @param  properties the bound {@code ultima-nexus.frontend.*} properties.
         * @return            the htmx theme controller.
         */
        @Bean
        @ConditionalOnMissingBean
        public HtmxThemeController ultimaNexusHtmxThemeController(
            final UiTheme theme, final FrontendProperties properties) {

            return new HtmxThemeController(theme, properties.resolveColorScheme());
        }

        /**
         * Registers a high-priority template resolver so an application template at
         * the same path as a shipped one takes precedence.
         *
         * <p>
         * The framework ships its htmx templates under
         * {@code templates/ultima-nexus-frontend/}. This resolver runs before the
         * framework's own and checks whether the template exists in the application's
         * own {@code src/main/resources}; when it does the application's copy wins,
         * and when it does not the resolver falls through to the shipped default. So
         * a user overrides any single view — the list, the form, or the shared layout
         * with its named slots — by dropping a file at the same path, with no edit to
         * generated code.
         * </p>
         *
         * @return the user-override template resolver.
         */
        @Bean
        public ITemplateResolver ultimaNexusFrontendOverrideTemplateResolver() {

            final SpringResourceTemplateResolver resolver = new SpringResourceTemplateResolver();
            resolver.setPrefix(TEMPLATE_PREFIX);
            resolver.setSuffix(TEMPLATE_SUFFIX);
            resolver.setTemplateMode(TemplateMode.HTML);
            resolver.setCharacterEncoding("UTF-8");
            resolver.setCheckExistence(true);
            resolver.setCacheable(false);
            resolver.setOrder(USER_OVERRIDE_ORDER);
            return resolver;
        }

        /**
         * Registers the shared navigation registry the generated htmx views populate
         * at startup.
         *
         * @return the htmx navigation registry.
         */
        @Bean
        @ConditionalOnMissingBean
        public HtmxNavRegistry ultimaNexusHtmxNavRegistry() {

            return new HtmxNavRegistry();
        }

        /**
         * Registers the advice that exposes the navigation entries to every generated
         * htmx view, so the shared layout draws the same navigation bar everywhere.
         *
         * @param  navRegistry the shared navigation registry.
         * @return             the htmx navigation advice.
         */
        @Bean
        @ConditionalOnMissingBean
        public HtmxNavAdvice ultimaNexusHtmxNavAdvice(final HtmxNavRegistry navRegistry) {

            return new HtmxNavAdvice(navRegistry);
        }

        /**
         * Contributes the locale lookup a rendered page translates against.
         *
         * <p>
         * Spring has already resolved the request's locale — from
         * {@code Accept-Language}, a cookie, or the session, per the application's
         * {@code LocaleResolver} — before a controller runs.
         * </p>
         *
         * @return the request-bound locale source.
         */
        @Bean
        @ConditionalOnMissingBean
        public UiLocaleSource ultimaNexusHtmxLocaleSource() {

            return LocaleContextHolder::getLocale;
        }

        /**
         * Registers the advice that renders a failed page request as a message.
         *
         * <p>
         * Registered explicitly rather than left to component scanning: the
         * framework's classes sit outside an application's scanned packages, so the
         * {@code @ControllerAdvice} stereotype alone never instantiates this — and an
         * advice that is never instantiated silently lets stack traces reach the page
         * it exists to protect.
         * </p>
         *
         * @param  textResolver resolves the failure's message for the request locale.
         * @return              the htmx error advice.
         */
        @Bean
        @ConditionalOnMissingBean
        public HtmxErrorAdvice ultimaNexusHtmxErrorAdvice(final UiTextResolver textResolver) {

            return new HtmxErrorAdvice(textResolver);
        }
    }
}
