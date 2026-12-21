package com.gstech.saas.associations.owner.service;

import java.util.List;
import java.util.Optional;

import com.gstech.saas.associations.owner.dtos.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import com.gstech.saas.associations.owner.model.Owner;
import com.gstech.saas.associations.owner.model.UnitOwner;
import com.gstech.saas.associations.owner.repository.OwnerRepository;
import com.gstech.saas.associations.owner.repository.UnitOwnerRepository;
import com.gstech.saas.associations.unit.model.Unit;
import com.gstech.saas.associations.unit.repository.UnitRepository;
import com.gstech.saas.platform.audit.service.AuditService;
import com.gstech.saas.platform.exception.OwnerExceptions;
import com.gstech.saas.platform.tenant.multitenancy.TenantContext;
import com.gstech.saas.associations.association.repository.AssociationRepository;

import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import static com.gstech.saas.platform.audit.model.AuditEvent.*;

@Service
@Slf4j
@RequiredArgsConstructor
public class OwnerService {

    private static final String ENTITY = "OWNER";

    private final OwnerRepository ownerRepository;
    private final UnitOwnerRepository unitOwnerRepository;
    private final UnitRepository unitRepository;
    private final AssociationRepository associationRepository;
    private final AuditService auditService;
    @jakarta.persistence.PersistenceContext
    private jakarta.persistence.EntityManager entityManager;

    @Transactional
    public OwnerListResponseType save(OwnerSaveRequest request, Long userId) {
        Long tenantId = requireTenantId();

        if (ownerRepository.existsByTenantIdAndEmail(tenantId, request.email())) {
            throw new OwnerExceptions("Owner with this email already exists", HttpStatus.CONFLICT);
        }

        Unit unit = findUnitForTenant(request.unitId(), tenantId);

        // Association must match the unit's association — no extra DB call needed
        if (!unit.getAssociation().getId().equals(request.associationId())) {
            throw new OwnerExceptions("Association ID does not match the unit's association", HttpStatus.BAD_REQUEST);
        }

        Owner owner = Owner.builder()
                .firstName(request.firstName())
                .lastName(request.lastName())
                .email(request.email())
                .altEmail(request.altEmail())
                .phone(request.phone())
                .altPhone(request.altPhone())
                .primaryStreet(request.primaryStreet())
                .primaryCity(request.primaryCity())
                .primaryState(request.primaryState())
                .primaryZip(request.primaryZip())
                .altStreet(request.altStreet())
                .altCity(request.altCity())
                .altState(request.altState())
                .altZip(request.altZip())
                .build();

        Owner savedOwner = ownerRepository.save(owner);

        UnitOwner unitOwner = UnitOwner.builder()
                .unit(unit)
                .owner(savedOwner)
                .isBoardMember(request.isBoardMember())
                .designation(request.isBoardMember() ? request.designation() : null)
                .termStartDate(request.isBoardMember() ? request.termStartDate() : null)
                .termEndDate(request.isBoardMember() ? request.termEndDate() : null)
                .ownershipStartDate(request.ownershipStartDate() != null ? request.ownershipStartDate() : java.time.LocalDate.now())
                .ownershipEndDate(request.ownershipEndDate())
                .build();
        if (unitOwner.getOwnershipEndDate() != null
                && unitOwner.getOwnershipEndDate().isBefore(unitOwner.getOwnershipStartDate())) {
            throw new OwnerExceptions("Ownership end date cannot be before the start date", HttpStatus.BAD_REQUEST);
        }

        unitOwner.validateBoardMemberFields();  // domain validation on entity
        unitOwnerRepository.save(unitOwner);

        auditService.log(CREATE.name(), ENTITY, savedOwner.getId(), userId);
        log.info("Owner created: id={}, tenantId={}", savedOwner.getId(), tenantId);
        return toListResponse(savedOwner);
    }

    @Transactional
    public OwnerDetailedResponse get(Long ownerId, Long unitId, Long associationId) {
        Owner owner = findOwnerForTenant(ownerId);

        // Single query fetches the link with unit + association already joined
        UnitOwner unitOwner = unitOwnerRepository
                .findActiveWithUnitAndAssociation(unitId, ownerId)
                .orElseThrow(() -> new OwnerExceptions("Owner is not linked to this unit", HttpStatus.NOT_FOUND));

        if (!unitOwner.getUnit().getAssociation().getId().equals(associationId)) {
            throw new OwnerExceptions("Owner does not belong to this association", HttpStatus.BAD_REQUEST);
        }

        return toDetailedResponse(owner, unitOwner);
    }

    @Transactional
    public List<OwnerUnitRowResponse> getOwnersForTable() {
        return ownerRepository.findOwnerUnitsByTenant(requireTenantId());
    }

    @Transactional
    public List<OwnerListResponseType> getOwnersByUnit(Long unitId) {
        return ownerRepository.findAllByUnitId(unitId)
                .stream()
                .map(this::toListResponse)
                .toList();
    }

    @Transactional
    public List<BoardMemberResponse> getBoardMembersByAssociation(Long associationId) {
        return ownerRepository.findAllBoardMembersByAssociationId(associationId)
                .stream()
                .map(owner -> {
                    // find the relevant unitOwner link for this association
                    UnitOwner unitOwner = owner.getUnitOwners().stream()
                            .filter(uo -> uo.getUnit().getAssociation().getId().equals(associationId)
                                    && uo.isBoardMember()
                                    && uo.isActive())
                            .findFirst()
                            .orElseThrow();
                    return toBoardMemberResponse(owner, unitOwner);
                })
                .toList();
    }

    @Transactional
    public OwnerListResponseType update(Long id, OwnerUpdateRequest request, Long userId) {
        Owner owner = findOwnerForTenant(id);

        // Email uniqueness check only when email is actually being changed
        if (request.email() != null
                && !request.email().equals(owner.getEmail())
                && ownerRepository.existsByTenantIdAndEmailAndIdNot(owner.getTenantId(), request.email(), id)) {
            throw new OwnerExceptions("Email is already in use by another owner", HttpStatus.CONFLICT);
        }

        Optional.ofNullable(request.firstName()).ifPresent(owner::setFirstName);
        Optional.ofNullable(request.lastName()).ifPresent(owner::setLastName);
        Optional.ofNullable(request.email()).ifPresent(owner::setEmail);
        Optional.ofNullable(request.altEmail()).ifPresent(owner::setAltEmail);
        Optional.ofNullable(request.phone()).ifPresent(owner::setPhone);
        Optional.ofNullable(request.altPhone()).ifPresent(owner::setAltPhone);
        Optional.ofNullable(request.primaryStreet()).ifPresent(owner::setPrimaryStreet);
        Optional.ofNullable(request.primaryCity()).ifPresent(owner::setPrimaryCity);
        Optional.ofNullable(request.primaryState()).ifPresent(owner::setPrimaryState);
        Optional.ofNullable(request.primaryZip()).ifPresent(owner::setPrimaryZip);
        Optional.ofNullable(request.altStreet()).ifPresent(owner::setAltStreet);
        Optional.ofNullable(request.altCity()).ifPresent(owner::setAltCity);
        Optional.ofNullable(request.altState()).ifPresent(owner::setAltState);
        Optional.ofNullable(request.altZip()).ifPresent(owner::setAltZip);

        Owner saved = ownerRepository.save(owner);

        // Board member status and ownership period live on the unit<->owner link,
        // so they are saved here when the edit form sends the unit.
        if (request.unitId() != null) {
            UnitOwner link = unitOwnerRepository.findByUnitIdAndOwnerId(request.unitId(), id)
                    .orElseThrow(() -> new OwnerExceptions("Owner is not linked to this unit", HttpStatus.NOT_FOUND));
            if (request.isBoardMember() != null) {
                if (request.isBoardMember()) {
                    link.setBoardMember(true);
                    link.setDesignation(request.designation());
                    link.setTermStartDate(request.termStartDate());
                    link.setTermEndDate(request.termEndDate());
                } else {
                    link.clearBoardMemberInfo();
                }
            }
            if (request.ownershipStartDate() != null) link.setOwnershipStartDate(request.ownershipStartDate());
            link.setOwnershipEndDate(request.ownershipEndDate());
            if (link.getOwnershipEndDate() != null && link.getOwnershipStartDate() != null
                    && link.getOwnershipEndDate().isBefore(link.getOwnershipStartDate())) {
                throw new OwnerExceptions("Ownership end date cannot be before the start date", HttpStatus.BAD_REQUEST);
            }
            link.validateBoardMemberFields();
            unitOwnerRepository.save(link);
        }
        auditService.log(UPDATE.name(), ENTITY, id, userId);
        log.info("Owner updated: id={}", id);
        return toListResponse(saved);
    }

    @Transactional
    public void delete(Long id, Long userId) {
        Owner owner = findOwnerForTenant(id);
        if (hasTransactions(id)) {
            throw new OwnerExceptions(
                    "This owner has transactions (ledger entries, emails or messages) and cannot be deleted. "
                            + "Use Replace Owner instead; the owner stays on record as a former owner.",
                    HttpStatus.CONFLICT);
        }
        ownerRepository.delete(owner);  // cascades to unit_owners via orphanRemoval
        auditService.log(DELETE.name(), ENTITY, id, userId);
        log.info("Owner deleted: id={}, tenantId={}", id, owner.getTenantId());
    }

    /** Ledger entries on any of the owner's units, or communications sent to the owner. */
    public boolean hasTransactions(Long ownerId) {
        Number ledger = (Number) entityManager.createNativeQuery(
                "SELECT COUNT(*) FROM ledger_entries l WHERE l.unit_id IN "
                        + "(SELECT uo.unit_id FROM unit_owners uo WHERE uo.owner_id = :id)")
                .setParameter("id", ownerId).getSingleResult();
        if (ledger.longValue() > 0) return true;
        Number mail = (Number) entityManager.createNativeQuery(
                "SELECT COUNT(*) FROM communication_mailing_recipients r WHERE r.owner_id = :id")
                .setParameter("id", ownerId).getSingleResult();
        return mail.longValue() > 0;
    }

    public java.util.Map<String, Boolean> transactionStatus(Long ownerId) {
        findOwnerForTenant(ownerId);
        return java.util.Map.of("hasTransactions", hasTransactions(ownerId));
    }

    /**
     * Replace the owner of a unit: the old owner stays on record as a former owner
     * (so ledger, emails and messages keep their history) and a new owner is added.
     */
    @Transactional
    public OwnerListResponseType replaceOwner(Long oldOwnerId, OwnerSaveRequest request, Long userId) {
        Long tenantId = requireTenantId();
        findOwnerForTenant(oldOwnerId);
        UnitOwner oldLink = unitOwnerRepository.findByUnitIdAndOwnerId(request.unitId(), oldOwnerId)
                .orElseThrow(() -> new OwnerExceptions("Owner is not linked to this unit", HttpStatus.NOT_FOUND));
        if (!oldLink.isActive()) {
            throw new OwnerExceptions("This owner has already been replaced", HttpStatus.CONFLICT);
        }
        java.time.LocalDate start = request.ownershipStartDate() != null ? request.ownershipStartDate() : java.time.LocalDate.now();
        oldLink.setActive(false);
        oldLink.setPrimary(false);
        oldLink.setOwnershipEndDate(start);
        unitOwnerRepository.save(oldLink);
        auditService.log(UNIT_UNLINKED.name(), ENTITY, oldOwnerId, userId);
        log.info("Owner {} replaced on unit {} (tenant {})", oldOwnerId, request.unitId(), tenantId);
        return save(request, userId);
    }

    @Transactional
    public void linkOwnerToUnit(Long ownerId, LinkOwnerRequest request, Long userId) {
        Long tenantId = requireTenantId();
        Owner owner = findOwnerForTenant(ownerId);
        Unit unit = findUnitForTenant(request.unitId(), tenantId);

        if (unitOwnerRepository.existsByUnitIdAndOwnerId(unit.getId(), owner.getId())) {
            throw new OwnerExceptions("Owner is already linked to this unit", HttpStatus.CONFLICT);
        }

        UnitOwner unitOwner = UnitOwner.builder()
                .unit(unit)
                .owner(owner)
                .isBoardMember(request.isBoardMember())
                .designation(request.isBoardMember() ? request.designation() : null)
                .build();

        unitOwner.validateBoardMemberFields();
        unitOwnerRepository.save(unitOwner);

        auditService.log(UNIT_LINKED.name(), ENTITY, owner.getId(), userId);
        log.info("Owner {} linked to unit {} by user {}", owner.getId(), unit.getId(), userId);
    }

    @Transactional
    public void updateUnitOwner(Long ownerId, Long unitId, UpdateUnitOwnerRequest request, Long userId) {
        Long tenantId = requireTenantId();
        findOwnerForTenant(ownerId);          // authorization check
        findUnitForTenant(unitId, tenantId);  // authorization check

        UnitOwner unitOwner = unitOwnerRepository.findByUnitIdAndOwnerId(unitId, ownerId)
                .orElseThrow(() -> new OwnerExceptions("Owner is not linked to this unit", HttpStatus.NOT_FOUND));

        if (request.isBoardMember() != null) {
            if (Boolean.FALSE.equals(request.isBoardMember())) {
                unitOwner.clearBoardMemberInfo();  // domain method clears all fields atomically
            } else {
                unitOwner.setBoardMember(true);
                Optional.ofNullable(request.designation()).ifPresent(unitOwner::setDesignation);
                Optional.ofNullable(request.termStartDate()).ifPresent(unitOwner::setTermStartDate);
                Optional.ofNullable(request.termEndDate()).ifPresent(unitOwner::setTermEndDate);
            }
        } else {
            // Board member status unchanged — only update dates/designation if provided
            Optional.ofNullable(request.designation()).ifPresent(unitOwner::setDesignation);
            Optional.ofNullable(request.termStartDate()).ifPresent(unitOwner::setTermStartDate);
            Optional.ofNullable(request.termEndDate()).ifPresent(unitOwner::setTermEndDate);
        }

        unitOwner.validateBoardMemberFields();  // always validate final state before save
        unitOwnerRepository.save(unitOwner);

        auditService.log(UPDATE.name(), ENTITY, ownerId, userId);
        log.info("UnitOwner updated: ownerId={}, unitId={}", ownerId, unitId);
    }

    @Transactional
    public void removeOwnerFromUnit(Long ownerId, Long unitId, Long userId) {
        Long tenantId = requireTenantId();
        findOwnerForTenant(ownerId);          // authorization check
        findUnitForTenant(unitId, tenantId);  // authorization check

        UnitOwner unitOwner = unitOwnerRepository.findByUnitIdAndOwnerId(unitId, ownerId)
                .orElseThrow(() -> new OwnerExceptions("Owner is not linked to this unit", HttpStatus.NOT_FOUND));

        unitOwnerRepository.delete(unitOwner);
        auditService.log(UNIT_UNLINKED.name(), ENTITY, ownerId, userId);
        log.info("Owner {} removed from unit {} by user {}", ownerId, unitId, userId);
    }

    // ── Helpers ────────────────────────────────────────────────────────────────

    private Long requireTenantId() {
        Long tenantId = TenantContext.get();
        if (tenantId == null) {
            throw new OwnerExceptions("Tenant context not found", HttpStatus.BAD_REQUEST);
        }
        return tenantId;
    }

    private Owner findOwnerForTenant(Long ownerId) {
        Owner owner = ownerRepository.findById(ownerId)
                .orElseThrow(() -> new OwnerExceptions("Owner not found", HttpStatus.NOT_FOUND));
        if (!owner.getTenantId().equals(TenantContext.get())) {
            throw new OwnerExceptions("You are not authorized to access this owner", HttpStatus.FORBIDDEN);
        }
        return owner;
    }

    private Unit findUnitForTenant(Long unitId, Long tenantId) {
        Unit unit = unitRepository.findById(unitId)
                .orElseThrow(() -> new OwnerExceptions("Unit not found", HttpStatus.NOT_FOUND));
        if (!unit.getTenantId().equals(tenantId)) {
            throw new OwnerExceptions("You are not authorized to access this unit", HttpStatus.FORBIDDEN);
        }
        return unit;
    }

    private OwnerListResponseType toListResponse(Owner owner) {
        return new OwnerListResponseType(
                owner.getId(),
                owner.getFirstName(),
                owner.getLastName(),
                owner.getEmail(),
                owner.getPhone(),
                owner.getTenantId(),
                null,
                owner.getCreatedAt());
    }

    private OwnerDetailedResponse toDetailedResponse(Owner owner, UnitOwner unitOwner) {
        return new OwnerDetailedResponse(
                owner.getId(),
                owner.getFirstName(),
                owner.getLastName(),
                owner.getPrimaryStreet(),
                owner.getPrimaryCity(),
                owner.getPrimaryState(),
                owner.getPrimaryZip(),
                owner.getAltStreet(),
                owner.getAltCity(),
                owner.getAltState(),
                owner.getAltZip(),
                owner.getEmail(),
                owner.getAltEmail(),
                owner.getPhone(),
                owner.getAltPhone(),
                owner.getTenantId(),
                owner.getCreatedAt(),
                unitOwner.getUnit().getUnitNumber(),
                unitOwner.getUnit().getAssociation().getName(),  // already fetch-joined
                unitOwner.isBoardMember(),
                unitOwner.getDesignation(),
                unitOwner.getTermStartDate(),
                unitOwner.getTermEndDate(),
                unitOwner.getOwnershipStartDate(),
                unitOwner.getOwnershipEndDate());
    }

    private BoardMemberResponse toBoardMemberResponse(Owner owner, UnitOwner unitOwner) {
        return new BoardMemberResponse(
                owner.getId(),
                owner.getFirstName(),
                owner.getLastName(),
                owner.getEmail(),
                owner.getPhone(),
                owner.getTenantId(),
                owner.getCreatedAt(),
                unitOwner.getUnit().getId(),
                unitOwner.getUnit().getUnitNumber(),   // now populated
                unitOwner.getDesignation(),
                unitOwner.getTermStartDate(),
                unitOwner.getTermEndDate());
    }
}
