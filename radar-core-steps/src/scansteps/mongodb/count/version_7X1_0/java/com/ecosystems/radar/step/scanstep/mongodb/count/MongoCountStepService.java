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

package com.ecosystems.radar.step.scanstep.mongodb.count;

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
public class MongoCountStepService extends AbstractMongoStep {

    private final MongoStepSupport support;

    public MongoCountStepService(StepDefinitionYamlRepository repository,
                                 StepDefinitionYamlValuesService values,
                                 MongoStepSupport support) {
        super(repository, values, "mongodb/count/version_7X1_0");
        this.support = support;
    }

    @Override
    public StepExecutionResultData execute(ScanContext context) {
        String collection = support.require(context, "collection");
        String connection = support.require(context, "connection");
        String expectedText = support.require(context, "count");
        var filter = support.json(support.require(context, "filter"));
        int expected;
        try {
            expected = Integer.parseInt(expectedText.trim());
        } catch (NumberFormatException error) {
            return StepExecutionResultData.failure("mongodb count must be an integer: " + expectedText,
                    MongoAttachments.state("collection", collection, "filter", filter.toString(), "expectedCount", expectedText));
        }
        try (var mongo = support.connect(connection)) {
            long actual = mongo.database().getCollection(collection).countDocuments(filter);
            if (actual != expected) {
                return StepExecutionResultData.failure("mongodb collection " + collection + " expected "
                        + expected + " documents but found " + actual,
                        MongoAttachments.state("collection", collection, "filter", filter.toString(),
                                "expectedCount", expected, "actualCount", actual));
            }
        } catch (TestFailureException error) {
            throw error;
        } catch (RuntimeException error) {
            throw new TestFailureException("mongodb count in " + collection + " failed: " + error.getMessage(), error);
        }
        return StepExecutionResultData.success();
    }
}
