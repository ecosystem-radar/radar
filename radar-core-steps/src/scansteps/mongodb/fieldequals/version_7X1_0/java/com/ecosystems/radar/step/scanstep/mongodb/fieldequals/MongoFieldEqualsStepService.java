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

package com.ecosystems.radar.step.scanstep.mongodb.fieldequals;

import com.ecosystems.radar.feature.model.StepExecutionResultData;
import com.ecosystems.radar.library.mongodb.MongoAttachments;
import com.ecosystems.radar.library.mongodb.MongoStepSupport;
import com.ecosystems.radar.feature.exception.TestFailureException;
import com.ecosystems.radar.step.model.ScanContext;
import com.ecosystems.radar.step.repository.StepDefinitionYamlRepository;
import com.ecosystems.radar.step.scanstep.mongodb.model.AbstractMongoStep;
import com.ecosystems.radar.step.service.StepDefinitionYamlValuesService;
import org.bson.Document;
import org.springframework.stereotype.Service;

@Service
public class MongoFieldEqualsStepService extends AbstractMongoStep {

    private final MongoStepSupport support;

    public MongoFieldEqualsStepService(StepDefinitionYamlRepository repository,
                                       StepDefinitionYamlValuesService values,
                                       MongoStepSupport support) {
        super(repository, values, "mongodb/fieldequals/version_7X1_0");
        this.support = support;
    }

    @Override
    public StepExecutionResultData execute(ScanContext context) {
        String collection = support.require(context, "collection");
        String connection = support.require(context, "connection");
        String field = support.require(context, "field");
        String expected = support.require(context, "value");
        var filter = support.json(support.require(context, "filter"));
        try (var mongo = support.connect(connection)) {
            Document document = mongo.database().getCollection(collection).find(filter).first();
            if (document == null) {
                return StepExecutionResultData.failure("mongodb collection " + collection
                        + " has no document matching the filter",
                        MongoAttachments.state("collection", collection, "filter", filter.toString(),
                                "field", field, "expected", expected));
            }
            Object actual = document.get(field);
            String text = actual == null ? null : String.valueOf(actual);
            if (!expected.equals(text)) {
                return StepExecutionResultData.failure("mongodb field " + field + " expected '"
                        + expected + "' but was '" + text + "'",
                        MongoAttachments.state("collection", collection, "filter", filter.toString(),
                                "field", field, "expected", expected, "actual", text,
                                "document", document.toJson()));
            }
        } catch (TestFailureException error) {
            throw error;
        } catch (RuntimeException error) {
            throw new TestFailureException("mongodb field check failed: " + error.getMessage(), error);
        }
        return StepExecutionResultData.success();
    }
}
