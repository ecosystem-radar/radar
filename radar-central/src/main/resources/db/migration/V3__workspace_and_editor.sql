-- Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
--
-- Licensed under the Apache License, Version 2.0 (the "License");
-- you may not use this file except in compliance with the License.
-- You may obtain a copy of the License at
--
--     http://www.apache.org/licenses/LICENSE-2.0
--
-- Unless required by applicable law or agreed to in writing, software
-- distributed under the License is distributed on an "AS IS" BASIS,
-- WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
-- See the License for the specific language governing permissions and
-- limitations under the License.

CREATE TABLE user_settings (
    id VARCHAR(36) PRIMARY KEY,
    user_id VARCHAR(36) NOT NULL,
    folding_settings JSONB NOT NULL DEFAULT '{"projectTree":{}}'::jsonb,
    selected_files JSONB NOT NULL DEFAULT '{"projectFiles":{}}'::jsonb,
    branch_pinned BOOLEAN NOT NULL DEFAULT FALSE,
    sidebar_width INTEGER NOT NULL DEFAULT 236,
    plan_panel_height INTEGER NOT NULL DEFAULT 340,
    plan_panel_open BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_user_settings_user UNIQUE (user_id),
    CONSTRAINT fk_user_settings_user
        FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
);

CREATE TABLE editor_theme (
    id VARCHAR(36) PRIMARY KEY,
    name VARCHAR(120) NOT NULL,
    slug VARCHAR(160) NOT NULL,
    appearance VARCHAR(16) NOT NULL,
    schema_version INTEGER NOT NULL,
    definition JSONB NOT NULL,
    builtin BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT uk_editor_theme_slug UNIQUE (slug)
);

CREATE TABLE editor_theme_setting (
    id VARCHAR(36) PRIMARY KEY,
    active_theme_id VARCHAR(36) NOT NULL REFERENCES editor_theme(id)
);

CREATE TABLE editor_language (
    id VARCHAR(32) PRIMARY KEY,
    name VARCHAR(120) NOT NULL,
    extensions VARCHAR(255) NOT NULL,
    tokenizer_key VARCHAR(32) NOT NULL,
    builtin BOOLEAN NOT NULL DEFAULT TRUE
);

INSERT INTO editor_language (id, name, extensions, tokenizer_key, builtin) VALUES
    ('rfl', 'Radar Feature Language', '.rfl', 'rfl', TRUE),
    ('json', 'JSON', '.json', 'json', TRUE),
    ('yaml', 'YAML', '.yaml,.yml', 'yaml', TRUE),
    ('python', 'Python', '.py', 'python', TRUE),
    ('txt', 'Plain text', '.txt', 'plain', TRUE),
    ('javascript', 'JavaScript', '.js,.mjs,.cjs,.jsx', 'javascript', TRUE),
    ('typescript', 'TypeScript', '.ts,.tsx', 'typescript', TRUE),
    ('java', 'Java', '.java', 'java', TRUE),
    ('kotlin', 'Kotlin', '.kt,.kts', 'kotlin', TRUE),
    ('groovy', 'Groovy', '.groovy', 'groovy', TRUE),
    ('csharp', 'C#', '.cs', 'csharp', TRUE),
    ('cpp', 'C / C++', '.c,.h,.cpp,.cc,.cxx,.hpp', 'cpp', TRUE),
    ('go', 'Go', '.go', 'go', TRUE),
    ('rust', 'Rust', '.rs', 'rust', TRUE),
    ('ruby', 'Ruby', '.rb', 'ruby', TRUE),
    ('php', 'PHP', '.php', 'php', TRUE),
    ('sql', 'SQL', '.sql', 'sql', TRUE),
    ('graphql', 'GraphQL', '.graphql,.gql', 'graphql', TRUE),
    ('xml', 'XML', '.xml,.svg,.xhtml,.rss,.atom,.wsdl,.wadl,.fo,.rdf,.owl,.xsl,.xslt,.xsd,.xq,.xquery', 'xml', TRUE),
    ('html', 'HTML', '.html,.htm', 'html', TRUE),
    ('css', 'CSS', '.css', 'css', TRUE),
    ('scss', 'SCSS', '.scss', 'scss', TRUE),
    ('markdown', 'Markdown', '.md,.markdown', 'markdown', TRUE),
    ('shell', 'Shell', '.sh', 'shell', TRUE),
    ('dockerfile', 'Dockerfile', 'Dockerfile', 'dockerfile', TRUE),
    ('toml', 'TOML', '.toml', 'toml', TRUE),
    ('ini', 'INI', '.ini', 'ini', TRUE),
    ('properties', 'Properties', '.properties', 'properties', TRUE),
    ('csv', 'CSV', '.csv', 'csv', TRUE),
    ('tsv', 'TSV', '.tsv', 'tsv', TRUE),
    ('protobuf', 'Protocol Buffers', '.proto', 'protobuf', TRUE),
    ('avro', 'Avro schema', '.avsc', 'avro', TRUE),
    ('thrift', 'Thrift', '.thrift', 'thrift', TRUE),
    ('json5', 'JSON5', '.json5', 'json5', TRUE),
    ('jsonc', 'JSON with comments', '.jsonc', 'jsonc', TRUE),
    ('jsonl', 'JSON Lines', '.jsonl,.ndjson', 'jsonl', TRUE),
    ('har', 'HTTP Archive', '.har', 'har', TRUE),
    ('xquery', 'XQuery', '.xq,.xquery', 'xquery', TRUE),
    ('xslt', 'XSLT', '.xsl,.xslt', 'xslt', TRUE),
    ('xsd', 'XML Schema', '.xsd', 'xsd', TRUE);

CREATE TABLE custom_runtimes (
    id VARCHAR(36) PRIMARY KEY,
    name VARCHAR(255) NOT NULL,
    version VARCHAR(64) NOT NULL,
    image VARCHAR(512) NOT NULL,
    port INTEGER NOT NULL,
    health_path VARCHAR(255) NOT NULL,
    execute_path VARCHAR(255) NOT NULL,
    description VARCHAR(2000),
    created_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT uk_custom_runtimes_name_version UNIQUE (name, version)
);
