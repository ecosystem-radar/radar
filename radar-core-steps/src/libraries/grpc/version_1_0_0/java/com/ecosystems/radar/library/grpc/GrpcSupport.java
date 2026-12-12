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

package com.ecosystems.radar.library.grpc;

import io.grpc.ManagedChannel;
import io.grpc.LoadBalancerRegistry;
import io.grpc.NameResolverRegistry;
import io.grpc.internal.DnsNameResolverProvider;
import io.grpc.internal.PickFirstLoadBalancerProvider;
import io.grpc.okhttp.OkHttpChannelBuilder;

public final class GrpcSupport {
    static {
        NameResolverRegistry.getDefaultRegistry().register(new DnsNameResolverProvider());
        LoadBalancerRegistry.getDefaultRegistry().register(new PickFirstLoadBalancerProvider());
    }

    private GrpcSupport() {
    }

    public static ManagedChannel channel(String target) {
        int separator = target == null ? -1 : target.lastIndexOf(':');
        if (separator <= 0 || separator == target.length() - 1) {
            throw new IllegalArgumentException("gRPC target must be host:port: " + target);
        }
        String host = target.substring(0, separator);
        int port = Integer.parseInt(target.substring(separator + 1));
        return OkHttpChannelBuilder.forAddress(host, port)
                .usePlaintext()
                .build();
    }
}
