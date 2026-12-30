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
package ee.geckosolutions.mra.common.platform.feature.autoconfigure;

import java.time.Clock;
import java.time.Duration;
import javax.sql.DataSource;

import ee.geckosolutions.mra.common.platform.feature.FeatureProperties;
import ee.geckosolutions.mra.common.platform.feature.SecurityContextUserProvider;
import ee.geckosolutions.mra.common.platform.feature.client.FeatureFlagStateSynchronizer;
import ee.geckosolutions.mra.common.platform.feature.client.FeatureServerClient;
import ee.geckosolutions.mra.common.platform.feature.client.InternalFeatureFlagV1Client;
import ee.geckosolutions.mra.common.platform.feature.client.RemoteStateRepository;
import ee.geckosolutions.mra.common.platform.http.ServiceClientGroups;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;
import org.springframework.util.backoff.BackOff;
import org.springframework.util.backoff.ExponentialBackOff;
import org.springframework.web.client.RestClient;
import org.springframework.web.service.registry.ImportHttpServices;
import org.togglz.core.manager.FeatureManager;
import org.togglz.core.repository.jdbc.JDBCStateRepository;
import org.togglz.core.repository.mem.InMemoryStateRepository;
import org.togglz.core.spi.FeatureProvider;
import org.togglz.core.user.NoOpUserProvider;
import org.togglz.core.user.UserProvider;
import org.togglz.spring.boot.actuate.autoconfigure.TogglzProperties;

@AutoConfiguration(
        beforeName = {
                "org.togglz.spring.boot.actuate.autoconfigure.TogglzAutoConfiguration",
                "org.springframework.boot.restclient.autoconfigure.service.HttpServiceClientAutoConfiguration" })
@ConditionalOnClass({ FeatureManager.class, TogglzProperties.class })
@EnableConfigurationProperties(FeatureProperties.class)
public class FeatureAutoConfiguration {

    @Configuration(proxyBeanMethods = false)
    static class TogglzConfiguration {

        @Bean
        @ConditionalOnMissingBean
        UserProvider noOpUserProvider() {
            return new NoOpUserProvider();
        }

        @Configuration(proxyBeanMethods = false)
        @ConditionalOnClass(name = "org.springframework.security.core.context.SecurityContextHolder")
        static class SecurityConfiguration {

            @Bean
            UserProvider securityContextUserProvider() {
                return new SecurityContextUserProvider();
            }

        }

    }

    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass(RestClient.class)
    @ImportHttpServices(group = ServiceClientGroups.FEATURE, types = InternalFeatureFlagV1Client.class)
    @ConditionalOnProperty(prefix = "application.feature.client", name = "enabled", havingValue = "true", matchIfMissing = true)
    static class ClientConfiguration {

        private static final Duration INITIAL_RETRY_BACKOFF = Duration.ofSeconds(1);
        private static final double RETRY_BACKOFF_MULTIPLIER = 2;
        private static final double RETRY_BACKOFF_JITTER = 0.1;

        @Bean
        FeatureServerClient featureServerClient(InternalFeatureFlagV1Client internalFeatureFlagV1Client) {
            return new FeatureServerClient(internalFeatureFlagV1Client);
        }

        @Bean
        FeatureFlagStateSynchronizer featureFlagStateSynchronizer(
                FeatureServerClient featureServerClient,
                RemoteStateRepository remoteStateRepository,
                FeatureProvider featureProvider,
                FeatureProperties featureProperties,
                Environment environment) {
            FeatureProperties.Client.Synchronizer synchronizer = featureProperties.getClient().getSynchronizer();

            return new FeatureFlagStateSynchronizer(
                    featureServerClient,
                    remoteStateRepository,
                    featureProvider,
                    environment.getRequiredProperty("spring.application.name"),
                    synchronizer,
                    featureFlagSyncTaskScheduler(),
                    retryBackOff(synchronizer.getMaxRetryBackoff()));
        }

        private static ThreadPoolTaskScheduler featureFlagSyncTaskScheduler() {
            ThreadPoolTaskScheduler taskScheduler = new ThreadPoolTaskScheduler();
            taskScheduler.setThreadNamePrefix("feature-flag-sync-");
            taskScheduler.setDaemon(true);
            taskScheduler.setClock(Clock.systemUTC());
            return taskScheduler;
        }

        private static BackOff retryBackOff(Duration maxRetryBackoff) {
            long maxIntervalMillis = maxRetryBackoff.toMillis();
            long initialIntervalMillis = Math.min(INITIAL_RETRY_BACKOFF.toMillis(), maxIntervalMillis);

            ExponentialBackOff backOff = new ExponentialBackOff(initialIntervalMillis, RETRY_BACKOFF_MULTIPLIER);
            backOff.setMaxInterval(maxIntervalMillis);
            backOff.setJitter((long) (initialIntervalMillis * RETRY_BACKOFF_JITTER));
            return backOff;
        }

        @Configuration(proxyBeanMethods = false)
        @ConditionalOnProperty(
                prefix = "application.feature.client",
                name = "store",
                havingValue = "memory",
                matchIfMissing = true)
        static class MemoryStoreConfiguration {

            @Bean
            RemoteStateRepository remoteStateRepository() {
                return new RemoteStateRepository(new InMemoryStateRepository());
            }

        }

        @Configuration(proxyBeanMethods = false)
        @ConditionalOnProperty(prefix = "application.feature.client", name = "store", havingValue = "jdbc")
        static class JdbcStoreConfiguration {

            @Bean
            RemoteStateRepository remoteStateRepository(DataSource dataSource) {
                return new RemoteStateRepository(JDBCStateRepository.newBuilder(dataSource).createTable(false).build());
            }

        }

    }

}
