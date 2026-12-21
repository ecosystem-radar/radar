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
FROM crazymax/pure-ftpd:1.0.54@sha256:ef9ddf0bf4fe86f04e27d768ec3bfb06c8efacf935d3cb69fb6e35ca13c83975

USER root

RUN sed -i \
    -e 's|^FLAGS="$FLAGS --noanonymous"$|if [ "${RADAR_FTP_ANONYMOUS:-false}" != "true" ]; then FLAGS="$FLAGS --noanonymous"; fi|' \
    -e 's|^  FLAGS="$FLAGS --forcepassiveip $PASSIVE_IP"$|  :|' \
    -e 's|^  SECURE_FLAGS="$SECURE_FLAGS --antiwarez"$|  :|' \
    /etc/cont-init.d/01-config.sh \
    && sed -i 's|^ftp:x:21:21::/var/lib/ftp:/sbin/nologin$|ftp:x:21:21::/home/ftp:/sbin/nologin|' /etc/passwd \
    && mkdir -p /home/ftp \
    && printf '%s\n' '--anonymouscancreatedirs' > /data/pureftpd.flags \
    && chown 21:21 /home/ftp

COPY 02-users.sh /etc/cont-init.d/02-users.sh
RUN chmod +x /etc/cont-init.d/02-users.sh
COPY seed/ /home/ftp/
RUN chown -R 21:21 /home/ftp && rm -f /home/ftp/.keep

EXPOSE 2100 30000-30009
