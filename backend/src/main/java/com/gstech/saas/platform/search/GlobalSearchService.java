package com.gstech.saas.platform.search;

import com.gstech.saas.accounting.bills.model.Bill;
import com.gstech.saas.associations.association.model.Association;
import com.gstech.saas.associations.owner.model.Owner;
import com.gstech.saas.associations.owner.model.UnitOwner;
import com.gstech.saas.associations.unit.model.Unit;
import com.gstech.saas.associations.vendor.model.Vendor;
import com.gstech.saas.platform.subscription.service.SubscriptionService;
import com.gstech.saas.platform.tenant.multitenancy.TenantContext;
import com.gstech.saas.tasks.model.Task;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Header search: associations, units, owners, vendors, bills and tasks of the current tenant. */
@Service
@RequiredArgsConstructor
public class GlobalSearchService {

    public record Hit(String type, Long id, Long associationId, String title, String subtitle, String detail) {}
    public record Group(String key, String label, List<Hit> hits) {}
    public record Result(String query, int total, List<Group> groups) {}

    private static final int PER_GROUP = 5;

    @PersistenceContext
    private EntityManager em;

    private final SubscriptionService subscriptionService;

    @Transactional(readOnly = true)
    public Result search(String raw) {
        String term = raw == null ? "" : raw.trim().toLowerCase();
        if (term.length() < 2) return new Result(term, 0, List.of());
        String q = "%" + term.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
        Long tenantId = TenantContext.get();
        Set<String> disabled = tenantId == null || tenantId == 0L ? Set.of() : subscriptionService.getDisabledModules(tenantId);

        List<Group> groups = new ArrayList<>();
        if (!disabled.contains("associations")) {
            add(groups, "units", "Units and owners", unitsAndOwners(tenantId, q));
            add(groups, "associations", "Associations", associations(tenantId, q));
        }
        if (!disabled.contains("maintenance")) add(groups, "vendors", "Vendors", vendors(tenantId, q));
        if (!disabled.contains("accounting")) add(groups, "bills", "Bills", bills(tenantId, q));
        if (!disabled.contains("tasks")) add(groups, "tasks", "Tasks", tasks(tenantId, q));

        int total = groups.stream().mapToInt(g -> g.hits().size()).sum();
        return new Result(term, total, groups);
    }

    private static void add(List<Group> groups, String key, String label, List<Hit> hits) {
        if (!hits.isEmpty()) groups.add(new Group(key, label, hits));
    }

    private static String join(String sep, String... parts) {
        return Stream.of(parts).filter(s -> s != null && !s.isBlank()).collect(Collectors.joining(sep));
    }

    private List<Hit> associations(Long tenantId, String q) {
        List<Association> list = em.createQuery("""
                select a from Association a where a.tenantId = :t and (
                  lower(a.name) like :q escape '\\' or lower(a.city) like :q escape '\\'
                  or lower(a.streetAddress) like :q escape '\\' or a.zipCode like :q escape '\\')
                order by a.name""", Association.class)
                .setParameter("t", tenantId).setParameter("q", q).setMaxResults(PER_GROUP).getResultList();
        return list.stream().map(a -> new Hit("association", a.getId(), a.getId(), a.getName(),
                join(", ", a.getStreetAddress(), a.getCity(), a.getState()),
                a.getTotalUnits() == null ? null : a.getTotalUnits() + " units")).toList();
    }

    private List<Hit> unitsAndOwners(Long tenantId, String q) {
        List<Unit> units = em.createQuery("""
                select u from Unit u join u.association a where u.tenantId = :t and (
                  lower(u.unitNumber) like :q escape '\\' or lower(u.street) like :q escape '\\'
                  or lower(u.city) like :q escape '\\' or lower(a.name) like :q escape '\\'
                  or exists (select 1 from UnitOwner uo join uo.owner o
                             where uo.unit = u and uo.isActive = true and (
                               lower(concat(o.firstName, ' ', o.lastName)) like :q escape '\\'
                               or lower(o.email) like :q escape '\\' or lower(o.phone) like :q escape '\\')))
                order by a.name, u.unitNumber""", Unit.class)
                .setParameter("t", tenantId).setParameter("q", q).setMaxResults(PER_GROUP).getResultList();

        Map<Long, List<String>> ownerNames = new HashMap<>();
        if (!units.isEmpty()) {
            List<UnitOwner> links = em.createQuery("""
                    select uo from UnitOwner uo join fetch uo.owner
                    where uo.tenantId = :t and uo.isActive = true and uo.unit.id in :ids""", UnitOwner.class)
                    .setParameter("t", tenantId)
                    .setParameter("ids", units.stream().map(Unit::getId).toList()).getResultList();
            for (UnitOwner uo : links) {
                ownerNames.computeIfAbsent(uo.getUnit().getId(), k -> new ArrayList<>())
                        .add(join(" ", uo.getOwner().getFirstName(), uo.getOwner().getLastName()));
            }
        }
        List<Hit> hits = new ArrayList<>();
        for (Unit u : units) {
            List<String> owners = ownerNames.getOrDefault(u.getId(), List.of());
            hits.add(new Hit("unit", u.getId(), u.getAssociation().getId(), "Unit " + u.getUnitNumber(),
                    u.getAssociation().getName(),
                    join(" · ", owners.isEmpty() ? "No owner" : String.join(", ", owners),
                            join(", ", u.getStreet(), u.getCity()))));
        }

        // Owners that matched but whose units were not already listed
        List<Owner> owners = em.createQuery("""
                select o from Owner o where o.tenantId = :t and (
                  lower(concat(o.firstName, ' ', o.lastName)) like :q escape '\\'
                  or lower(o.email) like :q escape '\\' or lower(o.phone) like :q escape '\\')
                order by o.lastName, o.firstName""", Owner.class)
                .setParameter("t", tenantId).setParameter("q", q).setMaxResults(PER_GROUP).getResultList();
        for (Owner o : owners) {
            hits.add(new Hit("owner", o.getId(), null, join(" ", o.getFirstName(), o.getLastName()),
                    "Owner", join(" · ", o.getEmail(), o.getPhone())));
        }
        return hits;
    }

    private List<Hit> vendors(Long tenantId, String q) {
        List<Vendor> list = em.createQuery("""
                select v from Vendor v where v.tenantId = :t and (
                  lower(v.companyName) like :q escape '\\'
                  or lower(concat(coalesce(v.firstName, ''), ' ', coalesce(v.lastName, ''))) like :q escape '\\'
                  or lower(v.email) like :q escape '\\' or lower(v.serviceCategory) like :q escape '\\')
                order by v.companyName""", Vendor.class)
                .setParameter("t", tenantId).setParameter("q", q).setMaxResults(PER_GROUP).getResultList();
        return list.stream().map(v -> new Hit("vendor", v.getId(), null, vendorName(v),
                v.getServiceCategory(), join(" · ", v.getEmail(), v.getMobilePhone()))).toList();
    }

    private static String vendorName(Vendor v) {
        String company = v.getCompanyName();
        return company != null && !company.isBlank() ? company : join(" ", v.getFirstName(), v.getLastName());
    }

    private List<Hit> bills(Long tenantId, String q) {
        List<Long> vendorIds = em.createQuery("""
                select v.id from Vendor v where v.tenantId = :t and (
                  lower(v.companyName) like :q escape '\\'
                  or lower(concat(coalesce(v.firstName, ''), ' ', coalesce(v.lastName, ''))) like :q escape '\\')""", Long.class)
                .setParameter("t", tenantId).setParameter("q", q).getResultList();
        List<Bill> list = em.createQuery("""
                select b from Bill b where b.tenantId = :t and (
                  lower(b.billNumber) like :q escape '\\' or lower(b.memo) like :q escape '\\'
                  or b.vendorId in :vids)
                order by b.issueDate desc""", Bill.class)
                .setParameter("t", tenantId).setParameter("q", q)
                .setParameter("vids", vendorIds.isEmpty() ? List.of(-1L) : vendorIds)
                .setMaxResults(PER_GROUP).getResultList();
        Map<Long, String> names = new HashMap<>();
        if (!list.isEmpty()) {
            em.createQuery("select v from Vendor v where v.tenantId = :t and v.id in :ids", Vendor.class)
                    .setParameter("t", tenantId)
                    .setParameter("ids", list.stream().map(Bill::getVendorId).filter(Objects::nonNull).distinct().toList())
                    .getResultList().forEach(v -> names.put(v.getId(), vendorName(v)));
        }
        return list.stream().map(b -> new Hit("bill", b.getId(), b.getAssociationId(),
                "Bill " + (b.getBillNumber() == null || b.getBillNumber().isBlank() ? "#" + b.getId() : b.getBillNumber()),
                names.get(b.getVendorId()),
                join(" · ", b.getStatus() == null ? null : b.getStatus().name(),
                        b.getTotalAmount() == null ? null : "$" + b.getTotalAmount().setScale(2, java.math.RoundingMode.HALF_UP),
                        b.getDueDate() == null ? null : "due " + b.getDueDate()))).toList();
    }

    private List<Hit> tasks(Long tenantId, String q) {
        List<Task> list = em.createQuery("""
                select t from Task t where t.tenantId = :t and (
                  lower(t.title) like :q escape '\\' or lower(t.description) like :q escape '\\')
                order by t.id desc""", Task.class)
                .setParameter("t", tenantId).setParameter("q", q).setMaxResults(PER_GROUP).getResultList();
        return list.stream().map(t -> new Hit("task", t.getId(), null, t.getTitle(),
                t.getStatus() == null ? null : t.getStatus().name(), null)).toList();
    }
}
