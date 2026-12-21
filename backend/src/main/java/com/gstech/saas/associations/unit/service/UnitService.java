package com.gstech.saas.associations.unit.service;

import java.util.List;
import java.util.Optional;

import com.gstech.saas.accounting.coa.dto.AccountType;
import com.gstech.saas.accounting.coa.model.Coa;
import com.gstech.saas.accounting.coa.repository.CoaRepository;
import com.gstech.saas.accounting.invoice.dto.CreateInvoiceRequest;
import com.gstech.saas.accounting.invoice.dto.InvoiceLineItemRequest;
import com.gstech.saas.accounting.invoice.service.UnitInvoiceService;
import com.gstech.saas.accounting.journal.dto.CreateJournalRequest;
import com.gstech.saas.accounting.journal.dto.JournalLineRequest;
import com.gstech.saas.accounting.journal.service.JournalService;
import com.gstech.saas.accounting.ledger.dto.LedgerSourceType;
import com.gstech.saas.accounting.ledger.dto.LineBasis;
import java.math.BigDecimal;
import java.time.LocalDate;
import com.gstech.saas.associations.owner.model.UnitOwner;
import com.gstech.saas.associations.unit.model.OccupancyStatus;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import com.gstech.saas.associations.association.model.Association;
import com.gstech.saas.associations.association.repository.AssociationRepository;
import com.gstech.saas.associations.owner.dtos.OwnerListResponseType;
import com.gstech.saas.associations.owner.model.Owner;
import com.gstech.saas.associations.unit.dtos.UnitDetailedResponse;
import com.gstech.saas.associations.unit.dtos.UnitResponse;
import com.gstech.saas.associations.unit.dtos.UnitSaveRequest;
import com.gstech.saas.associations.unit.dtos.UnitUpdateRequest;
import com.gstech.saas.associations.unit.dtos.UpdateOccupancyRequest;
import com.gstech.saas.associations.unit.model.Unit;
import com.gstech.saas.associations.unit.repository.UnitRepository;
import com.gstech.saas.platform.audit.model.AuditEvent;
import com.gstech.saas.platform.audit.service.AuditService;
import com.gstech.saas.platform.exception.UnitExceptions;
import com.gstech.saas.platform.subscription.service.SubscriptionService;
import com.gstech.saas.platform.tenant.multitenancy.TenantContext;

import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@Slf4j
@RequiredArgsConstructor
public class UnitService {

    private static final String ENTITY = "UNIT";   // static final

    private final UnitRepository unitRepository;
    private final AssociationRepository associationRepository;
    private final AuditService auditService;
    private final SubscriptionService subscriptionService;
    private final UnitInvoiceService unitInvoiceService;
    private final JournalService journalService;
    private final CoaRepository coaRepository;

    @Transactional
    public UnitResponse save(UnitSaveRequest request, Long userId) {
        Long tenantId = requireTenantId();
        checkUnitLimit(tenantId);

        Association association = associationRepository.findById(request.associationId())
                .orElseThrow(() -> new UnitExceptions("Association not found", HttpStatus.NOT_FOUND));

        if (!association.getTenantId().equals(tenantId)) {
            throw new UnitExceptions("Association does not belong to this tenant", HttpStatus.FORBIDDEN);
        }

        if (unitRepository.existsByAssociationIdAndUnitNumber(request.associationId(), request.unitNumber())) {
            throw new UnitExceptions(
                    "Unit '" + request.unitNumber() + "' already exists in association '" + association.getName() + "'",
                    HttpStatus.CONFLICT);
        }

        boolean isRented = request.occupancyStatus() == OccupancyStatus.RENTED;

        Unit unit = Unit.builder()
                .unitNumber(request.unitNumber())
                .association(association)
                .occupancyStatus(request.occupancyStatus())
                .street(request.street())
                .city(request.city())
                .state(request.state())
                .zipCode(request.zipCode())
                // The opening balance is posted below as a real ledger entry,
                // which is what moves the unit balance.
                .balance(BigDecimal.ZERO)
                // Renter fields only stored when RENTED
                .renterFirstName(isRented ? request.renterFirstName() : null)
                .renterLastName(isRented ? request.renterLastName() : null)
                .renterEmail(isRented ? request.renterEmail() : null)
                .renterPhone(isRented ? request.renterPhone() : null)
                .build();

        Unit saved = unitRepository.save(unit);
        if (request.balance() != null && request.balance().signum() > 0) {
            postOpeningBalance(saved, request.balance(), "CREDIT".equals(request.balanceType()));
        }
        associationRepository.increaseTotalUnits(association.getId());
        auditService.log(AuditEvent.CREATE.name(), ENTITY, saved.getId(), userId);
        log.info("Unit created: id={}, associationId={}, tenantId={}", saved.getId(), association.getId(), tenantId);
        return toResponse(saved);
    }

    @Transactional
    public UnitDetailedResponse get(Long id) {
        Unit unit = unitRepository.findUnitWithOwnersById(id)
                .orElseThrow(() -> new UnitExceptions("Unit not found", HttpStatus.NOT_FOUND));
        requireTenantMatch(unit.getTenantId());
        return toDetailedResponse(unit);
    }

    @Transactional
    public List<UnitResponse> getAllUnitsByAssociationId(Long associationId) {
        return unitRepository
                .findByAssociationIdAndTenantId(associationId, requireTenantId())
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public List<UnitResponse> getAllUnitsByTenantId() {
        return unitRepository
                .findByTenantId(requireTenantId())
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public UnitResponse update(Long id, UnitUpdateRequest request, Long userId) {
        Unit unit = unitRepository.findById(id)
                .orElseThrow(() -> new UnitExceptions("Unit not found", HttpStatus.NOT_FOUND));
        requireTenantMatch(unit.getTenantId());

        // Single existence query instead of load + compare
        if (request.unitNumber() != null
                && !request.unitNumber().equals(unit.getUnitNumber())
                && unitRepository.existsByAssociationIdAndUnitNumberAndIdNot(
                unit.getAssociation().getId(), request.unitNumber(), id)) {
            throw new UnitExceptions(
                    "Unit '" + request.unitNumber() + "' already exists in this association",
                    HttpStatus.CONFLICT);
        }

        Optional.ofNullable(request.unitNumber()).ifPresent(unit::setUnitNumber);
        Optional.ofNullable(request.street()).ifPresent(unit::setStreet);
        Optional.ofNullable(request.city()).ifPresent(unit::setCity);
        Optional.ofNullable(request.state()).ifPresent(unit::setState);
        Optional.ofNullable(request.zipCode()).ifPresent(unit::setZipCode);
        Optional.ofNullable(request.balance()).ifPresent(unit::setBalance);

        if (request.occupancyStatus() != null) {
            unit.setOccupancyStatus(request.occupancyStatus());
            if (request.occupancyStatus() != OccupancyStatus.RENTED) {
                unit.clearRenterInfo();   // domain method on entity
            }
        }

        // Only update renter fields if unit is currently RENTED
        if (unit.getOccupancyStatus() == OccupancyStatus.RENTED) {
            Optional.ofNullable(request.renterFirstName()).ifPresent(unit::setRenterFirstName);
            Optional.ofNullable(request.renterLastName()).ifPresent(unit::setRenterLastName);
            Optional.ofNullable(request.renterEmail()).ifPresent(unit::setRenterEmail);
            Optional.ofNullable(request.renterPhone()).ifPresent(unit::setRenterPhone);
        }

        Unit saved = unitRepository.save(unit);
        auditService.log(AuditEvent.UPDATE.name(), ENTITY, id, userId);
        log.info("Unit updated: id={}", id);
        return toResponse(saved);
    }

    @Transactional
    public UnitResponse updateOccupancy(Long id, UpdateOccupancyRequest request, Long userId) {
        Unit unit = unitRepository.findById(id)
                .orElseThrow(() -> new UnitExceptions("Unit not found", HttpStatus.NOT_FOUND));
        requireTenantMatch(unit.getTenantId());

        if (request.occupancyStatus() == unit.getOccupancyStatus()) {
            throw new UnitExceptions("Unit is already set to " + request.occupancyStatus(), HttpStatus.CONFLICT);
        }

        unit.setOccupancyStatus(request.occupancyStatus());
        if (request.occupancyStatus() != OccupancyStatus.RENTED) {
            unit.clearRenterInfo();
        }

        Unit saved = unitRepository.save(unit);
        auditService.log(AuditEvent.OCCUPANCY_UPDATED.name(), ENTITY, id, userId);
        log.info("Unit occupancy updated: id={}, status={}", id, request.occupancyStatus());
        return toResponse(saved);
    }

    @Transactional
    public void delete(Long id, Long userId) {
        Unit unit = unitRepository.findById(id)
                .orElseThrow(() -> new UnitExceptions("Unit not found", HttpStatus.NOT_FOUND));
        requireTenantMatch(unit.getTenantId());
        if (unit.getUnitOwners() != null && !unit.getUnitOwners().isEmpty()) {
            throw new UnitExceptions(
                    "This unit has owners and cannot be deleted. Remove or replace the owners first.",
                    HttpStatus.CONFLICT);
        }
        Long associationId = unit.getAssociation().getId();
        unitRepository.delete(unit);
        associationRepository.decreaseTotalUnits(associationId);
        auditService.log(AuditEvent.DELETE.name(), ENTITY, id, userId);
        log.info("Unit deleted: id={}, associationId={}", id, associationId);
    }

    // ── Helpers ────────────────────────────────────────────────────────────────

    /**
     * Opening balance (Issue 25): DEBIT = opening invoice (owner owes),
     * CREDIT = opening credit (Dr income / Cr Accounts Receivable). Both show on the unit ledger.
     */
    private void postOpeningBalance(Unit unit, BigDecimal amount, boolean credit) {
        Long tenantId = unit.getTenantId() != null ? unit.getTenantId() : requireTenantId();
        Coa income = coaRepository.findFirstByTenantIdAndAccountTypeAndIsDeletedFalse(tenantId, AccountType.INCOME)
                .orElseThrow(() -> new UnitExceptions(
                        "Add an income account in the Chart of Accounts before entering an opening balance",
                        HttpStatus.BAD_REQUEST));
        LocalDate today = LocalDate.now();

        if (!credit) {
            unitInvoiceService.create(unit.getId(), new CreateInvoiceRequest(
                    today, today,
                    List.of(new InvoiceLineItemRequest("Opening balance invoice", income.getId(), amount)),
                    "Opening balance"));
            return;
        }

        Coa ar = coaRepository.findByTenantIdAndAccountCodeAndIsDeletedFalse(tenantId, "1100")
                .orElseThrow(() -> new UnitExceptions(
                        "Accounts Receivable account (code 1100) not found. Check Chart of Accounts setup.",
                        HttpStatus.BAD_REQUEST));
        List<JournalLineRequest> lines = new java.util.ArrayList<>();
        lines.add(new JournalLineRequest(income.getId(), "Opening balance credit",
                amount, BigDecimal.ZERO, LedgerSourceType.CREDIT, LineBasis.ACCRUAL, unit.getId()));
        lines.add(new JournalLineRequest(ar.getId(), "Opening balance credit",
                BigDecimal.ZERO, amount, LedgerSourceType.CREDIT, LineBasis.ACCRUAL, unit.getId()));
        journalService.create(new CreateJournalRequest(
                today, unit.getAssociation().getId(), "Opening balance credit - Unit " + unit.getUnitNumber(), null, lines));
        unit.setBalance(unit.getBalance().subtract(amount));
        unitRepository.save(unit);
    }

    private Long requireTenantId() {
        Long tenantId = TenantContext.get();
        if (tenantId == null) {
            throw new UnitExceptions("Tenant context not found", HttpStatus.BAD_REQUEST);
        }
        return tenantId;
    }

    private void requireTenantMatch(Long resourceTenantId) {
        if (!resourceTenantId.equals(TenantContext.get())) {
            throw new UnitExceptions("You are not authorized to access this unit", HttpStatus.FORBIDDEN);
        }
    }

    private void checkUnitLimit(Long tenantId) {
        if (unitRepository.countByTenantId(tenantId) >= subscriptionService.getUnitLimit(tenantId)) {
            throw new UnitExceptions("Unit limit reached for your plan. Upgrade your plan or add more units under Settings > Billing.", HttpStatus.PAYMENT_REQUIRED);
        }
    }

    private UnitResponse toResponse(Unit unit) {
        List<UnitOwner> currentOwners = unit.getUnitOwners() == null ? List.<UnitOwner>of()
                : unit.getUnitOwners().stream().filter(UnitOwner::isActive).toList();
        List<String> ownerNames = currentOwners.stream()
                .map(uo -> uo.getOwner().getFirstName() + " " + uo.getOwner().getLastName())
                .toList();

        List<Long> ownerIds = currentOwners.stream()
                .map(uo -> uo.getOwner().getId())
                .toList();

        return new UnitResponse(
                unit.getId(),
                unit.getUnitNumber(),
                unit.getTenantId(),
                unit.getAssociation().getId(),
                unit.getStreet(),
                unit.getCity(),
                unit.getState(),
                unit.getZipCode(),
                unit.getOccupancyStatus(),
                unit.getAssociation().getName(),
                unit.getBalance(),
                unit.getCreatedAt(),
                unit.getUpdatedAt(),
                ownerNames,
                unit.getRenterFirstName(),
                unit.getRenterLastName(),
                unit.getRenterEmail(),
                unit.getRenterPhone(),
                ownerIds,
                currentOwners.isEmpty() ? "INACTIVE" : "ACTIVE");
    }

    private UnitDetailedResponse toDetailedResponse(Unit unit) {
        List<OwnerListResponseType> owners = unit.getUnitOwners() == null ? List.of()
                : unit.getUnitOwners().stream()
                .map(this::toOwnerSummary)
                .toList();

        return new UnitDetailedResponse(
                unit.getId(),
                unit.getUnitNumber(),
                unit.getTenantId(),
                unit.getAssociation().getId(),
                unit.getStreet(),
                unit.getCity(),
                unit.getState(),
                unit.getZipCode(),
                unit.getOccupancyStatus(),
                unit.getBalance(),
                unit.getAssociation().getName(),
                unit.getUpdatedAt(),
                owners,
                unit.getRenterFirstName(),
                unit.getRenterLastName(),
                unit.getRenterEmail(),
                unit.getRenterPhone());
    }

    private OwnerListResponseType toOwnerSummary(UnitOwner unitOwner) {
        Owner owner = unitOwner.getOwner();
        return new OwnerListResponseType(
                owner.getId(),
                owner.getFirstName(),
                owner.getLastName(),
                owner.getEmail(),
                owner.getPhone(),
                owner.getTenantId(),
                unitOwner.isBoardMember(),
                owner.getCreatedAt());
    }
}