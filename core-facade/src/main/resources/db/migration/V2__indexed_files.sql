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

-- Files scanned and indexed by adapter-worker's PdfFileIndexRoute.
-- The hash column stores the SHA-256 of the file content, so the worker can
-- tell a new or changed file from an already indexed one.
CREATE TABLE indexed_files (
    id UUID PRIMARY KEY,
    company_id VARCHAR(255) NOT NULL,
    filename VARCHAR(255) NOT NULL,
    filepath VARCHAR(1024) NOT NULL,
    filetype VARCHAR(32) NOT NULL,
    hash VARCHAR(64) NOT NULL,
    CONSTRAINT uq_indexed_files_company_filepath UNIQUE (company_id, filepath)
);
