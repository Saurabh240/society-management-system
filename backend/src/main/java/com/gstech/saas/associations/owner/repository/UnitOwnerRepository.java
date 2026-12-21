package com.gstech.saas.associations.owner.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.gstech.saas.associations.owner.model.UnitOwner;

@Repository
public interface UnitOwnerRepository extends JpaRepository<UnitOwner, Long> {

    boolean existsByUnitIdAndOwnerId(Long unitId, Long ownerId);

    /** A unit is "Active" when it has at least one current owner. */
    @Query("SELECT uo FROM UnitOwner uo JOIN FETCH uo.owner WHERE uo.unit.id = :unitId AND uo.isActive = true")
    List<UnitOwner> findActiveByUnitId(@Param("unitId") Long unitId);

    @Query("SELECT COUNT(uo) > 0 FROM UnitOwner uo WHERE uo.unit.id = :unitId AND uo.isActive = true")
    boolean unitHasActiveOwner(@Param("unitId") Long unitId);

    @Query("SELECT COUNT(uo) > 0 FROM UnitOwner uo WHERE uo.unit.id = :unitId")
    boolean unitHasAnyOwner(@Param("unitId") Long unitId);

    Optional<UnitOwner> findByUnitIdAndOwnerId(Long unitId, Long ownerId);

    // Used when deleting an owner — fetch all links to check/clean up
    List<UnitOwner> findByOwnerId(Long ownerId);

    // Used in get() to load the link with both sides in one query
    @Query("""
        SELECT uo FROM UnitOwner uo
        JOIN FETCH uo.unit u
        JOIN FETCH u.association
        WHERE uo.unit.id = :unitId
        AND uo.owner.id = :ownerId
    """)
    Optional<UnitOwner> findActiveWithUnitAndAssociation(
            @Param("unitId") Long unitId,
            @Param("ownerId") Long ownerId
    );

    // Used by ALL_OWNERS
    @Query("""
            SELECT uo
              FROM UnitOwner uo
              JOIN FETCH uo.unit u
              JOIN FETCH uo.owner o
              JOIN u.association a
             WHERE a.id = :associationId
               AND uo.isActive = true
             ORDER BY u.unitNumber ASC, o.lastName ASC
            """)
    List<UnitOwner> findActiveOwnersByAssociationId(@Param("associationId") Long associationId);

    // Used by specific ownerIds selection
    @Query("""
    SELECT uo FROM UnitOwner uo
    JOIN FETCH uo.unit u
    JOIN FETCH uo.owner o
    WHERE uo.owner.id IN :ownerIds
      AND uo.isActive = true
    """)
    List<UnitOwner> findActiveOwnersByOwnerIds(@Param("ownerIds") List<Long> ownerIds);

    // Used by BOARD_MEMBERS
    @Query("""
    SELECT uo FROM UnitOwner uo
    JOIN FETCH uo.unit u
    JOIN FETCH uo.owner o
    JOIN u.association a
    WHERE a.id = :associationId
      AND uo.isActive = true
      AND uo.isBoardMember = true
    """)
    List<UnitOwner> findBoardMembersByAssociationId(@Param("associationId") Long associationId);
}