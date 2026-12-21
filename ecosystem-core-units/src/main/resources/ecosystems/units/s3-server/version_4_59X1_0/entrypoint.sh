#!/bin/sh
# Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
#
# Licensed under the Apache License, Version 2.0 (the "License");
# you may not use this file except in compliance with the License.
# You may obtain a copy of the License at
#
#     http://www.apache.org/licenses/LICENSE-2.0
#
# Unless required by applicable law or agreed to in writing, software
# distributed under the License is distributed on an "AS IS" BASIS,
# WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
# See the License for the specific language governing permissions and
# limitations under the License.
set -e

if [ -z "${AWS_ACCESS_KEY_ID:-}" ] || [ -z "${AWS_SECRET_ACCESS_KEY:-}" ]; then
  echo "AWS_ACCESS_KEY_ID and AWS_SECRET_ACCESS_KEY are required" >&2
  exit 1
fi

set -- mini -dir=/data
if [ -n "${RADAR_S3_BUCKETS:-}" ]; then
  set -- "$@" -bucket="$RADAR_S3_BUCKETS"
fi
/entrypoint.sh "$@" &
server_pid=$!
trap 'kill -TERM "$server_pid" 2>/dev/null || true; wait "$server_pid" 2>/dev/null || true' TERM INT

ready=0
for i in $(seq 1 240); do
  if ! kill -0 "$server_pid" 2>/dev/null; then
    wait "$server_pid" || true
    echo "SeaweedFS exited during startup" >&2
    exit 1
  fi
  if nc -z 127.0.0.1 8333 2>/dev/null && nc -z 127.0.0.1 8888 2>/dev/null; then
    ready=1
    break
  fi
  sleep 0.5
done
if [ "$ready" != "1" ]; then
  echo "SeaweedFS did not become ready" >&2
  kill -TERM "$server_pid" 2>/dev/null || true
  wait "$server_pid" 2>/dev/null || true
  exit 1
fi

if [ -d /seed ]; then
  find /seed -type f > /tmp/seed-files
  while IFS= read -r file; do
    relative=${file#/seed/}
    bucket=${relative%%/*}
    key=${relative#*/}
    key_dir=${key%/*}
    if [ "$key_dir" = "$key" ]; then
      destination="http://127.0.0.1:8888/buckets/${bucket}/"
    else
      destination="http://127.0.0.1:8888/buckets/${bucket}/${key_dir}/"
    fi
    echo "seeding ${bucket}/${key}"
    weed filer.copy "$file" "$destination"
  done < /tmp/seed-files
fi

wait "$server_pid"
