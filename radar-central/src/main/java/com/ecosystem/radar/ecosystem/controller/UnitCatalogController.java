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

package com.ecosystem.radar.ecosystem.controller;

import lombok.NonNull;
import com.ecosystem.radar.ecosystem.dto.UnitCatalogDto;
import com.ecosystem.radar.ecosystem.service.HubUnitService;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/units")
@RequiredArgsConstructor
public class UnitCatalogController {

    private final HubUnitService hub;

    @GetMapping
    public List<UnitCatalogDto> list() {
        return hub.units();
    }

    @GetMapping("/{unit}/source")
    public Map<String, String> source(@NonNull @PathVariable String unit) {
        int separator = unit.lastIndexOf('-');
        String type = separator < 0 ? unit : unit.substring(0, separator);
        String version = separator < 0 ? "" : unit.substring(separator + 1);
        return Map.of("content", hub.source(type, version).path("content").asText(""));
    }
}
