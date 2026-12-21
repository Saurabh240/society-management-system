package com.gstech.saas.settings.service;

import com.gstech.saas.associations.association.model.Association;
import com.gstech.saas.associations.association.repository.AssociationRepository;
import com.gstech.saas.platform.tenant.multitenancy.TenantContext;
import com.gstech.saas.settings.dto.SettingsPayload;
import com.gstech.saas.settings.model.ApplicationSetting;
import com.gstech.saas.settings.repository.ApplicationSettingRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.*;

@Service
@RequiredArgsConstructor
public class ApplicationSettingService {

    public static final String ACCOUNTING = "ACCOUNTING";
    public static final String RESIDENT = "RESIDENT";
    private static final Set<String> BASES = Set.of("CASH", "ACCRUAL");
    private static final Set<String> ALLOCATIONS = Set.of("OLDEST_INVOICE");

    private final ApplicationSettingRepository repository;
    private final AssociationRepository associationRepository;

    @Transactional(readOnly = true)
    public SettingsPayload get(String category) {
        category = normalize(category);
        Long tenantId = TenantContext.get();
        List<ApplicationSetting> rows = repository.findByTenantIdAndCategory(tenantId, category);
        ApplicationSetting def = rows.stream().filter(r -> r.getAssociationId() == null).findFirst().orElse(null);
        Map<Long, ApplicationSetting> byAssoc = new HashMap<>();
        rows.stream().filter(r -> r.getAssociationId() != null).forEach(r -> byAssoc.put(r.getAssociationId(), r));

        String basis = def != null && def.getAccountingBasis() != null ? def.getAccountingBasis() : "ACCRUAL";
        LocalDate fy = def != null && def.getFyEndDate() != null ? def.getFyEndDate()
                : LocalDate.of(LocalDate.now().getYear(), 12, 31);
        String alloc = def != null && def.getPaymentAllocation() != null ? def.getPaymentAllocation() : "OLDEST_INVOICE";

        List<SettingsPayload.Override> overrides = new ArrayList<>();
        for (Association a : associationRepository.findByTenantId(tenantId)) {
            ApplicationSetting o = byAssoc.get(a.getId());
            overrides.add(new SettingsPayload.Override(
                    a.getId(), a.getName(), o != null,
                    o != null && o.getAccountingBasis() != null ? o.getAccountingBasis() : basis,
                    o != null && o.getFyEndDate() != null ? o.getFyEndDate() : fy,
                    o != null && o.getPaymentAllocation() != null ? o.getPaymentAllocation() : alloc));
        }
        return new SettingsPayload(basis, fy, alloc, overrides);
    }

    @Transactional
    public SettingsPayload save(String category, SettingsPayload req) {
        category = normalize(category);
        Long tenantId = TenantContext.get();
        validate(category, req.accountingBasis(), req.fyEndDate(), req.paymentAllocation());

        List<ApplicationSetting> rows = new ArrayList<>(repository.findByTenantIdAndCategory(tenantId, category));
        upsert(rows, tenantId, category, null, req.accountingBasis(), req.fyEndDate(), req.paymentAllocation());

        Set<Long> keep = new HashSet<>();
        if (req.overrides() != null) {
            for (SettingsPayload.Override o : req.overrides()) {
                if (!o.enabled() || o.associationId() == null) continue;
                if (!associationRepository.existsByTenantIdAndId(tenantId, o.associationId())) continue;
                validate(category, o.accountingBasis(), o.fyEndDate(), o.paymentAllocation());
                keep.add(o.associationId());
                upsert(rows, tenantId, category, o.associationId(), o.accountingBasis(), o.fyEndDate(), o.paymentAllocation());
            }
        }
        // overrides that were switched off are removed
        for (ApplicationSetting r : rows) {
            if (r.getAssociationId() != null && !keep.contains(r.getAssociationId()) && r.getId() != null) {
                repository.delete(r);
            }
        }
        return get(category);
    }

    /** Effective accounting basis for an association (override, else application default). */
    @Transactional(readOnly = true)
    public String effectiveAccountingBasis(Long associationId) {
        List<ApplicationSetting> rows = repository.findByTenantIdAndCategory(TenantContext.get(), ACCOUNTING);
        return rows.stream().filter(r -> Objects.equals(r.getAssociationId(), associationId)).findFirst()
                .or(() -> rows.stream().filter(r -> r.getAssociationId() == null).findFirst())
                .map(ApplicationSetting::getAccountingBasis).orElse("ACCRUAL");
    }

    private void upsert(List<ApplicationSetting> rows, Long tenantId, String category, Long associationId,
                        String basis, LocalDate fy, String alloc) {
        ApplicationSetting row = rows.stream().filter(r -> Objects.equals(r.getAssociationId(), associationId))
                .findFirst().orElse(null);
        if (row == null) {
            row = ApplicationSetting.builder().tenantId(tenantId).category(category).associationId(associationId).build();
            rows.add(row);
        }
        if (ACCOUNTING.equals(category)) {
            row.setAccountingBasis(basis);
            row.setFyEndDate(fy);
        } else {
            row.setPaymentAllocation(alloc);
        }
        repository.save(row);
    }

    private void validate(String category, String basis, LocalDate fy, String alloc) {
        if (ACCOUNTING.equals(category)) {
            if (basis == null || !BASES.contains(basis)) throw new IllegalArgumentException("Accounting basis must be Cash or Accrual");
            if (fy == null) throw new IllegalArgumentException("Financial year end date is required");
        } else if (alloc == null || !ALLOCATIONS.contains(alloc)) {
            throw new IllegalArgumentException("Unsupported payment allocation");
        }
    }

    private String normalize(String category) {
        String c = category == null ? "" : category.toUpperCase();
        if (!ACCOUNTING.equals(c) && !RESIDENT.equals(c)) throw new IllegalArgumentException("Unknown settings category");
        return c;
    }
}
