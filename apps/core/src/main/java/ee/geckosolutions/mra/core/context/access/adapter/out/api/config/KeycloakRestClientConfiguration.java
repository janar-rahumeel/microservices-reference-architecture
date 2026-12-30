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
package ee.geckosolutions.mra.core.context.access.adapter.out.api.config;

import ee.geckosolutions.mra.common.platform.http.ServiceClientGroups;
import ee.geckosolutions.mra.core.context.access.adapter.out.api.KeycloakAdminV1Client;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.converter.FormHttpMessageConverter;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientManager;
import org.springframework.security.oauth2.client.endpoint.OAuth2AccessTokenResponseClient;
import org.springframework.security.oauth2.client.endpoint.OAuth2ClientCredentialsGrantRequest;
import org.springframework.security.oauth2.client.endpoint.RestClientClientCredentialsTokenResponseClient;
import org.springframework.security.oauth2.client.http.OAuth2ErrorResponseErrorHandler;
import org.springframework.security.oauth2.client.web.client.support.OAuth2RestClientHttpServiceGroupConfigurer;
import org.springframework.security.oauth2.core.http.converter.OAuth2AccessTokenResponseHttpMessageConverter;
import org.springframework.web.client.RestClient;
import org.springframework.web.service.registry.ImportHttpServices;

@Configuration(proxyBeanMethods = false)
@ImportHttpServices(group = ServiceClientGroups.KEYCLOAK, types = KeycloakAdminV1Client.class)
public class KeycloakRestClientConfiguration {

    @Bean
    OAuth2RestClientHttpServiceGroupConfigurer oAuth2RestClientHttpServiceGroupConfigurer(
            OAuth2AuthorizedClientManager oAuth2AuthorizedClientManager) {
        return OAuth2RestClientHttpServiceGroupConfigurer.from(oAuth2AuthorizedClientManager);
    }

    @Bean
    OAuth2AccessTokenResponseClient<OAuth2ClientCredentialsGrantRequest> oAuth2AccessTokenResponseClient(
            RestClient.Builder restClientBuilder) {
        OAuth2ErrorResponseErrorHandler oAuth2ErrorResponseErrorHandler = new OAuth2ErrorResponseErrorHandler();
        RestClientClientCredentialsTokenResponseClient tokenResponseClient = new RestClientClientCredentialsTokenResponseClient();
        tokenResponseClient.setRestClient(restClientBuilder.configureMessageConverters(messageConverters -> {
            messageConverters.addCustomConverter(new FormHttpMessageConverter());
            messageConverters.addCustomConverter(new OAuth2AccessTokenResponseHttpMessageConverter());
        })
                .defaultStatusHandler(
                        HttpStatusCode::isError,
                        (request, response) -> oAuth2ErrorResponseErrorHandler
                                .handleError(request.getURI(), request.getMethod(), response))
                .build());
        return tokenResponseClient;
    }

}
