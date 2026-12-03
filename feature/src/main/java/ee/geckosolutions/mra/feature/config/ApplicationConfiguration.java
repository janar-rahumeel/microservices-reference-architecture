/*
 * SPDX-License-Identifier: Apache-2.0
 *
 * Copyright (C) 2026-present Gecko Solutions OÜ
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package ee.geckosolutions.mra.feature.config;

import java.util.UUID;

import ee.geckosolutions.mra.common.context.access.autoconfigure.UserServiceRestClientBuilder;
import ee.geckosolutions.mra.common.platform.http.HttpClientUtil;
import ee.geckosolutions.mra.common.platform.http.SecuredServiceProperties;
import ee.geckosolutions.mra.feature.config.persistence.SecurityContextAuditorAware;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.restclient.autoconfigure.RestClientBuilderConfigurer;
import org.springframework.boot.restclient.autoconfigure.RestClientSsl;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.domain.AuditorAware;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;
import org.springframework.http.HttpStatusCode;
import org.springframework.web.client.RestClient;
import org.springframework.web.servlet.config.annotation.ViewControllerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
@EnableJpaAuditing
@EnableConfigurationProperties(ApplicationProperties.class)
public class ApplicationConfiguration {

    @Bean
    AuditorAware<UUID> auditorAware() {
        return new SecurityContextAuditorAware();
    }

    @Bean
    @UserServiceRestClientBuilder
    RestClient.Builder coreServiceRestClientBuilder(
            ApplicationProperties applicationProperties,
            RestClientBuilderConfigurer restClientBuilderConfigurer,
            RestClientSsl restClientSsl) {
        SecuredServiceProperties securedServiceProperties = applicationProperties.getInternalServices().getCoreService();
        RestClient.Builder builder = restClientBuilderConfigurer.configure(RestClient.builder())
                .apply(HttpClientUtil.configure(securedServiceProperties))
                .defaultStatusHandler(HttpStatusCode::isError, (ignoredHttpRequest, ignoredClientHttpResponse) -> {
                });
        securedServiceProperties.getBundle().ifPresent(bundle -> builder.apply(restClientSsl.fromBundle(bundle)));
        return builder;
    }

    @Configuration(proxyBeanMethods = false)
    static class WebConfiguration implements WebMvcConfigurer {

        @Override
        public void addViewControllers(ViewControllerRegistry registry) {
            registry.addRedirectViewController("/", "/togglz-console/index");
        }

    }

}
