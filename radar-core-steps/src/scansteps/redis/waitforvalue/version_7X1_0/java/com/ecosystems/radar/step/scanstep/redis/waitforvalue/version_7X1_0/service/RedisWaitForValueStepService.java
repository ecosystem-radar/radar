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

package com.ecosystems.radar.step.scanstep.redis.waitforvalue.version_7X1_0.service;

import com.ecosystems.radar.feature.model.StepExecutionResultData;
import com.ecosystems.radar.feature.exception.TestFailureException;
import com.ecosystems.radar.step.model.ScanContext;
import com.ecosystems.radar.step.model.ScanStep;
import com.ecosystems.radar.step.model.StepDefinition;
import com.ecosystems.radar.step.scanstep.redis.waitforvalue.version_7X1_0.model.RedisWaitForValueStepDefinition;
import com.ecosystems.radar.step.scanstep.redis.waitforvalue.version_7X1_0.repository.RedisWaitForValueStepDefinitionRepository;
import com.ecosystems.radar.library.redis.RedisAttachments;
import com.ecosystems.radar.library.redis.RedisStepSupport;
import com.ecosystems.radar.step.service.StepDefinitionYamlValuesService;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import redis.clients.jedis.Jedis;

@Service
@RequiredArgsConstructor
public class RedisWaitForValueStepService implements ScanStep {

    private final RedisWaitForValueStepDefinitionRepository definitionRepository;
    private final StepDefinitionYamlValuesService values;
    private final RedisStepSupport support;

    @Override
    public StepDefinition getStepDefinition() {
        Map<String, Object> data = definitionRepository.load();
        return new RedisWaitForValueStepDefinition(
                values.text(data, "name"),
                values.text(data, "type"),
                values.text(data, "group"),
                values.text(data, "description"),
                values.texts(data.get("stepDefinition")),
                values.parameters(data.get("parameters")),
                values.text(data, "package"),
                values.text(data, "version"));
    }

    @Override
    public StepExecutionResultData execute(ScanContext context) {
        String key = support.require(context, "key");
        String expected = support.require(context, "value");
        String secondsText = support.require(context, "seconds");
        int seconds;
        try {
            seconds = Integer.parseInt(secondsText.trim());
        } catch (NumberFormatException error) {
            return StepExecutionResultData.failure("redis wait seconds must be an integer: " + secondsText,
                    RedisAttachments.state("key", key, "expected", expected, "seconds", secondsText));
        }
        String connection = support.require(context, "connection");
        long deadline = System.nanoTime() + seconds * 1_000_000_000L;
        String last = null;
        try (Jedis jedis = support.connect(connection)) {
            while (System.nanoTime() < deadline) {
                last = jedis.get(key);
                if (expected.equals(last)) {
                    return StepExecutionResultData.success();
                }
                sleep();
            }
        } catch (TestFailureException error) {
            throw error;
        } catch (RuntimeException error) {
            throw new TestFailureException("redis wait failed for key " + key + ": " + error.getMessage(), error);
        }
        return StepExecutionResultData.failure(
                "redis key " + key + " did not equal " + expected + " within " + seconds + "s (last value: " + last + ")",
                RedisAttachments.state("key", key, "expected", expected, "seconds", secondsText, "last", last));
    }

    private static void sleep() {
        try {
            Thread.sleep(250);
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt();
            throw new TestFailureException("interrupted while waiting for redis", error);
        }
    }
}
