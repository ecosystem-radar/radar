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

# Builds a container with both Apollo Rover and Apollo Router.
#
# The launcher copies this directory into
# docker/ground/<ecosystem>/routers/<router>/facility/ and uses it as the
# compose build context. It also mounts the generated
# routers/<router>/ directory at /config:
#
#   /config/supergraph.yaml  supergraph config for `rover supergraph compose`
#   /config/subgraphs.txt    mock URLs to wait for before composing
#
# At startup the entrypoint waits for the mocks, generates
# /tmp/supergraph.graphql, and runs Apollo Router on it.

FROM ghcr.io/apollographql/router:v1.30.1 AS router

FROM debian:bookworm-slim

RUN apt-get update \
    && apt-get install -y --no-install-recommends ca-certificates curl tar \
    && rm -rf /var/lib/apt/lists/*

ARG ROVER_VERSION=1.0.1
ARG FEDERATION_VERSION=2.3.0

# Install Rover and bake the supergraph composition plugin so the container
# does not need to download it at runtime.
RUN case "$(uname -m)" in \
      x86_64) ROVER_ARCH="x86_64-unknown-linux-gnu" ;; \
      aarch64|arm64) ROVER_ARCH="aarch64-unknown-linux-gnu" ;; \
      *) echo "unsupported architecture: $(uname -m)" >&2; exit 1 ;; \
    esac \
    && curl -fsSL "https://github.com/apollographql/rover/releases/download/v${ROVER_VERSION}/rover-v${ROVER_VERSION}-${ROVER_ARCH}.tar.gz" -o /tmp/rover.tar.gz \
    && tar -xzf /tmp/rover.tar.gz -C /tmp \
    && install -m 0755 /tmp/dist/rover /usr/local/bin/rover \
    && rm -rf /tmp/dist /tmp/rover.tar.gz \
    && APOLLO_ROVER_ALLOW_AUTOMATIC_DOWNLOAD=true \
       APOLLO_ELV2_LICENSE=accept \
       rover plugin install "supergraph@=${FEDERATION_VERSION}"

COPY --from=router /dist/router /usr/local/bin/router
COPY router.yaml /etc/apollo-router/router.yaml
COPY start-router.sh /usr/local/bin/start-router.sh
RUN chmod +x /usr/local/bin/start-router.sh

ENV APOLLO_TELEMETRY_DISABLED=true \
    APOLLO_ROVER_ALLOW_AUTOMATIC_DOWNLOAD=false \
    APOLLO_ROVER_SKIP_UPDATE=true \
    APOLLO_ELV2_LICENSE=accept

EXPOSE 4000

ENTRYPOINT ["/usr/local/bin/start-router.sh"]
