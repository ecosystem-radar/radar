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
# Official Alpine base with the pinned Pure-FTPd package and no third-party wrapper.

FROM alpine:3.25@sha256:deacde40308b959536d03736c06b3d40e090189155a25fe244ec5c606cf9dc2e

RUN apk add --no-cache pure-ftpd=1.0.54-r0 \
    && mkdir -p /home/ftp \
    && sed -i 's|^ftp:x:21:21::/var/lib/ftp:/sbin/nologin$|ftp:x:21:21::/home/ftp:/sbin/nologin|' /etc/passwd \
    && chown 21:21 /home/ftp

COPY entrypoint.sh /entrypoint.sh
RUN chmod +x /entrypoint.sh
COPY seed/ /home/ftp/
RUN chown -R 21:21 /home/ftp && rm -f /home/ftp/.keep

EXPOSE 2100 30000-30009
ENTRYPOINT ["/entrypoint.sh"]
