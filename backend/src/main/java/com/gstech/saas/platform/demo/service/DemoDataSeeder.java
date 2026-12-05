package com.gstech.saas.platform.demo.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Fills a demo tenant with believable sample data: two associations, twelve units,
 * their owners and a few vendors. Everything uses @example.com addresses so nothing
 * sent from the demo can reach a real person.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class DemoDataSeeder {

    private final JdbcTemplate jdbc;

    private record Owner(String first, String last, String phone) {}

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void seed(Long tenantId) {
        Long sunset = association(tenantId, "Sunset Villas HOA", "120 Sunset Blvd", "Austin", "TX", "78701", 6);
        Long lakeview = association(tenantId, "Lakeview Towers", "400 Lake Shore Dr", "Denver", "CO", "80202", 6);

        Owner[] sunsetOwners = {
                new Owner("Emma", "Johnson", "512-555-0101"),
                new Owner("Liam", "Williams", "512-555-0102"),
                new Owner("Olivia", "Brown", "512-555-0103"),
                new Owner("Noah", "Davis", "512-555-0104"),
                new Owner("Ava", "Miller", "512-555-0105"),
                new Owner("Ethan", "Wilson", "512-555-0106"),
        };
        Owner[] lakeOwners = {
                new Owner("Sophia", "Moore", "303-555-0201"),
                new Owner("Mason", "Taylor", "303-555-0202"),
                new Owner("Isabella", "Anderson", "303-555-0203"),
                new Owner("Lucas", "Thomas", "303-555-0204"),
                new Owner("Mia", "Jackson", "303-555-0205"),
        };

        for (int i = 0; i < sunsetOwners.length; i++) {
            unitWithOwner(tenantId, sunset, "10" + (i + 1), "120 Sunset Blvd #10" + (i + 1), "Austin", "TX", "78701",
                    "OWNER_OCCUPIED", sunsetOwners[i], "s" + (i + 1), i == 0);
        }
        for (int i = 0; i < lakeOwners.length; i++) {
            String status = i == 3 ? "RENTED" : "OWNER_OCCUPIED";
            unitWithOwner(tenantId, lakeview, "20" + (i + 1), "400 Lake Shore Dr #20" + (i + 1), "Denver", "CO", "80202",
                    status, lakeOwners[i], "l" + (i + 1), i == 0);
        }
        // one vacant unit without an owner
        jdbc.update("""
                INSERT INTO units (tenant_id, association_id, unit_number, street, city, state, zip_code, occupancy_status, balance, created_at)
                VALUES (?, ?, '206', '400 Lake Shore Dr #206', 'Denver', 'CO', '80202', 'VACANT', 0, NOW())
                """, tenantId, lakeview);

        vendor(tenantId, "Green Thumb Landscaping", "Carlos", "Rivera", "Landscaping", "landscaping");
        vendor(tenantId, "Bright Spark Electric", "Dana", "Lee", "Electrical", "electric");
        vendor(tenantId, "Clear Flow Plumbing", "Sam", "Patel", "Plumbing", "plumbing");

        log.info("[DemoDataSeeder] Sample data created for tenantId={}", tenantId);
    }

    private Long association(Long tenantId, String name, String street, String city, String state, String zip, int units) {
        return jdbc.queryForObject("""
                INSERT INTO associations (tenant_id, name, status, street_address, city, state, zip_code, tax_pending, total_units, created_at, updated_at)
                VALUES (?, ?, 'ACTIVE', ?, ?, ?, ?, false, ?, NOW(), NOW())
                RETURNING id
                """, Long.class, tenantId, name, street, city, state, zip, units);
    }

    private void unitWithOwner(Long tenantId, Long associationId, String unitNumber, String street, String city,
                               String state, String zip, String occupancy, Owner owner, String key, boolean board) {
        Long unitId = jdbc.queryForObject("""
                INSERT INTO units (tenant_id, association_id, unit_number, street, city, state, zip_code, occupancy_status, balance,
                                   renter_first_name, renter_last_name, renter_email, renter_phone, created_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, 0, ?, ?, ?, ?, NOW())
                RETURNING id
                """, Long.class, tenantId, associationId, unitNumber, street, city, state, zip, occupancy,
                "RENTED".equals(occupancy) ? "Riley" : null,
                "RENTED".equals(occupancy) ? "Carter" : null,
                "RENTED".equals(occupancy) ? "riley.carter." + tenantId + "@example.com" : null,
                "RENTED".equals(occupancy) ? "303-555-0299" : null);

        Long ownerId = jdbc.queryForObject("""
                INSERT INTO owners (tenant_id, association_id, first_name, last_name, email, phone,
                                    primary_street, primary_city, primary_state, primary_zip, created_at, updated_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, NOW(), NOW())
                RETURNING id
                """, Long.class, tenantId, associationId, owner.first(), owner.last(),
                (owner.first() + "." + owner.last() + "." + key + "@example.com").toLowerCase(),
                owner.phone(), street, city, state, zip);

        jdbc.update("""
                INSERT INTO unit_owners (tenant_id, unit_id, owner_id, is_board_member, designation, is_active, is_primary, created_at)
                VALUES (?, ?, ?, ?, ?, true, true, NOW())
                """, tenantId, unitId, ownerId, board, board ? "President" : null);
    }

    private void vendor(Long tenantId, String company, String first, String last, String category, String emailKey) {
        jdbc.update("""
                INSERT INTO vendors (tenant_id, first_name, last_name, company_name, service_category, email,
                                     mobile_phone, street, city, state, zip_code, status, created_at)
                VALUES (?, ?, ?, ?, ?, ?, '555-555-0300', '1 Industrial Way', 'Austin', 'TX', '78702', 'ACTIVE', NOW())
                """, tenantId, first, last, company, category, emailKey + "." + tenantId + "@example.com");
    }
}
