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

package com.dockerconsole.groundlifecycle.controller;

import com.dockerconsole.groundlifecycle.dto.ApiErrorDto;
import com.dockerconsole.groundlifecycle.exceptions.ContainerNotFoundException;
import com.dockerconsole.groundlifecycle.exceptions.GroundNotFoundException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;

@RestControllerAdvice
public class GroundExceptionHandler {

    @ExceptionHandler({GroundNotFoundException.class, ContainerNotFoundException.class})
    public ResponseEntity<ApiErrorDto> notFound(RuntimeException error) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(new ApiErrorDto(error.getMessage()));
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<ApiErrorDto> responseStatus(ResponseStatusException error) {
        return ResponseEntity.status(error.getStatusCode())
                .body(new ApiErrorDto(error.getReason()));
    }

    @ExceptionHandler(RuntimeException.class)
    public ResponseEntity<ApiErrorDto> failure(RuntimeException error) {
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(new ApiErrorDto(error.getMessage()));
    }
}
