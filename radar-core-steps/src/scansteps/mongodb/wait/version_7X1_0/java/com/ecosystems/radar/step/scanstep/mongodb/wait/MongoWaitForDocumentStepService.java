/*
 * Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.ecosystems.radar.step.scanstep.mongodb.wait;

import com.ecosystems.radar.feature.model.StepExecutionResultData;
import com.ecosystems.radar.library.mongodb.MongoAttachments;
import com.ecosystems.radar.library.mongodb.MongoStepSupport;
import com.ecosystems.radar.feature.exception.TestFailureException;
import com.ecosystems.radar.step.model.ScanContext;
import com.ecosystems.radar.step.repository.StepDefinitionYamlRepository;
import com.ecosystems.radar.step.scanstep.mongodb.model.AbstractMongoStep;
import com.ecosystems.radar.step.service.StepDefinitionYamlValuesService;
import org.springframework.stereotype.Service;

@Service
public class MongoWaitForDocumentStepService extends AbstractMongoStep {

    private final MongoStepSupport support;

    public MongoWaitForDocumentStepService(StepDefinitionYamlRepository repository,
                                           StepDefinitionYamlValuesService values,
                                           MongoStepSupport support) {
        super(repository, values, "mongodb/wait/version_7X1_0");
        this.support = support;
    }

    @Override
    public StepExecutionResultData execute(ScanContext context) {
        String collection = support.require(context, "collection");
        String connection = support.require(context, "connection");
        String secondsText = support.require(context, "seconds");
        var filter = support.json(support.require(context, "filter"));
        int seconds;
        try {
            seconds = Integer.parseInt(secondsText.trim());
        } catch (NumberFormatException error) {
            return StepExecutionResultData.failure("mongodb wait seconds must be an integer: " + secondsText,
                    MongoAttachments.state("collection", collection, "filter", filter.toString(), "seconds", secondsText));
        }
        long deadline = System.currentTimeMillis() + seconds * 1000L;
        try (var mongo = support.connect(connection)) {
            while (System.currentTimeMillis() <= deadline) {
                if (mongo.database().getCollection(collection).find(filter).first() != null) {
                    return StepExecutionResultData.success();
                }
                try {
                    Thread.sleep(250);
                } catch (InterruptedException error) {
                    Thread.currentThread().interrupt();
                    throw new TestFailureException("interrupted while waiting for mongodb", error);
                }
            }
            return StepExecutionResultData.failure("timed out waiting for mongodb document in " + collection,
                    MongoAttachments.state("collection", collection, "filter", filter.toString(), "seconds", secondsText));
        } catch (TestFailureException error) {
            throw error;
        } catch (RuntimeException error) {
            throw new TestFailureException("mongodb wait failed: " + error.getMessage(), error);
        }
    }
}
