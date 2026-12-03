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
package ee.geckosolutions.mra.common.platform.feature.client;

import org.togglz.core.repository.FeatureState;
import org.togglz.core.repository.StateRepository;
import org.togglz.core.repository.cache.CachingStateRepository;

public class RemoteStateRepository extends CachingStateRepository {

    public RemoteStateRepository(StateRepository delegate) {
        super(delegate, 0);
    }

    @Override
    public void setFeatureState(FeatureState featureState) {
        throw new UnsupportedOperationException("Remote feature states are read-only");
    }

    boolean update(FeatureState featureState) {
        FeatureState currentFeatureState = getFeatureState(featureState.getFeature());

        if (featureState.equals(currentFeatureState)) {
            return false;
        }

        super.setFeatureState(featureState);
        return true;
    }

}
