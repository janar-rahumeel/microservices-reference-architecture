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
import org.springframework.boot.http.client.ClientHttpRequestFactoryBuilder;
import org.springframework.boot.http.client.HttpClientSettings;
import org.springframework.boot.ssl.SslBundles;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.ClientHttpRequestFactory;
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

    private static final String ROOT_CA_SSL_BUNDLE_NAME = "root-ca";

    @Bean(IDENTITY_PROVIDER_REST_TEMPLATE_BEAN_NAME)
    RestTemplate restTemplate(SslBundles sslBundles) {
        return new RestTemplate(identityProviderRequestFactory(sslBundles));
    }

    private static ClientHttpRequestFactory identityProviderRequestFactory(SslBundles sslBundles) {
        HttpClientSettings httpClientSettings = sslBundles.getBundleNames().contains(ROOT_CA_SSL_BUNDLE_NAME)
                ? HttpClientSettings.ofSslBundle(sslBundles.getBundle(ROOT_CA_SSL_BUNDLE_NAME))
                : HttpClientSettings.defaults();
        return ClientHttpRequestFactoryBuilder.detect().build(httpClientSettings);
    }

    @Bean
    OAuth2AccessTokenResponseClient<OAuth2AuthorizationCodeGrantRequest> oAuth2AccessTokenResponseClient(
            @Qualifier(IDENTITY_PROVIDER_REST_TEMPLATE_BEAN_NAME) RestTemplate restTemplate) {
        RestClient restClient = RestClient.builder()
                .requestFactory(restTemplate.getRequestFactory())
                .configureMessageConverters(
                        messageConverters -> messageConverters.addCustomConverter(new FormHttpMessageConverter())
                                .addCustomConverter(new OAuth2AccessTokenResponseHttpMessageConverter()))
                .defaultStatusHandler(new OAuth2ErrorResponseErrorHandler())
                .build();
        RestClientAuthorizationCodeTokenResponseClient client = new RestClientAuthorizationCodeTokenResponseClient();
        client.setRestClient(restClient);
        return client;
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
