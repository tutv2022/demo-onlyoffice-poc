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

import com.fasterxml.jackson.databind.ObjectMapper;
import com.onlyoffice.integration.documentserver.storage.FileStorageMutator;
import com.onlyoffice.manager.security.JwtManager;
import com.onlyoffice.manager.settings.SettingsManager;
import com.onlyoffice.model.documenteditor.Callback;
import com.onlyoffice.service.documenteditor.callback.CallbackService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import javax.servlet.http.HttpServletRequest;

/**
 * Controller for DocumentServer endpoints that need direct access
 * (not under /api prefix).
 */
@RestController
public class DocumentServerController {

    @Value("${url.download}")
    private String downloadUrl;
    @Value("${url.track}")
    private String trackUrl;

    @Autowired
    private FileStorageMutator storageMutator;
    @Autowired
    private SettingsManager settingsManager;
    @Autowired
    private JwtManager jwtManager;
    @Autowired
    private CallbackService callbackService;
    @Autowired
    private ObjectMapper objectMapper;

    /**
     * Download endpoint for DocumentServer.
     * @param request HTTP request
     * @param fileName file name to download
     * @param userAddress user address (optional)
     * @return file resource
     */
    @GetMapping(path = "${url.download}")
    public ResponseEntity<Resource> download(final HttpServletRequest request,
                                             @RequestParam("fileName") final String fileName,
                                             @RequestParam(value = "userAddress", required = false)
                                                 final String userAddress) {
        try {
            // Verify JWT token if security is enabled
            if (settingsManager.isSecurityEnabled()) {
                String header = request.getHeader(settingsManager.getSecurityHeader());
                if (header != null && !header.isEmpty()) {
                    String token = header.replace("Bearer ", "");  // token is the header without the Bearer prefix
                    jwtManager.verify(token);  // verify the token
                } else {
                    // Return 401 Unauthorized if token is missing when security is enabled
                    return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
                }
            }
            return downloadFile(fileName);  // download data from the specified file
        } catch (Exception e) {
            // Return 401 if token verification fails
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
    }

    /**
     * Track endpoint for DocumentServer callbacks.
     * @param request HTTP request
     * @param fileName file name
     * @param userAddress user address
     * @param body callback body
     * @return response string
     */
    @PostMapping(path = "${url.track}")
    public String track(final HttpServletRequest request,  // track file changes
                        @RequestParam("fileName") final String fileName,
                        @RequestParam("userAddress") final String userAddress,
                        @RequestBody final Callback body) {
        Callback callback;
        try {
            String bodyString = objectMapper
                    .writeValueAsString(body);  // write the request body to the object mapper as a string

            if (bodyString.isEmpty()) {  // if the request body is empty, an error occurs
                throw new RuntimeException("{\"error\":1,\"message\":\"Request payload is empty\"}");
            }

            // Extract and verify JWT token from Authorization header
            String authorizationHeader = request.getHeader(settingsManager.getSecurityHeader());
            callback = callbackService.verifyCallback(body, authorizationHeader);

            callbackService.processCallback(callback, fileName);
        } catch (Exception e) {
            String message = e.getMessage();
            if (!message.contains("\"error\":1")) {
                e.printStackTrace();
            }
            return message;
        }

        return "{\"error\":\"0\"}";
    }

    /**
     * Download data from the specified file.
     * @param fileName file name
     * @return file resource
     */
    private ResponseEntity<Resource> downloadFile(final String fileName) {
        Resource resource = storageMutator.loadFileAsResource(fileName);  // load the specified file as a resource
        String contentType = "application/octet-stream";

        // create a response with the content type, header and body with the file data
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(contentType))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"" + resource.getFilename() + "\"")
                .body(resource);
    }
}

