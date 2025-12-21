/**
 *
 * (c) Copyright Ascensio System SIA 2025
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
 *
 */

package com.onlyoffice.integration.controllers;

import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

@Controller
public class FrontendController {

    /**
     * Serve the frontend index.html for all non-API routes.
     * This allows React Router to handle client-side routing.
     * @return ResponseEntity with the index.html resource
     */
    @RequestMapping(value = {
        "/",
        "/editor",
        "/error",
        "/forgotten"
    })
    public ResponseEntity<Resource> index() {
        try {
            // Try to load from frontend/dist directory first
            Path frontendDistPath = Paths.get("frontend", "dist", "index.html")
                    .toAbsolutePath();
            if (Files.exists(frontendDistPath)) {
                Resource resource = new org.springframework.core.io
                        .FileSystemResource(frontendDistPath.toFile());
                return ResponseEntity.ok()
                        .contentType(MediaType.TEXT_HTML)
                        .body(resource);
            }

            // Fallback to classpath resource (if frontend is packaged)
            Resource resource = new ClassPathResource("static/index.html");
            if (resource.exists()) {
                return ResponseEntity.ok()
                        .contentType(MediaType.TEXT_HTML)
                        .body(resource);
            }

            // If neither exists, return error
            return ResponseEntity.notFound().build();
        } catch (Exception e) {
            return ResponseEntity.internalServerError().build();
        }
    }
}

