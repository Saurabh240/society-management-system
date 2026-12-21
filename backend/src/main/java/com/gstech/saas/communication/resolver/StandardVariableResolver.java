package com.gstech.saas.communication.resolver;

import com.gstech.saas.accounting.invoice.model.Invoice;
import com.gstech.saas.accounting.invoice.model.InvoiceLineItem;
import com.gstech.saas.accounting.invoice.model.InvoicePayment;
import com.gstech.saas.accounting.invoice.repository.InvoicePaymentRepository;
import com.gstech.saas.accounting.invoice.repository.InvoiceRepository;
import com.gstech.saas.associations.association.model.Association;
import com.gstech.saas.associations.association.repository.AssociationRepository;
import com.gstech.saas.associations.owner.model.Owner;
import com.gstech.saas.associations.owner.model.UnitOwner;
import com.gstech.saas.associations.owner.repository.UnitOwnerRepository;
import com.gstech.saas.associations.unit.model.Unit;
import com.gstech.saas.associations.vendor.model.Vendor;
import com.gstech.saas.associations.vendor.repository.VendorRepository;
import com.gstech.saas.communication.model.Delivery;
import com.gstech.saas.communication.model.Message;
import com.gstech.saas.platform.tenant.model.Tenant;
import com.gstech.saas.platform.tenant.repository.TenantRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Injects the "Dynamic variables" of the template editor:
 *   OWNER_*, UNIT_*, STATEMENT_BALANCE, ASSOCIATION_*, VENDOR_*, billing/payment fields and
 *   general date / company fields, written as {{OWNER_FIRST_NAME}} etc.
 * Values are filled per recipient (owner → their unit → the association; or the vendor).
 * Variables with no data resolve to an empty string so a raw placeholder never reaches an inbox.
 * The legacy {{ownerName}} style keys keep working through the other resolvers.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class StandardVariableResolver implements VariableResolver {

    private static final DateTimeFormatter US_DATE = DateTimeFormatter.ofPattern("MM/dd/yyyy");

    private final UnitOwnerRepository unitOwnerRepository;
    private final VendorRepository vendorRepository;
    private final AssociationRepository associationRepository;
    private final TenantRepository tenantRepository;
    private final InvoiceRepository invoiceRepository;
    private final InvoicePaymentRepository invoicePaymentRepository;

    @Override
    @Transactional(readOnly = true)
    public Map<String, String> resolve(Delivery delivery, Message message) {
        Map<String, String> v = new HashMap<>();
        for (String k : KEYS) v.put(k, "");

        LocalDate today = LocalDate.now();
        v.put("CURRENT_DATE", today.format(US_DATE));
        v.put("CURRENT_MONTH", String.valueOf(today.getMonthValue()));
        v.put("CURRENT_MONTH_NAME", today.getMonth().getDisplayName(java.time.format.TextStyle.FULL, Locale.ENGLISH));
        v.put("CURRENT_YEAR", String.valueOf(today.getYear()));

        try {
            Long associationId = message.getAssociationId();
            Unit unit = null;

            if (delivery.getOwnerId() != null) {
                List<UnitOwner> links = unitOwnerRepository.findByOwnerId(delivery.getOwnerId());
                Long finalAssociationId = associationId;
                UnitOwner chosen = links.stream()
                        .filter(uo -> finalAssociationId == null || (uo.getUnit() != null && uo.getUnit().getAssociation() != null
                                && finalAssociationId.equals(uo.getUnit().getAssociation().getId())))
                        .sorted(Comparator.comparing(UnitOwner::isActive).reversed())
                        .findFirst().orElse(links.stream().findFirst().orElse(null));
                if (chosen != null) {
                    Owner o = chosen.getOwner();
                    unit = chosen.getUnit();
                    v.put("OWNER_FIRST_NAME", s(o.getFirstName()));
                    v.put("OWNER_LAST_NAME", s(o.getLastName()));
                    v.put("OWNER_FULL_NAME", join(" ", o.getFirstName(), o.getLastName()));
                    v.put("OWNER_EMAIL", s(o.getEmail()));
                    v.put("OWNER_PHONE", phone(o.getPhone()));
                    v.put("OWNER_MAILING_ADDRESS", address(o.getPrimaryStreet(), o.getPrimaryCity(), o.getPrimaryState(), o.getPrimaryZip()));
                }
            }

            if (unit != null) {
                v.put("UNIT_NUMBER", s(unit.getUnitNumber()));
                v.put("UNIT_ADDRESS", s(unit.getStreet()));
                v.put("UNIT_CITY", s(unit.getCity()));
                v.put("UNIT_STATE", s(unit.getState()));
                v.put("UNIT_ZIP_CODE", s(unit.getZipCode()));
                BigDecimal bal = unit.getBalance() == null ? BigDecimal.ZERO : unit.getBalance();
                v.put("STATEMENT_BALANCE", "$" + bal.setScale(2, java.math.RoundingMode.HALF_UP).toPlainString());
                if (associationId == null && unit.getAssociation() != null) associationId = unit.getAssociation().getId();
                fillBilling(v, unit.getId(), message.getTenantId());
            }

            if (associationId != null) {
                Association a = associationRepository.findById(associationId).orElse(null);
                if (a != null) {
                    v.put("ASSOCIATION_NAME", s(a.getName()));
                    v.put("ASSOCIATION_ADDRESS", address(a.getStreetAddress(), a.getCity(), a.getState(), a.getZipCode()));
                }
            }

            if (delivery.getVendorId() != null) {
                Vendor ven = vendorRepository.findById(delivery.getVendorId()).orElse(null);
                if (ven != null) {
                    v.put("VENDOR_FIRST_NAME", s(ven.getFirstName()));
                    v.put("VENDOR_LAST_NAME", s(ven.getLastName()));
                    v.put("VENDOR_CONTACT_NAME", join(" ", ven.getFirstName(), ven.getLastName()));
                    v.put("VENDOR_COMPANY_NAME", s(ven.getCompanyName()));
                    v.put("VENDOR_EMAIL", s(ven.getEmail()));
                    v.put("VENDOR_PHONE", phone(ven.getMobilePhone() != null ? ven.getMobilePhone() : ven.getWorkPhone()));
                    v.put("VENDOR_ADDRESS", address(ven.getStreet(), ven.getCity(), ven.getState(), ven.getZipCode()));
                }
            }

            if (message.getTenantId() != null) {
                Tenant t = tenantRepository.findById(message.getTenantId()).orElse(null);
                if (t != null) {
                    v.put("COMPANY_NAME", s(t.getName()));
                    v.put("COMPANY_ADDRESS", address(t.getStreetAddress(), t.getCity(), t.getState(), t.getZipCode()));
                }
            }
        } catch (Exception ex) {
            log.warn("[StandardVariableResolver] could not resolve variables for deliveryId={}: {}", delivery.getId(), ex.getMessage());
        }
        return v;
    }

    /** Latest invoice of the unit (open ones first) and its latest payment. */
    private void fillBilling(Map<String, String> v, Long unitId, Long tenantId) {
        if (unitId == null || tenantId == null) return;
        List<Invoice> invoices = invoiceRepository.findByUnitIdAndTenantIdOrderByInvoiceDateDesc(unitId, tenantId);
        if (invoices.isEmpty()) return;
        Invoice inv = invoices.stream()
                .filter(i -> i.getTotalAmount().compareTo(i.getAmountPaid() == null ? BigDecimal.ZERO : i.getAmountPaid()) > 0)
                .findFirst().orElse(invoices.get(0));
        BigDecimal paid = inv.getAmountPaid() == null ? BigDecimal.ZERO : inv.getAmountPaid();
        v.put("INVOICE_NUMBER", com.gstech.saas.accounting.invoice.service.InvoiceNumber.of(inv));
        v.put("INVOICE_DATE", inv.getInvoiceDate() == null ? "" : inv.getInvoiceDate().format(US_DATE));
        v.put("DUE_DATE", inv.getDueDate() == null ? "" : inv.getDueDate().format(US_DATE));
        v.put("AMOUNT_DUE", "$" + inv.getTotalAmount().subtract(paid).setScale(2, java.math.RoundingMode.HALF_UP).toPlainString());
        v.put("NOTES", s(inv.getNotes()));
        v.put("LINE_ITEMS", inv.getLineItems().stream()
                .map((InvoiceLineItem li) -> s(li.getDescription()) + ": $" + li.getAmount().setScale(2, java.math.RoundingMode.HALF_UP).toPlainString())
                .collect(Collectors.joining("\n")));

        List<InvoicePayment> payments = invoicePaymentRepository.findByInvoiceIdOrderByPaymentDateDescIdDesc(inv.getId());
        if (payments.isEmpty()) {
            // fall back to the most recent payment on any invoice of the unit
            for (Invoice i : invoices) {
                payments = invoicePaymentRepository.findByInvoiceIdOrderByPaymentDateDescIdDesc(i.getId());
                if (!payments.isEmpty()) break;
            }
        }
        if (!payments.isEmpty()) {
            InvoicePayment p = payments.get(0);
            v.put("PAYMENT_AMOUNT", "$" + p.getAmount().setScale(2, java.math.RoundingMode.HALF_UP).toPlainString());
            v.put("PAYMENT_DATE", p.getPaymentDate() == null ? "" : p.getPaymentDate().format(US_DATE));
            v.put("PAYMENT_REFERENCE", s(p.getMemo()));
            v.put("PAYMENT_METHOD", "");
        }
    }

    public static final List<String> KEYS = List.of(
            "OWNER_FIRST_NAME", "OWNER_LAST_NAME", "OWNER_FULL_NAME", "OWNER_EMAIL", "OWNER_PHONE", "OWNER_MAILING_ADDRESS",
            "UNIT_NUMBER", "UNIT_ADDRESS", "UNIT_CITY", "UNIT_STATE", "UNIT_ZIP_CODE", "STATEMENT_BALANCE",
            "ASSOCIATION_NAME", "ASSOCIATION_ADDRESS",
            "VENDOR_FIRST_NAME", "VENDOR_LAST_NAME", "VENDOR_CONTACT_NAME", "VENDOR_COMPANY_NAME",
            "VENDOR_EMAIL", "VENDOR_PHONE", "VENDOR_ADDRESS",
            "INVOICE_NUMBER", "INVOICE_DATE", "DUE_DATE", "AMOUNT_DUE", "LINE_ITEMS", "NOTES",
            "PAYMENT_AMOUNT", "PAYMENT_DATE", "PAYMENT_METHOD", "PAYMENT_REFERENCE",
            "CURRENT_DATE", "CURRENT_MONTH", "CURRENT_MONTH_NAME", "CURRENT_YEAR", "COMPANY_NAME", "COMPANY_ADDRESS");

    private static String s(String x) { return x == null ? "" : x; }

    private static String phone(String digits) {
        if (digits == null) return "";
        String d = digits.replaceAll("\\D", "");
        return d.length() == 10 ? "(" + d.substring(0, 3) + ") " + d.substring(3, 6) + "-" + d.substring(6) : digits;
    }

    private static String join(String sep, String... parts) {
        return Stream.of(parts).filter(p -> p != null && !p.isBlank()).collect(Collectors.joining(sep));
    }

    private static String address(String street, String city, String state, String zip) {
        String cityLine = join(" ", join(", ", city, state), zip);
        return join(", ", street, cityLine);
    }
}
