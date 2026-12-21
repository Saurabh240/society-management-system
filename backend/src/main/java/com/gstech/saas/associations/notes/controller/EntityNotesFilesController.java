package com.gstech.saas.associations.notes.controller;

import com.gstech.saas.associations.notes.model.EntityFile;
import com.gstech.saas.associations.notes.service.EntityNotesFilesService;
import com.gstech.saas.platform.common.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/notes-files")
@RequiredArgsConstructor
@Tag(name = "Notes & Files", description = "Notes and files for associations and units")
public class EntityNotesFilesController {

    private final EntityNotesFilesService service;

    // type = association | unit
    @GetMapping("/{type}/{id}/notes")
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> notes(@PathVariable String type, @PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success(service.listNotes(type, id)));
    }

    @PostMapping("/{type}/{id}/notes")
    public ResponseEntity<ApiResponse<Map<String, Object>>> addNote(@PathVariable String type, @PathVariable Long id,
                                                                    @RequestBody Map<String, String> body) {
        return ResponseEntity.ok(ApiResponse.success(service.addNote(type, id, body.get("text"))));
    }

    @DeleteMapping("/notes/{noteId}")
    public ResponseEntity<ApiResponse<Void>> deleteNote(@PathVariable Long noteId) {
        service.deleteNote(noteId);
        return ResponseEntity.ok(ApiResponse.success(null));
    }

    @GetMapping("/{type}/{id}/files")
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> files(@PathVariable String type, @PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success(service.listFiles(type, id)));
    }

    @PostMapping(value = "/{type}/{id}/files", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<Map<String, Object>>> addFile(@PathVariable String type, @PathVariable Long id,
                                                                    @RequestParam("file") MultipartFile file) {
        return ResponseEntity.ok(ApiResponse.success(service.addFile(type, id, file)));
    }

    @GetMapping("/files/{fileId}/download")
    public ResponseEntity<Resource> download(@PathVariable Long fileId) {
        EntityFile f = service.getFile(fileId);
        String ct = f.getContentType() == null || f.getContentType().isBlank() ? "application/octet-stream" : f.getContentType();
        return ResponseEntity.ok()
                .header("Content-Type", ct)
                .header("Content-Disposition", "inline; filename=\"" + f.getFileName().replace("\"", "") + "\"")
                .body(service.load(f));
    }

    @DeleteMapping("/files/{fileId}")
    public ResponseEntity<ApiResponse<Void>> deleteFile(@PathVariable Long fileId) {
        service.deleteFile(fileId);
        return ResponseEntity.ok(ApiResponse.success(null));
    }
}
