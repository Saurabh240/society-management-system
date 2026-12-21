package com.gstech.saas.associations.unit.service;

import com.gstech.saas.associations.owner.repository.UnitOwnerRepository;
import com.gstech.saas.platform.exception.UnitExceptions;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

/** A unit is Active only while it has at least one current owner; ledger entries need an Active unit. */
@Component
@RequiredArgsConstructor
public class UnitStatusGuard {

    private final UnitOwnerRepository unitOwnerRepository;

    public void requireActive(Long unitId) {
        if (!unitOwnerRepository.unitHasActiveOwner(unitId)) {
            throw new UnitExceptions(
                    "This unit is inactive because it has no owner. Add an owner before recording ledger transactions.",
                    HttpStatus.CONFLICT);
        }
    }
}
