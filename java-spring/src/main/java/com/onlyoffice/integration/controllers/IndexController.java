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

import com.onlyoffice.integration.documentserver.storage.FileStorageMutator;
import com.onlyoffice.integration.documentserver.storage.FileStoragePathBuilder;
import com.onlyoffice.integration.documentserver.util.Misc;
import com.onlyoffice.integration.entities.User;
import com.onlyoffice.integration.sdk.manager.DocumentManager;
import com.onlyoffice.integration.sdk.manager.UrlManager;
import com.onlyoffice.integration.services.UserServices;
import com.onlyoffice.integration.dto.FormatsList;
import com.onlyoffice.integration.dto.UserDTO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api")
public class IndexController {

    @Autowired
    private FileStorageMutator storageMutator;

    @Autowired
    private FileStoragePathBuilder storagePathBuilder;

    @Autowired
    private Misc mistUtility;

    @Autowired
    private UserServices userService;

    @Autowired
    private DocumentManager documentManager;

    @Autowired
    private UrlManager urlManager;

    @Value("${url.converter}")
    private String urlConverter;

    @Value("${url.editor}")
    private String urlEditor;

    @Value("${files.docservice.languages}")
    private String langs;

    @Value("${server.version}")
    private String serverVersion;

    @Value("${enable-forgotten}")
    private String enableForgotten;

    @GetMapping("${url.index}")
    public ResponseEntity<Map<String, Object>> index() {
        java.io.File[] files = storageMutator.getStoredFiles();  // get all the stored files from the storage
        List<Map<String, Object>> fileList = new ArrayList<>();
        List<String> langsAndKeys = Arrays.asList(langs.split("\\|"));

        Map<String, String> languages = new LinkedHashMap<>();

        langsAndKeys.forEach((str) -> {
            String[] couple = str.split(":");
            languages.put(couple[0], couple[1]);
        });

        List<User> users = userService.findAll();  // get a list of all the users

        // Convert User entities to DTOs to avoid JPA relationship serialization issues
        List<UserDTO> userDTOs = users.stream()
                .map(user -> {
                    UserDTO dto = new UserDTO();
                    dto.setId(user.getId());
                    dto.setName(user.getName());
                    dto.setEmail(user.getEmail());
                    dto.setFavorite(user.getFavorite());
                    dto.setGroupName(user.getGroup() != null ? user.getGroup().getName() : null);
                    dto.setDescriptions(user.getDescriptions());
                    dto.setAvatar(user.getAvatar());
                    dto.setImage(user.getImage());
                    return dto;
                })
                .collect(Collectors.toList());

        String tooltip = users.stream()  // get the tooltip with the user descriptions
                .map(user -> mistUtility.convertUserDescriptions(user.getName(),
                        user.getDescriptions()))  // convert user descriptions to the specified format
                .collect(Collectors.joining());

        for (java.io.File file:files) {  // run through all the files
            String fileName = file.getName();  // get file name
            // Skip temporary Office files (should already be filtered, but double-check)
            if (fileName.startsWith("~$") || fileName.startsWith("~")) {
                continue;
            }
            try {
                Map<String, Object> fileInfo = new HashMap<>();
                fileInfo.put("name", fileName);
                fileInfo.put("type", documentManager.getDocumentType(fileName).toString().toLowerCase());
                fileInfo.put("editable", documentManager.isEditable(fileName));
                fileInfo.put("version", storagePathBuilder.getFileVersion(fileName, true));
                fileInfo.put("isFillForm", documentManager.isFillable(fileName));
                fileList.add(fileInfo);
            } catch (Exception e) {
                // Skip files that cause errors (e.g., temporary files, corrupted files)
                continue;
            }
        }

        Map<String, Object> response = new HashMap<>();
        response.put("files", fileList);
        response.put("users", userDTOs);  // Use DTOs instead of entities
        response.put("languages", languages);
        response.put("tooltip", tooltip);
        response.put("serverVersion", serverVersion);
        response.put("enableForgotten", Boolean.valueOf(enableForgotten));
        response.put("docserviceApiUrl", urlManager.getDocumentServerApiUrl());
        response.put("datadocs", urlManager.getDocumentServerPreloaderApiUrl());

        return ResponseEntity.ok(response);
    }

    @PostMapping("/config")
    public ResponseEntity<HashMap<String, String>> configParameters() {  // get configuration parameters
        HashMap<String, String> configuration = new HashMap<>();
        configuration.put("UrlConverter", urlConverter);
        configuration.put("UrlEditor", urlEditor);

        return ResponseEntity.ok(configuration);
    }

    @GetMapping("/formats")
    public ResponseEntity<FormatsList> formats() {  // return all the supported formats
        FormatsList list = new FormatsList(documentManager.getFormats());
        return ResponseEntity.ok(list);
    }
}
