/*
 * SPDX-License-Identifier: NONE
 *
 * Copyright (C) 2026-present Gecko Solutions OÜ
 * All rights reserved.
 *
 * This software is the proprietary and confidential property of Gecko Solutions OÜ.
 * Unauthorized copying, redistribution, or modification of this file, in whole or in part,
 * is strictly prohibited without prior written consent from Gecko Solutions OÜ.
 *
 * For licensing information, contact: licensing@geckosolutions.ee
 */
package ee.geckosolutions.mra.common.context.access.autoconfigure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.util.UUID;

import ee.geckosolutions.mra.common.context.access.adapter.in.security.AccessOAuth2UserService;
import ee.geckosolutions.mra.common.context.access.application.AuthenticationService;
import ee.geckosolutions.mra.common.context.access.application.exception.AuthenticatedUserNotFoundException;
import ee.geckosolutions.mra.common.platform.http.autoconfigure.ServiceClientAutoConfiguration;
import ee.geckosolutions.mra.common.test.MockRestClientCustomizer;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.http.client.autoconfigure.service.HttpServiceClientPropertiesAutoConfiguration;
import org.springframework.boot.restclient.RestClientCustomizer;
import org.springframework.boot.restclient.autoconfigure.service.HttpServiceClientAutoConfiguration;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AuthenticationServiceException;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.registration.InMemoryClientRegistrationRepository;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.web.client.MockRestServiceServer;

class AccessAutoConfigurationTest {

    private static final String CORE_BASE_URL_PROPERTY = "spring.http.serviceclient.core.base-url=http://core.test";

    private final MockRestClientCustomizer mockRestClientCustomizer = new MockRestClientCustomizer();
    private final MockRestServiceServer mockRestServiceServer = mockRestClientCustomizer.getMockRestServiceServer();
    private final WebApplicationContextRunner contextRunner = new WebApplicationContextRunner()
            .withConfiguration(
                    AutoConfigurations.of(
                            AccessAutoConfiguration.class,
                            ServiceClientAutoConfiguration.class,
                            HttpServiceClientPropertiesAutoConfiguration.class,
                            HttpServiceClientAutoConfiguration.class))
            .withBean(RestClientCustomizer.class, () -> mockRestClientCustomizer);

    @Test
    void testThatAccessIsNotConfiguredWithoutResourceServerOrClientRegistrations() {
        // given
        WebApplicationContextRunner webApplicationContextRunner = contextRunner.withPropertyValues(CORE_BASE_URL_PROPERTY);

        // when
        webApplicationContextRunner.run(context -> {

            // then
            assertThat(context).hasNotFailed();
            assertThat(context).doesNotHaveBean(AuthenticationService.class);
        });
    }

    @Test
    void testThatAccessIsNotConfiguredWithoutCoreServiceBaseUrl() {
        // given
        WebApplicationContextRunner webApplicationContextRunner = contextRunner
                .withUserConfiguration(ResourceServerConfiguration.class);

        // when
        webApplicationContextRunner.run(context -> {

            // then
            assertThat(context).hasNotFailed();
            assertThat(context).doesNotHaveBean(AuthenticationService.class);
        });
    }

    @Test
    void testThatAuthenticationServiceIsConfiguredForResourceServer() {
        // given
        WebApplicationContextRunner webApplicationContextRunner = contextRunner.withPropertyValues(CORE_BASE_URL_PROPERTY)
                .withUserConfiguration(ResourceServerConfiguration.class);

        // when
        webApplicationContextRunner.run(context -> {

            // then
            assertThat(context).hasNotFailed();
            assertThat(context).hasSingleBean(AuthenticationService.class);
            assertThat(context).doesNotHaveBean(AccessOAuth2UserService.class);
        });
    }

    @Test
    void testThatAuthenticationServiceIsConfiguredForClientRegistrations() {
        // given
        WebApplicationContextRunner webApplicationContextRunner = contextRunner.withPropertyValues(CORE_BASE_URL_PROPERTY)
                .withUserConfiguration(ClientRegistrationConfiguration.class);

        // when
        webApplicationContextRunner.run(context -> {

            // then
            assertThat(context).hasNotFailed();
            assertThat(context).hasSingleBean(AuthenticationService.class);
            assertThat(context).hasSingleBean(AccessOAuth2UserService.class);
        });
    }

    @Test
    void testThatAuthoritiesAreResolvedFromCoreService() {
        // given
        UUID id = UUID.randomUUID();
        WebApplicationContextRunner webApplicationContextRunner = contextRunner
                .withPropertyValues(
                        CORE_BASE_URL_PROPERTY,
                        "application.http.serviceclient.core.username=gateway",
                        "application.http.serviceclient.core.password=gateway-secret")
                .withUserConfiguration(ResourceServerConfiguration.class);

        // when
        webApplicationContextRunner.run(context -> {
            mockRestServiceServer.expect(requestTo("http://core.test/internal/api/v1/users/" + id))
                    .andExpect(method(HttpMethod.GET))
                    .andExpect(
                            header(
                                    HttpHeaders.AUTHORIZATION,
                                    "Basic " + HttpHeaders.encodeBasicAuth("gateway", "gateway-secret", null)))
                    .andRespond(
                            withSuccess(
                                    "{\"id\":\"" + id + "\",\"authorities\":[\"ROLE_ADMIN\"]}",
                                    MediaType.APPLICATION_JSON));

            // then
            assertThat(context.getBean(AuthenticationService.class).getUserById(id).getAuthorities())
                    .extracting(GrantedAuthority::getAuthority)
                    .containsExactly("ROLE_ADMIN");
            mockRestServiceServer.verify();
        });
    }

    @Test
    void testThatUnknownUserIsNotAuthenticated() {
        // given
        UUID id = UUID.randomUUID();
        WebApplicationContextRunner webApplicationContextRunner = contextRunner.withPropertyValues(CORE_BASE_URL_PROPERTY)
                .withUserConfiguration(ResourceServerConfiguration.class);

        // when
        webApplicationContextRunner.run(context -> {
            mockRestServiceServer.expect(requestTo("http://core.test/internal/api/v1/users/" + id))
                    .andRespond(withStatus(HttpStatus.NOT_FOUND));
            AuthenticationService authenticationService = context.getBean(AuthenticationService.class);

            // then
            assertThatThrownBy(() -> authenticationService.getUserById(id))
                    .isInstanceOf(AuthenticatedUserNotFoundException.class);
        });
    }

    @Test
    void testThatCoreServiceFailureIsAnAuthenticationServiceFailure() {
        // given
        UUID id = UUID.randomUUID();
        WebApplicationContextRunner webApplicationContextRunner = contextRunner.withPropertyValues(CORE_BASE_URL_PROPERTY)
                .withUserConfiguration(ResourceServerConfiguration.class);

        // when
        webApplicationContextRunner.run(context -> {
            mockRestServiceServer.expect(requestTo("http://core.test/internal/api/v1/users/" + id))
                    .andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));
            AuthenticationService authenticationService = context.getBean(AuthenticationService.class);

            // then
            assertThatThrownBy(() -> authenticationService.getUserById(id)).isInstanceOf(AuthenticationServiceException.class);
        });
    }

    @Configuration(proxyBeanMethods = false)
    static class ResourceServerConfiguration {

        @Bean
        JwtDecoder jwtDecoder() {
            return token -> {
                throw new UnsupportedOperationException();
            };
        }

    }

    @Configuration(proxyBeanMethods = false)
    static class ClientRegistrationConfiguration {

        @Bean
        ClientRegistrationRepository clientRegistrationRepository() {
            return new InMemoryClientRegistrationRepository(
                    ClientRegistration.withRegistrationId("test")
                            .clientId("test")
                            .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
                            .redirectUri("{baseUrl}/login/oauth2/code/{registrationId}")
                            .authorizationUri("http://idp.test/auth")
                            .tokenUri("http://idp.test/token")
                            .build());
        }

    }

}
