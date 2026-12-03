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
package ee.geckosolutions.mra.feature.test;

import ee.geckosolutions.mra.common.context.access.autoconfigure.UserServiceRestClientBuilder;
import ee.geckosolutions.mra.common.test.TestContainers;
import ee.geckosolutions.mra.feature.config.OAuth2ClientConfiguration;

import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestTemplate;
import org.testcontainers.postgresql.PostgreSQLContainer;

@TestConfiguration(proxyBeanMethods = false)
public class IntegrationTestConfiguration {

    public static final String CORE_SERVICE_MOCK_REST_SERVICE_SERVER_BEAN_NAME = "coreServiceMockRestServiceServer";
    public static final String IDENTITY_PROVIDER_MOCK_REST_SERVICE_SERVER_BEAN_NAME = "identityProviderMockRestServiceServer";

    @Bean
    @ServiceConnection
    PostgreSQLContainer postgreSqlContainer() {
        return new PostgreSQLContainer(TestContainers.POSTGRESQL_DOCKER_IMAGE_NAME);
    }

    @Bean
    static BeanPostProcessor mockRestServiceServerBinder(ConfigurableListableBeanFactory configurableListableBeanFactory) {
        return new BeanPostProcessor() {

            @Override
            public Object postProcessAfterInitialization(Object bean, String name) {
                if (bean instanceof RestTemplate restTemplate
                        && OAuth2ClientConfiguration.IDENTITY_PROVIDER_REST_TEMPLATE_BEAN_NAME.equals(name)) {
                    configurableListableBeanFactory.registerSingleton(
                            IDENTITY_PROVIDER_MOCK_REST_SERVICE_SERVER_BEAN_NAME,
                            MockRestServiceServer.bindTo(restTemplate).ignoreExpectOrder(true).build());
                } else if (bean instanceof RestClient.Builder restClientBuilder
                        && configurableListableBeanFactory.containsBeanDefinition(name)
                        && configurableListableBeanFactory
                                .findAnnotationOnBean(name, UserServiceRestClientBuilder.class) != null
                        && !configurableListableBeanFactory
                                .containsSingleton(CORE_SERVICE_MOCK_REST_SERVICE_SERVER_BEAN_NAME)) {
                    configurableListableBeanFactory.registerSingleton(
                            CORE_SERVICE_MOCK_REST_SERVICE_SERVER_BEAN_NAME,
                            MockRestServiceServer.bindTo(restClientBuilder).ignoreExpectOrder(true).build());
                }

                return bean;
            }

        };
    }

}
