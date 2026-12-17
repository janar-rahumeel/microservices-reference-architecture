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
package ee.geckosolutions.mra.token.adapter.out.api.config;

import ee.geckosolutions.mra.common.platform.http.ServiceClientGroups;
import ee.geckosolutions.mra.token.adapter.out.api.KeycloakOAuth2ErrorV1Exception;
import ee.geckosolutions.mra.token.adapter.out.api.KeycloakV1Client;
import ee.geckosolutions.mra.token.adapter.out.api.dto.OAuth2ErrorV1;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatusCode;
import org.springframework.web.client.support.RestClientHttpServiceGroupConfigurer;
import org.springframework.web.service.registry.ImportHttpServices;
import tools.jackson.databind.ObjectMapper;

@Configuration(proxyBeanMethods = false)
@ImportHttpServices(group = ServiceClientGroups.KEYCLOAK, types = KeycloakV1Client.class)
public class KeycloakRestClientConfiguration {

    @Bean
    RestClientHttpServiceGroupConfigurer keycloakRestClientHttpServiceGroupConfigurer(ObjectMapper objectMapper) {
        return groups -> groups.filterByName(ServiceClientGroups.KEYCLOAK)
                .forEachClient(
                        (ignoredGroup, restClientBuilder) -> restClientBuilder
                                .defaultStatusHandler(HttpStatusCode::isError, (ignoredHttpRequest, clientHttpResponse) -> {
                                    OAuth2ErrorV1 oAuth2ErrorV1 = objectMapper
                                            .readValue(clientHttpResponse.getBody(), OAuth2ErrorV1.class);
                                    throw new KeycloakOAuth2ErrorV1Exception(clientHttpResponse.getStatusCode(), oAuth2ErrorV1);
                                }));
    }

}
