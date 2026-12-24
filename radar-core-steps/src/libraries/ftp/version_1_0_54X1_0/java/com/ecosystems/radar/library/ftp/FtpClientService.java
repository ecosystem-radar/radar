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

package com.ecosystems.radar.library.ftp;

import com.ecosystems.radar.feature.exception.TestFailureException;
import com.ecosystems.radar.feature.model.StepExecutionResultData;
import com.ecosystems.radar.step.model.ScanContext;
import com.ecosystems.radar.step.repository.TestStepResourcesRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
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
import org.apache.commons.net.ftp.FTP;
import org.apache.commons.net.ftp.FTPClient;
import org.apache.commons.net.ftp.FTPFile;
import org.apache.commons.net.ftp.FTPReply;
import org.springframework.stereotype.Service;

/** FTP file operations shared by the ftp steps. */
@Service
@RequiredArgsConstructor
public class FtpClientService {

    private static final String DEFAULT_ANONYMOUS_PASSWORD = "radar@example.test";
    private static final Duration DEFAULT_WAIT = Duration.ofMinutes(3);
    private static final Duration POLL_INTERVAL = Duration.ofMillis(250);
    private static final Pattern DURATION = Pattern.compile("^(\\d+)\\s*(ms|s|m|h)?$", Pattern.CASE_INSENSITIVE);

    private final TestStepResourcesRepository resources;
    private final ObjectMapper mapper;

    public void putFile(ScanContext context, String resource, String remote, String connection) {
        FtpConnection config = connection(connection);
        String target = remoteFile(remote);
        byte[] content = readResource(resource);
        FTPClient client = connect(config);
        try {
            ensureDirectories(client, target);
            store(client, target, content);
        } finally {
            close(client);
        }
    }

    public StepExecutionResultData updateFile(ScanContext context, String resource, String remote, String connection) {
        FtpConnection config = connection(connection);
        String target = remoteFile(remote);
        byte[] content = readResource(resource);
        FTPClient client = connect(config);
        try {
            if (client.getSize(target) == null) {
                return StepExecutionResultData.failure("FTP file does not exist: " + target,
                        FtpAttachments.state("remote", target));
            }
            store(client, target, content);
            return StepExecutionResultData.success();
        } catch (IOException error) {
            throw failure("cannot update FTP file " + target, error);
        } finally {
            close(client);
        }
    }

    public StepExecutionResultData readFile(ScanContext context, String remote, String connection) {
        FtpConnection config = connection(connection);
        String target = remoteFile(remote);
        FTPClient client = connect(config);
        try {
            if (client.getSize(target) == null) {
                return StepExecutionResultData.failure("FTP file does not exist: " + target,
                        FtpAttachments.state("remote", target));
            }
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            if (!client.retrieveFile(target, output)) {
                throw failure("cannot read FTP file " + target, client);
            }
            context.setBody(output.toString(StandardCharsets.UTF_8));
            return StepExecutionResultData.success();
        } catch (IOException error) {
            throw failure("cannot read FTP file " + target, error);
        } finally {
            close(client);
        }
    }

    public StepExecutionResultData waitForFile(ScanContext context, String remote, String connection, String seconds) {
        FtpConnection config = connection(connection);
        String target = remoteFile(remote);
        Duration timeout = seconds == null || seconds.isBlank() ? DEFAULT_WAIT : duration(seconds);
        if (timeout == null) {
            return StepExecutionResultData.failure("invalid FTP wait duration: " + seconds,
                    FtpAttachments.state("remote", target, "seconds", seconds));
        }
        long deadline = System.nanoTime() + timeout.toNanos();
        FTPClient client = connect(config);
        try {
            while (true) {
                if (client.getSize(target) != null) {
                    return StepExecutionResultData.success();
                }
                long remaining = deadline - System.nanoTime();
                if (remaining <= 0) {
                    return StepExecutionResultData.failure("timed out after " + timeoutText(timeout)
                            + " waiting for FTP file " + target,
                            FtpAttachments.state("remote", target, "seconds", seconds));
                }
                sleep(Math.min(POLL_INTERVAL.toMillis(),
                        Math.max(1, TimeUnit.NANOSECONDS.toMillis(remaining))));
            }
        } catch (IOException error) {
            throw failure("cannot check FTP file " + target, error);
        } finally {
            close(client);
        }
    }

    public StepExecutionResultData listFiles(ScanContext context, String path, String connection) {
        FtpConnection config = connection(connection);
        String directory = remoteDirectory(path);
        FTPClient client = connect(config);
        try {
            if (!client.changeWorkingDirectory(directory)) {
                return StepExecutionResultData.failure("FTP directory does not exist: " + directory,
                        FtpAttachments.state("path", directory));
            }
            FTPFile[] entries = client.listFiles();
            if (entries == null) {
                throw failure("cannot list FTP directory " + directory, client);
            }
            List<String> names = new ArrayList<>();
            for (FTPFile entry : entries) {
                String name = entry.getName();
                if (name == null || name.isBlank() || ".".equals(name) || "..".equals(name)
                        || !entry.isFile()) {
                    continue;
                }
                names.add(name);
            }
            names.sort(String::compareTo);
            context.setBody(mapper.valueToTree(names));
            return StepExecutionResultData.success();
        } catch (IOException error) {
            throw failure("cannot list FTP directory " + directory, error);
        } finally {
            close(client);
        }
    }

    private FtpConnection connection(String path) {
        Map<String, Object> data = resources.variables(path);
        String host = text(data.get("host"));
        if (host == null || host.isBlank()) {
            throw new TestFailureException("FTP connection requires host: " + path);
        }
        int port = integer(data.get("port"), 21);
        if (port < 1 || port > 65535) {
            throw new TestFailureException("invalid FTP port in " + path + ": " + port);
        }
        String username = text(data.get("username"));
        String password = text(data.get("password"));
        boolean hasAnonymous = data.containsKey("anonymous");
        boolean anonymous = flag(data.get("anonymous"), false);
        if (hasAnonymous && !anonymous && (username == null || username.isBlank())) {
            throw new TestFailureException("FTP connection requires username when anonymous is false: " + path);
        }
        if (anonymous || username == null || username.isBlank()) {
            username = "anonymous";
            password = password == null || password.isBlank() ? DEFAULT_ANONYMOUS_PASSWORD : password;
        } else if (password == null || password.isBlank()) {
            throw new TestFailureException("FTP connection requires password for username: " + path);
        }
        int timeoutSeconds = integer(data.get("timeoutSeconds"), 10);
        if (timeoutSeconds < 1) {
            throw new TestFailureException("FTP timeoutSeconds must be positive: " + path);
        }
        return new FtpConnection(host.trim(), port, username, password,
                flag(data.get("passive"), true), timeoutSeconds);
    }

    private static FTPClient connect(FtpConnection config) {
        FTPClient client = new FTPClient();
        try {
            client.setControlEncoding("UTF-8");
            client.setConnectTimeout(config.timeoutSeconds * 1000);
            client.connect(config.host, config.port);
            if (!FTPReply.isPositiveCompletion(client.getReplyCode())) {
                throw failure("FTP server refused connection " + config.host + ":" + config.port, client);
            }
            if (!client.login(config.username, config.password)) {
                throw failure("FTP login failed for user '" + config.username + "' at " + config.host, client);
            }
            client.setDataTimeout(Duration.ofSeconds(config.timeoutSeconds));
            if (!client.setFileType(FTP.BINARY_FILE_TYPE)) {
                throw failure("FTP server rejected binary file mode", client);
            }
            if (config.passive) {
                client.enterLocalPassiveMode();
            } else {
                client.enterLocalActiveMode();
            }
            return client;
        } catch (IOException error) {
            close(client);
            throw failure("cannot connect to FTP server " + config.host + ":" + config.port, error);
        } catch (TestFailureException error) {
            close(client);
            throw error;
        }
    }

    private static void store(FTPClient client, String target, byte[] content) {
        try (InputStream input = new ByteArrayInputStream(content)) {
            if (!client.storeFile(target, input)) {
                throw failure("cannot store FTP file " + target, client);
            }
        } catch (IOException error) {
            throw failure("cannot store FTP file " + target, error);
        }
    }

    private static void ensureDirectories(FTPClient client, String target) {
        String[] parts = target.substring(1).split("/");
        if (parts.length < 2) {
            return;
        }
        StringBuilder directory = new StringBuilder();
        try {
            for (int i = 0; i < parts.length - 1; i++) {
                directory.append('/').append(parts[i]);
                client.makeDirectory(directory.toString());
            }
        } catch (IOException error) {
            throw failure("cannot create FTP directory for " + target, error);
        }
    }

    private byte[] readResource(String resource) {
        return resources.readFile(resource).getBytes(StandardCharsets.UTF_8);
    }

    private static void close(FTPClient client) {
        if (client.isConnected()) {
            try {
                client.logout();
            } catch (IOException ignored) {
                // best effort
            }
            try {
                client.disconnect();
            } catch (IOException ignored) {
                // best effort
            }
        }
    }

    private static String remoteFile(String value) {
        String input = value == null ? "" : value.replace('\\', '/').trim();
        if (input.isEmpty()) {
            throw new TestFailureException("FTP remote path is required");
        }
        Deque<String> parts = new ArrayDeque<>();
        for (String part : input.split("/")) {
            if (part.isEmpty() || ".".equals(part)) {
                continue;
            }
            if ("..".equals(part)) {
                throw new TestFailureException("FTP remote path cannot contain '..': " + value);
            }
            if (part.chars().anyMatch(ch -> ch < 32 || ch == 127)) {
                throw new TestFailureException("FTP remote path contains a control character");
            }
            parts.add(part);
        }
        if (parts.isEmpty()) {
            throw new TestFailureException("FTP remote path is blank: " + value);
        }
        return "/" + String.join("/", parts);
    }

    private static String remoteDirectory(String value) {
        if (value == null || value.isBlank() || "/".equals(value.trim())) {
            return "/";
        }
        return remoteFile(value);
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
            throw new TestFailureException("invalid FTP connection value: " + value, error);
        }
    }

    private static boolean flag(Object value, boolean fallback) {
        if (value == null) {
            return fallback;
        }
        if (value instanceof Boolean bool) {
            return bool;
        }
        String text = String.valueOf(value).trim();
        if ("true".equalsIgnoreCase(text)) {
            return true;
        }
        if ("false".equalsIgnoreCase(text)) {
            return false;
        }
        return fallback;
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
            throw new TestFailureException("interrupted while waiting for FTP file", error);
        }
    }

    private static TestFailureException failure(String message, IOException error) {
        return new TestFailureException(message + ": " + error.getMessage(), error);
    }

    private static TestFailureException failure(String message, FTPClient client) {
        String reply = client.getReplyString();
        return new TestFailureException(message + (reply == null || reply.isBlank() ? "" : ": " + reply.trim()));
    }

    private static final class FtpConnection {
        private final String host;
        private final int port;
        private final String username;
        private final String password;
        private final boolean passive;
        private final int timeoutSeconds;

        private FtpConnection(String host, int port, String username, String password,
                              boolean passive, int timeoutSeconds) {
            this.host = host;
            this.port = port;
            this.username = username;
            this.password = password;
            this.passive = passive;
            this.timeoutSeconds = timeoutSeconds;
        }
    }
}
