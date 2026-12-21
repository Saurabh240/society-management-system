package com.gstech.saas.platform.tenantrole;

import com.gstech.saas.platform.admin.PlatformAccessService;
import com.gstech.saas.platform.common.ApiResponse;
import com.gstech.saas.platform.tenantrole.TenantRoleDtos.MyAccess;
import com.gstech.saas.platform.tenantrole.TenantRoleDtos.RoleDto;
import com.gstech.saas.platform.tenantrole.TenantRoleDtos.RoleRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Roles and menu permissions of the signed-in user's tenant. Admin only, except /me. */
@RestController
@RequestMapping("/api/v1/tenant-roles")
@RequiredArgsConstructor
public class TenantRoleController {

    private final TenantRoleService service;
    private final PlatformAccessService access;

    @GetMapping
    public ResponseEntity<ApiResponse<List<RoleDto>>> list() {
        return ResponseEntity.ok(ApiResponse.success(service.list()));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<RoleDto>> create(@RequestBody RoleRequest req) {
        return ResponseEntity.ok(ApiResponse.success(service.create(req)));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<RoleDto>> update(@PathVariable Long id, @RequestBody RoleRequest req) {
        return ResponseEntity.ok(ApiResponse.success(service.update(id, req)));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> delete(@PathVariable Long id) {
        service.delete(id);
        return ResponseEntity.ok(ApiResponse.success(null));
    }

    /** What the signed-in user may see / do (used to hide menus). */
    @GetMapping("/me")
    public ResponseEntity<ApiResponse<MyAccess>> me() {
        return ResponseEntity.ok(ApiResponse.success(service.accessOf(access.currentUser())));
    }
}
