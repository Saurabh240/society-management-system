package com.gstech.saas.accounting.invoice.service;

import com.gstech.saas.accounting.invoice.dto.InvoiceEmailDraft;
import com.gstech.saas.accounting.invoice.dto.InvoiceEmailRequest;
import com.gstech.saas.accounting.invoice.model.Invoice;
import com.gstech.saas.accounting.invoice.model.InvoiceLineItem;
import com.gstech.saas.accounting.invoice.repository.InvoiceRepository;
import com.gstech.saas.associations.association.model.Association;
import com.gstech.saas.associations.association.repository.AssociationRepository;
import com.gstech.saas.associations.owner.model.Owner;
import com.gstech.saas.associations.owner.repository.UnitOwnerRepository;
import com.gstech.saas.associations.unit.model.Unit;
import com.gstech.saas.associations.unit.repository.UnitRepository;
import com.gstech.saas.platform.tenant.model.Tenant;
import com.gstech.saas.platform.tenant.multitenancy.TenantContext;
import com.gstech.saas.platform.tenant.repository.TenantRepository;
import com.gstech.saas.platform.user.service.MailService;
import com.lowagie.text.*;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Prints an invoice as a PDF and e-mails it to the unit's owners. */
@Service
@RequiredArgsConstructor
public class InvoiceDocumentService {

    private static final DateTimeFormatter US_DATE = DateTimeFormatter.ofPattern("MM/dd/yyyy");

    private final InvoiceRepository invoiceRepository;
    private final UnitRepository unitRepository;
    private final AssociationRepository associationRepository;
    private final UnitOwnerRepository unitOwnerRepository;
    private final TenantRepository tenantRepository;
    private final InvoiceSummaryService summaryService;
    private final MailService mailService;

    public static String number(Invoice i) { return InvoiceNumber.of(i); }

    private Invoice load(Long unitId, Long invoiceId) {
        return invoiceRepository.findById(invoiceId)
                .filter(i -> i.getUnitId().equals(unitId) && TenantContext.get().equals(i.getTenantId()))
                .orElseThrow(() -> new EntityNotFoundException("Invoice not found: " + invoiceId));
    }

    @Transactional(readOnly = true)
    public String fileName(Long unitId, Long invoiceId) {
        return number(load(unitId, invoiceId)) + ".pdf";
    }

    @Transactional(readOnly = true)
    public byte[] pdf(Long unitId, Long invoiceId) {
        Invoice inv = load(unitId, invoiceId);
        Unit unit = unitRepository.findByIdAndTenantId(unitId, TenantContext.get())
                .orElseThrow(() -> new EntityNotFoundException("Unit not found: " + unitId));
        Association assoc = associationRepository.findById(inv.getAssociationId() != null ? inv.getAssociationId()
                : unit.getAssociation().getId()).orElse(null);
        Tenant tenant = tenantRepository.findById(TenantContext.get()).orElse(null);
        InvoiceSummaryService.Summary sum = summaryService.compute(inv);

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Document doc = new Document(PageSize.LETTER, 54, 54, 54, 54);
        try {
            PdfWriter.getInstance(doc, out);
            doc.open();
            Font title = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 20);
            Font bold = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10);
            Font normal = FontFactory.getFont(FontFactory.HELVETICA, 10);

            doc.add(new Paragraph("INVOICE", title));
            doc.add(spacer(14));

            if (tenant != null) {
                doc.add(line(tenant.getName(), normal));
                if (notBlank(tenant.getStreetAddress())) doc.add(line(tenant.getStreetAddress(), normal));
                String cityLine = cityLine(tenant.getCity(), tenant.getState(), tenant.getZipCode());
                if (!cityLine.isBlank()) doc.add(line(cityLine, normal));
            }
            doc.add(spacer(18));

            doc.add(line("Invoice number: " + number(inv), bold));
            doc.add(line("Invoice date: " + date(inv.getInvoiceDate()), normal));
            doc.add(line("Due date: " + date(inv.getDueDate()), normal));
            doc.add(line("Association: " + (assoc == null ? "" : assoc.getName()), normal));
            doc.add(line("Unit: " + unit.getUnitNumber(), normal));
            doc.add(spacer(22));

            PdfPTable items = new PdfPTable(new float[]{5f, 1.2f});
            items.setWidthPercentage(100);
            items.addCell(cell("DESCRIPTION", bold, Element.ALIGN_LEFT, Rectangle.BOTTOM, 8));
            items.addCell(cell("AMOUNT", bold, Element.ALIGN_RIGHT, Rectangle.BOTTOM, 8));
            List<InvoiceLineItem> lis = inv.getLineItems();
            for (int i = 0; i < lis.size(); i++) {
                int border = i == lis.size() - 1 ? Rectangle.BOTTOM : Rectangle.NO_BORDER;
                items.addCell(cell(lis.get(i).getDescription(), normal, Element.ALIGN_LEFT, border, 12));
                items.addCell(cell(money(lis.get(i).getAmount()), normal, Element.ALIGN_RIGHT, border, 12));
            }
            doc.add(items);
            doc.add(spacer(8));

            PdfPTable s = new PdfPTable(new float[]{5f, 1.2f});
            s.setWidthPercentage(100);
            row(s, "Earlier charges", money(sum.earlierCharges()), normal);
            row(s, "Payments received", "-" + money(sum.paymentsReceived()), normal);
            row(s, "Credit before invoice", money(sum.creditBefore()), normal);
            row(s, "This invoice", money(inv.getTotalAmount()), normal);
            row(s, "Balance due", money(sum.balanceDue()), bold);
            doc.add(s);
            doc.add(spacer(6));
            doc.add(line("Status: " + statusLabel(inv), normal));

            if (notBlank(inv.getNotes())) {
                doc.add(spacer(14));
                doc.add(line("Notes: " + inv.getNotes(), normal));
            }
            doc.close();
        } catch (DocumentException e) {
            throw new IllegalStateException("Could not build invoice PDF: " + e.getMessage(), e);
        }
        return out.toByteArray();
    }

    /** Pre-filled values for the "Send by Email" dialog. */
    @Transactional(readOnly = true)
    public InvoiceEmailDraft emailDraft(Long unitId, Long invoiceId) {
        Invoice inv = load(unitId, invoiceId);
        Unit unit = unitRepository.findByIdAndTenantId(unitId, TenantContext.get()).orElseThrow();
        InvoiceSummaryService.Summary sum = summaryService.compute(inv);
        List<InvoiceEmailDraft.Recipient> to = unitOwnerRepository.findActiveByUnitId(unitId).stream()
                .map(uo -> uo.getOwner())
                .filter(o -> notBlank(o.getEmail()))
                .map(o -> new InvoiceEmailDraft.Recipient(name(o), o.getEmail()))
                .collect(Collectors.toMap(InvoiceEmailDraft.Recipient::email, r -> r, (a, b) -> a, java.util.LinkedHashMap::new))
                .values().stream().toList();
        String no = number(inv);
        return new InvoiceEmailDraft(
                to,
                "Invoice " + no + " for Unit " + unit.getUnitNumber(),
                "Please find invoice " + no + " for Unit " + unit.getUnitNumber()
                        + " attached. The account balance was " + money(sum.balanceDue()) + " as of invoice creation.",
                no + ".pdf",
                pdf(unitId, invoiceId).length);
    }

    /** Sends the invoice PDF. Returns the addresses it went to. */
    @Transactional(readOnly = true)
    public List<String> email(Long unitId, Long invoiceId, InvoiceEmailRequest req) {
        Invoice inv = load(unitId, invoiceId);
        InvoiceEmailDraft draft = emailDraft(unitId, invoiceId);
        List<String> emails = req != null && req.to() != null && !req.to().isEmpty()
                ? req.to().stream().filter(e -> e != null && e.contains("@")).map(String::trim).distinct().toList()
                : draft.recipients().stream().map(InvoiceEmailDraft.Recipient::email).toList();
        if (emails.isEmpty()) {
            throw new IllegalStateException("No recipient with an email address. Add an email address to the unit's owner first.");
        }
        String subject = req != null && notBlank(req.subject()) ? req.subject() : draft.subject();
        String body = req != null && notBlank(req.message()) ? req.message() : draft.message();
        byte[] pdf = pdf(unitId, invoiceId);
        for (String e : emails) {
            mailService.sendWithAttachment(e, subject, body, number(inv) + ".pdf", "application/pdf", pdf);
        }
        return emails;
    }

    // ── helpers ────────────────────────────────────────────────────────────────

    private static boolean notBlank(String s) { return s != null && !s.isBlank(); }

    private static String date(java.time.LocalDate d) { return d == null ? "" : d.format(US_DATE); }

    private static String statusLabel(Invoice inv) {
        String n = inv.getStatus() == null ? "UNPAID" : inv.getStatus().name();
        String t = n.replace('_', ' ').toLowerCase();
        return Character.toUpperCase(t.charAt(0)) + t.substring(1);
    }

    private static String money(BigDecimal v) {
        return "$" + (v == null ? BigDecimal.ZERO : v).setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    private static String name(Owner o) {
        return Stream.of(o.getFirstName(), o.getLastName()).filter(s -> s != null && !s.isBlank()).collect(Collectors.joining(" "));
    }

    private static String cityLine(String city, String state, String zip) {
        String cs = Stream.of(city, state).filter(s -> s != null && !s.isBlank()).collect(Collectors.joining(", "));
        return Stream.of(cs, zip).filter(s -> s != null && !s.isBlank()).collect(Collectors.joining(" "));
    }

    private static Paragraph line(String text, Font f) {
        Paragraph p = new Paragraph(text == null ? "" : text, f);
        p.setLeading(15f);
        return p;
    }

    private static Paragraph spacer(float h) {
        Paragraph p = new Paragraph(" ", FontFactory.getFont(FontFactory.HELVETICA, 1));
        p.setLeading(h);
        return p;
    }

    private static PdfPCell cell(String text, Font f, int align, int border, float pad) {
        PdfPCell c = new PdfPCell(new Phrase(text == null ? "" : text, f));
        c.setHorizontalAlignment(align);
        c.setBorder(border);
        c.setBorderWidth(0.6f);
        c.setBorderColor(Color.BLACK);
        c.setPaddingLeft(0);
        c.setPaddingRight(align == Element.ALIGN_RIGHT ? 6 : 0);
        c.setPaddingTop(pad / 2);
        c.setPaddingBottom(pad);
        return c;
    }

    private static void row(PdfPTable t, String label, String value, Font f) {
        t.addCell(cell(label, f, Element.ALIGN_LEFT, Rectangle.NO_BORDER, 5));
        t.addCell(cell(value, f, Element.ALIGN_RIGHT, Rectangle.NO_BORDER, 5));
    }
}
