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

INSERT INTO editor_language (id, name, extensions, tokenizer_key, builtin) VALUES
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
    ('xml', 'XML', '.xml', 'xml', TRUE),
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
    ('tsv', 'TSV', '.tsv', 'tsv', TRUE);
