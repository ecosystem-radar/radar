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

package com.ecosystems.radar.library.s3;

import com.ecosystems.radar.feature.exception.TestFailureException;
import com.ecosystems.radar.feature.model.StepExecutionResultData;
import com.ecosystems.radar.step.model.ScanContext;
import com.ecosystems.radar.step.repository.TestStepResourcesRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.ResponseInputStream;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.http.urlconnection.UrlConnectionHttpClient;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import software.amazon.awssdk.services.s3.model.HeadObjectRequest;
import software.amazon.awssdk.services.s3.model.ListObjectsV2Request;
import software.amazon.awssdk.services.s3.model.ListObjectsV2Response;
import software.amazon.awssdk.services.s3.model.NoSuchBucketException;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.S3Exception;
import software.amazon.awssdk.services.s3.model.S3Object;
import software.amazon.awssdk.core.exception.SdkException;
import org.springframework.stereotype.Service;

/** S3 object operations shared by the s3 steps. */
@Service
@RequiredArgsConstructor
public class S3ClientService {

    private static final Duration DEFAULT_WAIT = Duration.ofMinutes(3);
    private static final Duration POLL_INTERVAL = Duration.ofMillis(250);
    private static final Pattern DURATION = Pattern.compile("^(\\d+)\\s*(ms|s|m|h)?$", Pattern.CASE_INSENSITIVE);

    private final TestStepResourcesRepository resources;
    private final ObjectMapper mapper;

    public void putObject(ScanContext context, String resource, String bucket, String key, String connection) {
        String target = key(key);
        byte[] content = readResource(resource);
        try (S3Client client = client(connection)) {
            store(client, bucket(bucket), target, content);
        } catch (SdkException error) {
            throw failure("cannot put S3 object " + bucket + "/" + target, error);
        }
    }

    public StepExecutionResultData updateObject(ScanContext context, String resource, String bucket, String key, String connection) {
        String target = key(key);
        String bucketName = bucket(bucket);
        byte[] content = readResource(resource);
        try (S3Client client = client(connection)) {
            if (!exists(client, bucketName, target)) {
                return StepExecutionResultData.failure("S3 object does not exist: " + bucketName + "/" + target,
                        S3Attachments.state("bucket", bucketName, "key", target));
            }
            store(client, bucketName, target, content);
            return StepExecutionResultData.success();
        } catch (SdkException error) {
            throw failure("cannot update S3 object " + bucketName + "/" + target, error);
        }
    }

    public StepExecutionResultData readObject(ScanContext context, String bucket, String key, String connection) {
        String target = key(key);
        String bucketName = bucket(bucket);
        try (S3Client client = client(connection)) {
            if (!exists(client, bucketName, target)) {
                return StepExecutionResultData.failure("S3 object does not exist: " + bucketName + "/" + target,
                        S3Attachments.state("bucket", bucketName, "key", target));
            }
            try (ResponseInputStream<GetObjectResponse> response = client.getObject(
                    GetObjectRequest.builder().bucket(bucketName).key(target).build())) {
                context.setBody(new String(response.readAllBytes(), StandardCharsets.UTF_8));
                context.headers().put("s3Bucket", bucketName);
                context.headers().put("s3Key", target);
                return StepExecutionResultData.success();
            }
        } catch (IOException error) {
            throw failure("cannot read S3 object " + bucketName + "/" + target, error);
        } catch (SdkException error) {
            throw failure("cannot read S3 object " + bucketName + "/" + target, error);
        }
    }

    public StepExecutionResultData listObjects(ScanContext context, String bucket, String prefix, String connection) {
        String bucketName = bucket(bucket);
        String objectPrefix = prefix(prefix);
        List<String> keys = new ArrayList<>();
        try (S3Client client = client(connection)) {
            String continuationToken = null;
            do {
                ListObjectsV2Request.Builder request = ListObjectsV2Request.builder().bucket(bucketName);
                if (objectPrefix != null) {
                    request.prefix(objectPrefix);
                }
                if (continuationToken != null) {
                    request.continuationToken(continuationToken);
                }
                ListObjectsV2Response response = client.listObjectsV2(request.build());
                for (S3Object object : response.contents()) {
                    keys.add(object.key());
                }
                continuationToken = Boolean.TRUE.equals(response.isTruncated())
                        ? response.nextContinuationToken() : null;
            } while (continuationToken != null && !continuationToken.isBlank());
        } catch (NoSuchBucketException error) {
            return StepExecutionResultData.failure("S3 bucket does not exist: " + bucketName,
                    S3Attachments.state("bucket", bucketName, "prefix", objectPrefix));
        } catch (SdkException error) {
            throw failure("cannot list S3 bucket " + bucketName, error);
        }
        keys.sort(String::compareTo);
        context.setBody(mapper.valueToTree(keys));
        return StepExecutionResultData.success();
    }

    public StepExecutionResultData waitForObject(ScanContext context, String bucket, String key, String connection, String seconds) {
        String bucketName = bucket(bucket);
        String target = key(key);
        Duration timeout = seconds == null || seconds.isBlank() ? DEFAULT_WAIT : duration(seconds);
        if (timeout == null) {
            return StepExecutionResultData.failure("invalid S3 wait duration: " + seconds,
                    S3Attachments.state("bucket", bucketName, "key", target, "seconds", seconds));
        }
        long deadline = System.nanoTime() + timeout.toNanos();
        try (S3Client client = client(connection)) {
            while (true) {
                if (exists(client, bucketName, target)) {
                    return StepExecutionResultData.success();
                }
                long remaining = deadline - System.nanoTime();
                if (remaining <= 0) {
                    return StepExecutionResultData.failure("timed out after " + timeoutText(timeout)
                            + " waiting for S3 object " + bucketName + "/" + target,
                            S3Attachments.state("bucket", bucketName, "key", target, "seconds", seconds));
                }
                sleep(Math.min(POLL_INTERVAL.toMillis(),
                        Math.max(1, TimeUnit.NANOSECONDS.toMillis(remaining))));
            }
        } catch (SdkException error) {
            throw failure("cannot check S3 object " + bucketName + "/" + target, error);
        }
    }

    private static boolean exists(S3Client client, String bucket, String key) {
        try {
            client.headObject(HeadObjectRequest.builder().bucket(bucket).key(key).build());
            return true;
        } catch (NoSuchKeyException error) {
            return false;
        } catch (S3Exception error) {
            if (error.statusCode() == 404) {
                return false;
            }
            throw error;
        }
    }

    private static void store(S3Client client, String bucket, String key, byte[] content) {
        client.putObject(PutObjectRequest.builder().bucket(bucket).key(key).build(),
                RequestBody.fromBytes(content));
    }

    private S3Client client(String path) {
        S3Connection config = connection(path);
        return S3Client.builder()
                .endpointOverride(config.endpoint)
                .region(config.region)
                .credentialsProvider(StaticCredentialsProvider.create(
                        AwsBasicCredentials.create(config.accessKey, config.secretKey)))
                .httpClientBuilder(UrlConnectionHttpClient.builder())
                .forcePathStyle(true)
                .overrideConfiguration(builder -> builder.apiCallTimeout(
                        Duration.ofSeconds(config.timeoutSeconds)))
                .build();
    }

    private S3Connection connection(String path) {
        Map<String, Object> data = resources.variables(path);
        String endpointText = text(data.get("endpoint"));
        if (endpointText == null || endpointText.isBlank()) {
            throw new TestFailureException("S3 connection requires endpoint: " + path);
        }
        String endpoint = endpointText.trim();
        if (endpoint.endsWith("/")) {
            endpoint = endpoint.substring(0, endpoint.length() - 1);
        }
        URI uri;
        try {
            uri = URI.create(endpoint);
        } catch (IllegalArgumentException error) {
            throw new TestFailureException("invalid S3 endpoint in " + path + ": " + endpoint, error);
        }
        if (uri.getScheme() == null || !(uri.getScheme().equalsIgnoreCase("http")
                || uri.getScheme().equalsIgnoreCase("https")) || uri.getHost() == null) {
            throw new TestFailureException("invalid S3 endpoint in " + path + ": " + endpoint);
        }
        String accessKey = credential(data.get("accessKey"), "accessKey", path);
        String secretKey = credential(data.get("secretKey"), "secretKey", path);
        String region = text(data.get("region"));
        if (region == null || region.isBlank()) {
            region = "us-east-1";
        }
        int timeoutSeconds = integer(data.get("timeoutSeconds"), 30);
        if (timeoutSeconds < 1) {
            throw new TestFailureException("S3 timeoutSeconds must be positive: " + path);
        }
        return new S3Connection(URI.create(endpoint), Region.of(region.trim()), accessKey, secretKey, timeoutSeconds);
    }

    private static String credential(Object value, String name, String path) {
        String text = text(value);
        if (text == null || text.isBlank()) {
            throw new TestFailureException("S3 connection requires " + name + ": " + path);
        }
        if (text.chars().anyMatch(ch -> ch < 32 || ch == 127)) {
            throw new TestFailureException("S3 connection " + name + " contains a control character: " + path);
        }
        return text;
    }

    private byte[] readResource(String resource) {
        return resources.readFile(resource).getBytes(StandardCharsets.UTF_8);
    }

    private static String bucket(String value) {
        String bucket = value == null ? "" : value.trim();
        if (bucket.isEmpty() || bucket.contains("/") || bucket.chars().anyMatch(ch -> ch < 32 || ch == 127)) {
            throw new TestFailureException("invalid S3 bucket: " + value);
        }
        return bucket;
    }

    private static String key(String value) {
        String input = value == null ? "" : value.replace('\\', '/').trim();
        if (input.isEmpty()) {
            throw new TestFailureException("S3 object key is required");
        }
        Deque<String> parts = new ArrayDeque<>();
        for (String part : input.split("/")) {
            if (part.isEmpty() || ".".equals(part)) {
                continue;
            }
            if ("..".equals(part)) {
                throw new TestFailureException("S3 object key cannot contain '..': " + value);
            }
            if (part.chars().anyMatch(ch -> ch < 32 || ch == 127)) {
                throw new TestFailureException("S3 object key contains a control character");
            }
            parts.add(part);
        }
        if (parts.isEmpty()) {
            throw new TestFailureException("S3 object key is blank: " + value);
        }
        return String.join("/", parts);
    }

    private static String prefix(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String prefix = value.trim();
        while (prefix.startsWith("/")) {
            prefix = prefix.substring(1);
        }
        if (prefix.chars().anyMatch(ch -> ch < 32 || ch == 127)) {
            throw new TestFailureException("S3 object prefix contains a control character");
        }
        return prefix;
    }

    private static Duration duration(String raw) {
        Matcher matcher = DURATION.matcher(raw.trim());
        if (!matcher.matches()) {
            return null;
        }
        long value;
        try {
            value = Long.parseLong(matcher.group(1));
        } catch (NumberFormatException error) {
            return null;
        }
        String unit = matcher.group(2);
        if (unit == null) {
            return Duration.ofSeconds(value);
        }
        return switch (unit.toLowerCase(Locale.ROOT)) {
            case "ms" -> Duration.ofMillis(value);
            case "s" -> Duration.ofSeconds(value);
            case "m" -> Duration.ofMinutes(value);
            case "h" -> Duration.ofHours(value);
            default -> null;
        };
    }

    private static String timeoutText(Duration timeout) {
        long seconds = Math.max(0, timeout.toSeconds());
        if (seconds >= 60 && seconds % 60 == 0) {
            return (seconds / 60) + "m";
        }
        return seconds + "s";
    }

    private static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt();
            throw new TestFailureException("interrupted while waiting for S3 object", error);
        }
    }

    private static String text(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private static int integer(Object value, int fallback) {
        if (value == null) {
            return fallback;
        }
        if (value instanceof Number number) {
            return number.intValue();
        }
        try {
            return Integer.parseInt(String.valueOf(value).trim());
        } catch (NumberFormatException error) {
            throw new TestFailureException("invalid S3 connection value: " + value, error);
        }
    }

    private static TestFailureException failure(String message, SdkException error) {
        String detail = error.getMessage();
        return new TestFailureException(message + (detail == null || detail.isBlank() ? "" : ": " + detail), error);
    }

    private static TestFailureException failure(String message, IOException error) {
        return new TestFailureException(message + ": " + error.getMessage(), error);
    }

    private static final class S3Connection {
        private final URI endpoint;
        private final Region region;
        private final String accessKey;
        private final String secretKey;
        private final int timeoutSeconds;

        private S3Connection(URI endpoint, Region region, String accessKey, String secretKey, int timeoutSeconds) {
            this.endpoint = endpoint;
            this.region = region;
            this.accessKey = accessKey;
            this.secretKey = secretKey;
            this.timeoutSeconds = timeoutSeconds;
        }
    }
}
