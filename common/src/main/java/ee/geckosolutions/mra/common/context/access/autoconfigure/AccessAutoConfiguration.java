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

import ee.geckosolutions.mra.common.context.access.adapter.in.security.AccessOAuth2UserService;
import ee.geckosolutions.mra.common.context.access.adapter.out.api.InternalUserV1Client;
import ee.geckosolutions.mra.common.context.access.adapter.out.api.RestUserDirectory;
import ee.geckosolutions.mra.common.context.access.application.AuthenticationService;
import ee.geckosolutions.mra.common.context.access.application.port.UserDirectory;
import ee.geckosolutions.mra.common.platform.http.ServiceClientGroups;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.AnyNestedCondition;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Conditional;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatusCode;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserRequest;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserService;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.web.client.support.RestClientHttpServiceGroupConfigurer;
import org.springframework.web.service.registry.ImportHttpServices;

@Conditional(AccessAutoConfiguration.OnUserAuthenticationCondition.class)
@AutoConfiguration(
        afterName = {
                "org.springframework.boot.security.oauth2.server.resource.autoconfigure.OAuth2ResourceServerAutoConfiguration",
                "org.springframework.boot.security.oauth2.client.autoconfigure.OAuth2ClientAutoConfiguration" },
        beforeName = {
                "org.springframework.boot.cache.autoconfigure.CacheAutoConfiguration",
                "org.springframework.boot.restclient.autoconfigure.service.HttpServiceClientAutoConfiguration" })
@ImportHttpServices(group = ServiceClientGroups.CORE, types = InternalUserV1Client.class)
@ConditionalOnProperty("spring.http.serviceclient." + ServiceClientGroups.CORE + ".base-url")
public class AccessAutoConfiguration {

    @Bean
    RestClientHttpServiceGroupConfigurer accessRestClientHttpServiceGroupConfigurer() {
        return groups -> groups.filterByName(ServiceClientGroups.CORE)
                .forEachClient(
                        (ignoredGroup, restClientBuilder) -> restClientBuilder.defaultStatusHandler(
                                HttpStatusCode::isError,
                                (ignoredHttpRequest, ignoredClientHttpResponse) -> {
                                }));
    }

    @Bean
    UserDirectory userDirectory(InternalUserV1Client internalUserV1Client) {
        return new RestUserDirectory(internalUserV1Client);
    }

    @Bean
    AuthenticationService authenticationService(UserDirectory userDirectory) {
        return new AuthenticationService(userDirectory);
    }

    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass(name = "org.springframework.security.oauth2.client.oidc.userinfo.OidcUserService")
    @ConditionalOnBean(type = "org.springframework.security.oauth2.client.registration.ClientRegistrationRepository")
    static class OAuth2LoginConfiguration {

        @Bean
        OAuth2UserService<OidcUserRequest, OidcUser> accessOAuth2UserService(AuthenticationService authenticationService) {
            return new AccessOAuth2UserService(authenticationService);
        }

    }

    @EnableCaching
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass(name = "org.springframework.boot.cache.autoconfigure.CacheAutoConfiguration")
    static class CachingConfiguration {
    }

    static class OnUserAuthenticationCondition extends AnyNestedCondition {

        OnUserAuthenticationCondition() {
            super(ConfigurationPhase.REGISTER_BEAN);
        }

        @ConditionalOnBean(type = "org.springframework.security.oauth2.jwt.JwtDecoder")
        static class OnJwtDecoder {
        }

        @ConditionalOnBean(type = "org.springframework.security.oauth2.client.registration.ClientRegistrationRepository")
        static class OnClientRegistrationRepository {
        }

    }

}
