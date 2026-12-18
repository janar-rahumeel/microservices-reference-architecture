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

import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.restclient.RestTemplateBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.converter.FormHttpMessageConverter;
import org.springframework.security.oauth2.client.endpoint.OAuth2AccessTokenResponseClient;
import org.springframework.security.oauth2.client.endpoint.OAuth2AuthorizationCodeGrantRequest;
import org.springframework.security.oauth2.client.endpoint.RestClientAuthorizationCodeTokenResponseClient;
import org.springframework.security.oauth2.client.http.OAuth2ErrorResponseErrorHandler;
import org.springframework.security.oauth2.client.oidc.authentication.OidcIdTokenDecoderFactory;
import org.springframework.security.oauth2.client.oidc.authentication.OidcIdTokenValidator;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.core.http.converter.OAuth2AccessTokenResponseHttpMessageConverter;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtDecoderFactory;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestTemplate;

@Configuration(proxyBeanMethods = false)
public class OAuth2ClientConfiguration {

    public static final String IDENTITY_PROVIDER_REST_TEMPLATE_BEAN_NAME = "identityProviderRestTemplate";

    @Bean(IDENTITY_PROVIDER_REST_TEMPLATE_BEAN_NAME)
    RestTemplate restTemplate(RestTemplateBuilder restTemplateBuilder) {
        return restTemplateBuilder.build();
    }

    @Bean
    OAuth2AccessTokenResponseClient<OAuth2AuthorizationCodeGrantRequest> authorizationCodeTokenResponseClient(
            RestClient.Builder restClientBuilder) {
        OAuth2ErrorResponseErrorHandler oAuth2ErrorResponseErrorHandler = new OAuth2ErrorResponseErrorHandler();
        RestClientAuthorizationCodeTokenResponseClient tokenResponseClient = new RestClientAuthorizationCodeTokenResponseClient();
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

    @Bean
    JwtDecoderFactory<ClientRegistration> jwtDecoderFactory(
            @Qualifier(IDENTITY_PROVIDER_REST_TEMPLATE_BEAN_NAME) RestTemplate restTemplate) {
        Map<String, JwtDecoder> jwtDecoders = new ConcurrentHashMap<>();
        return clientRegistration -> jwtDecoders.computeIfAbsent(clientRegistration.getRegistrationId(), ignored -> {
            NimbusJwtDecoder jwtDecoder = NimbusJwtDecoder.withJwkSetUri(
                    Objects.requireNonNull(clientRegistration.getProviderDetails().getJwkSetUri(), "JWK set URI is null"))
                    .restOperations(restTemplate)
                    .build();
            jwtDecoder.setJwtValidator(JwtValidators.createDefaultWithValidators(new OidcIdTokenValidator(clientRegistration)));
            jwtDecoder.setClaimSetConverter(OidcIdTokenDecoderFactory.createDefaultClaimTypeConverter());
            return jwtDecoder;
        });
    }

}
