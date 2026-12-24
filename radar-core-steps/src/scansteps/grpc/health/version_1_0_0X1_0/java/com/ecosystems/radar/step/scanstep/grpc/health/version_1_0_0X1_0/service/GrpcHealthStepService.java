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

package com.ecosystems.radar.step.scanstep.grpc.health.version_1_0_0X1_0.service;

import com.ecosystems.radar.feature.model.StepExecutionResultData;
import com.ecosystems.radar.feature.exception.TestFailureException;
import com.ecosystems.radar.library.grpc.GrpcAttachments;
import com.ecosystems.radar.library.grpc.GrpcSupport;
import com.ecosystems.radar.step.model.ScanContext;
import com.ecosystems.radar.step.model.ScanStep;
import com.ecosystems.radar.step.model.StepDefinition;
import com.ecosystems.radar.step.repository.TestStepResourcesRepository;
import com.ecosystems.radar.step.scanstep.grpc.health.version_1_0_0X1_0.model.GrpcHealthStepDefinition;
import com.ecosystems.radar.step.scanstep.grpc.health.version_1_0_0X1_0.repository.GrpcHealthStepDefinitionRepository;
import com.ecosystems.radar.step.service.StepDefinitionYamlValuesService;
import io.grpc.ManagedChannel;
import io.grpc.StatusRuntimeException;
import io.grpc.health.v1.HealthCheckRequest;
import io.grpc.health.v1.HealthCheckResponse;
import io.grpc.health.v1.HealthGrpc;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class GrpcHealthStepService implements ScanStep {

    private final TestStepResourcesRepository resources;
    private final GrpcHealthStepDefinitionRepository definitionRepository;
    private final StepDefinitionYamlValuesService values;

    @Override
    public StepExecutionResultData execute(ScanContext context) {
        String target = context.parameters().get("target");
        String service = context.parameters().getOrDefault("service", "");
        String expected = context.parameters().getOrDefault("status", "SERVING");
        if (target == null || target.isBlank()) {
            throw new TestFailureException("gRPC target is required");
        }
        ManagedChannel channel = GrpcSupport.channel(target);
        try {
            HealthCheckResponse response = HealthGrpc.newBlockingStub(channel)
                    .withDeadlineAfter(15, TimeUnit.SECONDS)
                    .check(HealthCheckRequest.newBuilder().setService(service == null ? "" : service).build());
            String actual = response.getStatus().name();
            if (!actual.equalsIgnoreCase(expected)) {
                return StepExecutionResultData.failure("expected gRPC health " + expected + " for service '"
                        + service + "' but was " + actual,
                        GrpcAttachments.state("target", target, "service", service,
                                "expectedStatus", expected, "actualStatus", actual));
            }
            context.headers().put("grpcHealthStatus", actual);
            context.headers().put("grpcTarget", target);
            context.setBody(actual);
        } catch (StatusRuntimeException error) {
            throw new TestFailureException("gRPC health check failed for " + target + ": "
                    + error.getStatus().getCode() + " " + error.getStatus().getDescription(), error);
        } finally {
            channel.shutdownNow();
        }
        return StepExecutionResultData.success();
    }

    @Override
    public StepDefinition getStepDefinition() {
        Map<String, Object> data = definitionRepository.load();
        return new GrpcHealthStepDefinition(
                values.text(data, "name"),
                values.text(data, "type"),
                values.text(data, "group"),
                values.text(data, "description"),
                values.texts(data.get("stepDefinition")),
                values.parameters(data.get("parameters")),
                values.text(data, "package"),
                values.text(data, "version"));
    }
}
