package com.gstech.saas.associations.notes.service;

import com.gstech.saas.accounting.bills.storage.StorageService;
import com.gstech.saas.associations.association.repository.AssociationRepository;
import com.gstech.saas.associations.notes.model.EntityFile;
import com.gstech.saas.associations.notes.model.EntityNote;
import com.gstech.saas.associations.notes.repository.EntityFileRepository;
import com.gstech.saas.associations.notes.repository.EntityNoteRepository;
import com.gstech.saas.associations.unit.repository.UnitRepository;
import com.gstech.saas.platform.tenant.multitenancy.TenantContext;
import com.gstech.saas.tasks.service.CurrentUserService;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/** Notes and files for associations and units. */
@Service
@RequiredArgsConstructor
public class EntityNotesFilesService {

    private static final int MAX_FILES = 25;

    private final EntityNoteRepository noteRepository;
    private final EntityFileRepository fileRepository;
    private final AssociationRepository associationRepository;
    private final UnitRepository unitRepository;
    private final StorageService storageService;
    private final CurrentUserService currentUser;

    // ── notes ──────────────────────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listNotes(String type, Long id) {
        String t = checkEntity(type, id);
        return noteRepository.findByTenantIdAndEntityTypeAndEntityIdOrderByCreatedAtDesc(TenantContext.get(), t, id)
                .stream().map(n -> Map.<String, Object>of(
                        "id", n.getId(), "text", n.getNoteText(),
                        "createdBy", n.getCreatedBy() == null ? "" : n.getCreatedBy(),
                        "createdAt", n.getCreatedAt())).toList();
    }

    @Transactional
    public Map<String, Object> addNote(String type, Long id, String text) {
        String t = checkEntity(type, id);
        if (text == null || text.isBlank()) throw new IllegalArgumentException("Note cannot be empty");
        if (text.length() > 5000) throw new IllegalArgumentException("Note is too long (5000 characters maximum)");
        EntityNote n = noteRepository.save(EntityNote.builder()
                .tenantId(TenantContext.get()).entityType(t).entityId(id).noteText(text.trim())
                .createdBy(userName()).build());
        return Map.of("id", n.getId(), "text", n.getNoteText(), "createdBy", n.getCreatedBy() == null ? "" : n.getCreatedBy(),
                "createdAt", n.getCreatedAt() == null ? Instant.now() : n.getCreatedAt());
    }

    @Transactional
    public void deleteNote(Long noteId) {
        EntityNote n = noteRepository.findByIdAndTenantId(noteId, TenantContext.get())
                .orElseThrow(() -> new EntityNotFoundException("Note not found"));
        noteRepository.delete(n);
    }

    // ── files ──────────────────────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listFiles(String type, Long id) {
        String t = checkEntity(type, id);
        return fileRepository.findByTenantIdAndEntityTypeAndEntityIdOrderByCreatedAtDesc(TenantContext.get(), t, id)
                .stream().map(this::toMap).toList();
    }

    @Transactional
    public Map<String, Object> addFile(String type, Long id, MultipartFile file) {
        String t = checkEntity(type, id);
        if (file == null || file.isEmpty()) throw new IllegalArgumentException("Choose a file to upload");
        Long tenantId = TenantContext.get();
        if (fileRepository.findByTenantIdAndEntityTypeAndEntityIdOrderByCreatedAtDesc(tenantId, t, id).size() >= MAX_FILES) {
            throw new IllegalArgumentException("A maximum of " + MAX_FILES + " files can be stored here");
        }
        String key = storageService.store(file, t.toLowerCase() + "s/" + id + "/files");
        EntityFile f = fileRepository.save(EntityFile.builder()
                .tenantId(tenantId).entityType(t).entityId(id)
                .fileName(file.getOriginalFilename() == null ? "file" : file.getOriginalFilename())
                .contentType(file.getContentType()).fileSize(file.getSize()).storagePath(key)
                .uploadedBy(userName()).build());
        return toMap(f);
    }

    @Transactional(readOnly = true)
    public EntityFile getFile(Long fileId) {
        return fileRepository.findByIdAndTenantId(fileId, TenantContext.get())
                .orElseThrow(() -> new EntityNotFoundException("File not found"));
    }

    public Resource load(EntityFile f) {
        return storageService.load(f.getStoragePath());
    }

    @Transactional
    public void deleteFile(Long fileId) {
        EntityFile f = getFile(fileId);
        try { storageService.delete(f.getStoragePath()); } catch (Exception ignored) { /* keep the row removal going */ }
        fileRepository.delete(f);
    }

    // ── helpers ────────────────────────────────────────────────────────────────

    private Map<String, Object> toMap(EntityFile f) {
        return Map.of("id", f.getId(), "fileName", f.getFileName(),
                "contentType", f.getContentType() == null ? "" : f.getContentType(),
                "size", f.getFileSize(), "uploadedBy", f.getUploadedBy() == null ? "" : f.getUploadedBy(),
                "uploadedAt", f.getCreatedAt() == null ? Instant.now() : f.getCreatedAt());
    }

    private String userName() {
        try {
            var u = currentUser.require();
            return ((u.getFirstName() == null ? "" : u.getFirstName()) + " " + (u.getLastName() == null ? "" : u.getLastName())).trim();
        } catch (Exception e) {
            return null;
        }
    }

    /** Normalises the type and makes sure the association / unit belongs to this tenant. */
    private String checkEntity(String type, Long id) {
        Long tenantId = TenantContext.get();
        String t = type == null ? "" : type.toUpperCase();
        switch (t) {
            case "ASSOCIATION" -> {
                if (!associationRepository.existsByTenantIdAndId(tenantId, id)) throw new EntityNotFoundException("Association not found: " + id);
            }
            case "UNIT" -> unitRepository.findByIdAndTenantId(id, tenantId)
                    .orElseThrow(() -> new EntityNotFoundException("Unit not found: " + id));
            default -> throw new IllegalArgumentException("Notes and files are available for associations and units only");
        }
        return t;
    }
}
