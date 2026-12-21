#!/usr/bin/with-contenv sh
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

mkdir -p /home/ftp
chown 21:21 /home/ftp

if [ -n "${RADAR_FTP_USERNAME:-}" ]; then
  if [ -z "${RADAR_FTP_PASSWORD:-}" ]; then
    echo "RADAR_FTP_PASSWORD is required when RADAR_FTP_USERNAME is set" >&2
    exit 1
  fi
  if pure-pw show "$RADAR_FTP_USERNAME" -f "$PURE_PASSWDFILE" >/dev/null 2>&1; then
    printf '%s\n%s\n' "$RADAR_FTP_PASSWORD" "$RADAR_FTP_PASSWORD" \
      | pure-pw usermod "$RADAR_FTP_USERNAME" -f "$PURE_PASSWDFILE" -u 21 -g 21 -d /home/ftp -m
  else
    printf '%s\n%s\n' "$RADAR_FTP_PASSWORD" "$RADAR_FTP_PASSWORD" \
      | pure-pw useradd "$RADAR_FTP_USERNAME" -f "$PURE_PASSWDFILE" -u 21 -g 21 -d /home/ftp -m
  fi
fi
