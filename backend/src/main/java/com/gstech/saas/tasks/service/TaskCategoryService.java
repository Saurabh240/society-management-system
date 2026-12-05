package com.gstech.saas.tasks.service;

import com.gstech.saas.platform.tenant.multitenancy.TenantContext;
import com.gstech.saas.tasks.dto.CategoryRequest;
import com.gstech.saas.tasks.dto.CategoryResponse;
import com.gstech.saas.tasks.model.TaskCategory;
import com.gstech.saas.tasks.model.TaskStatus;
import com.gstech.saas.tasks.repository.TaskCategoryRepository;
import com.gstech.saas.tasks.repository.TaskRepository;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class TaskCategoryService {

    private static final List<String> DEFAULTS =
            List.of("Accounting", "Maintenance", "Communication", "Administration", "Compliance", "Landscaping");

    private final TaskCategoryRepository repository;
    private final TaskRepository taskRepository;

    /** First use of the module in a tenant: create the standard categories. */
    @Transactional
    public List<TaskCategory> ensureDefaults(Long tenantId) {
        List<TaskCategory> existing = repository.findByTenantIdOrderByIdAsc(tenantId);
        if (!existing.isEmpty()) return existing;
        for (String name : DEFAULTS) {
            repository.save(TaskCategory.builder().tenantId(tenantId).name(name).build());
        }
        return repository.findByTenantIdOrderByIdAsc(tenantId);
    }

    @Transactional
    public List<CategoryResponse> list() {
        Long tenantId = TenantContext.get();
        return ensureDefaults(tenantId).stream().map(this::toResponse).toList();
    }

    @Transactional
    public CategoryResponse create(CategoryRequest request) {
        Long tenantId = TenantContext.get();
        String name = request.name().trim();
        if (repository.existsByTenantIdAndNameIgnoreCase(tenantId, name)) {
            throw new IllegalArgumentException("A category named '" + name + "' already exists");
        }
        return toResponse(repository.save(TaskCategory.builder().tenantId(tenantId).name(name).build()));
    }

    @Transactional
    public CategoryResponse rename(Long id, CategoryRequest request) {
        Long tenantId = TenantContext.get();
        TaskCategory c = repository.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> new EntityNotFoundException("Category not found: " + id));
        String name = request.name().trim();
        if (repository.existsByTenantIdAndNameIgnoreCaseAndIdNot(tenantId, name, id)) {
            throw new IllegalArgumentException("A category named '" + name + "' already exists");
        }
        c.setName(name);
        return toResponse(repository.save(c));
    }

    @Transactional
    public void delete(Long id) {
        Long tenantId = TenantContext.get();
        TaskCategory c = repository.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> new EntityNotFoundException("Category not found: " + id));
        if (taskRepository.existsByTenantIdAndCategoryId(tenantId, id)) {
            throw new IllegalArgumentException(
                    "'" + c.getName() + "' still has tasks. Move or delete them before deleting the category.");
        }
        repository.delete(c);
    }

    private CategoryResponse toResponse(TaskCategory c) {
        return new CategoryResponse(c.getId(), c.getName(),
                taskRepository.countByTenantIdAndCategoryIdAndStatusNot(c.getTenantId(), c.getId(), TaskStatus.COMPLETED));
    }
}
