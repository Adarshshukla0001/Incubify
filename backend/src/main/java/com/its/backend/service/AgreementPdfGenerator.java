package com.its.backend.service;

import com.its.backend.model.Agreement;
import com.its.backend.model.Booking;
import com.its.backend.model.Center;
import com.its.backend.model.Payment;
import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.Rectangle;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import org.springframework.stereotype.Component;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * Builds the agreement PDF with OpenPDF. The built-in Helvetica font has no rupee sign, so amounts are
 * written as "INR 18,000.00". Call inside a transaction (it reads lazy relations).
 */
@Component
public class AgreementPdfGenerator {

    private static final Color BRAND = new Color(5, 120, 87);
    private static final Color LIGHT = new Color(236, 253, 245);
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.ENGLISH);
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm", Locale.ENGLISH);

    private final Font title = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 20, Font.NORMAL, BRAND);
    private final Font heading = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 12, Font.NORMAL, BRAND);
    private final Font bold = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10);
    private final Font body = FontFactory.getFont(FontFactory.HELVETICA, 10);
    private final Font small = FontFactory.getFont(FontFactory.HELVETICA, 8, Font.NORMAL, Color.GRAY);

    /** @param payment the verified payment (may be null if none is found) */
    public byte[] generate(Agreement agreement, Payment payment) {
        Booking booking = agreement.getBooking();
        Center center = booking.getCenter();

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Document document = new Document(PageSize.A4, 50, 50, 50, 50);
        try {
            PdfWriter.getInstance(document, out);
            document.open();

            Paragraph heading1 = new Paragraph("INCUBIFY", title);
            heading1.setAlignment(Element.ALIGN_CENTER);
            document.add(heading1);
            Paragraph heading2 = new Paragraph("Incubation Center Booking Agreement", heading);
            heading2.setAlignment(Element.ALIGN_CENTER);
            heading2.setSpacingAfter(14);
            document.add(heading2);

            PdfPTable meta = table(2);
            row(meta, "Agreement No.", agreement.getAgreementNumber());
            row(meta, "Issued on", agreement.getCreatedAt().format(DATE_TIME));
            row(meta, "Booking ID", booking.getId().toString());
            document.add(meta);

            document.add(section("Parties"));
            PdfPTable parties = table(2);
            row(parties, "Client", booking.getClient().getName() + " (" + booking.getClient().getEmail() + ")");
            String partnerContact = center.getOwnerName() != null ? center.getOwnerName() : center.getOwner().getName();
            row(parties, "Center operator", partnerContact + " (" + center.getOwner().getEmail() + ")");
            document.add(parties);

            document.add(section("Booking details"));
            PdfPTable details = table(2);
            row(details, "Center", center.getName());
            row(details, "Address", center.getAddress() == null ? "-" : center.getAddress());
            row(details, "Plan", booking.getPlan().getLabel());
            row(details, "Start date", date(booking.getStartDate()));
            row(details, "End date", date(booking.getEndDate()));
            row(details, "Duration", booking.getDurationDays() + " days");
            row(details, "Seats", String.valueOf(booking.getSeats()));
            row(details, "Total amount", "INR " + String.format(Locale.US, "%,.2f", booking.getTotalPrice()));
            document.add(details);

            document.add(section("Payment"));
            PdfPTable pay = table(2);
            if (payment != null) {
                row(pay, "Status", "PAID (verified)");
                row(pay, "Order reference", payment.getOrderRef());
                row(pay, "Paid on", payment.getPaidAt() == null ? "-" : payment.getPaidAt().format(DATE_TIME));
                row(pay, "Method", (payment.getCardBrand() == null ? "Card" : payment.getCardBrand())
                        + (payment.getCardLast4() == null ? "" : " ending " + payment.getCardLast4()));
            } else {
                row(pay, "Status", booking.getPaymentStatus().name());
            }
            document.add(pay);

            document.add(section("Terms and conditions"));
            for (String line : agreement.getTermsText().split("\n")) {
                boolean isHeading = line.matches("^\\d+\\..*");
                Paragraph p = new Paragraph(line, isHeading ? bold : body);
                p.setSpacingBefore(isHeading ? 6 : 0);
                p.setSpacingAfter(2);
                document.add(p);
            }

            Paragraph accepted = new Paragraph("Digitally accepted by " + booking.getClient().getName() + " on "
                    + agreement.getClientAcceptedAt().format(DATE_TIME) + ".", bold);
            accepted.setSpacingBefore(16);
            document.add(accepted);

            Paragraph footer = new Paragraph("This is a computer-generated agreement and is valid without a physical "
                    + "signature. Demo project: payments made with test cards are not real transactions.", small);
            footer.setSpacingBefore(18);
            document.add(footer);

            document.close();
        } catch (DocumentException e) {
            throw new IllegalStateException("Could not generate the agreement PDF", e);
        }
        return out.toByteArray();
    }

    // ---------- small layout helpers ----------

    private Paragraph section(String text) {
        Paragraph p = new Paragraph(text, heading);
        p.setSpacingBefore(14);
        p.setSpacingAfter(4);
        return p;
    }

    private PdfPTable table(int columns) {
        PdfPTable t = new PdfPTable(columns);
        t.setWidthPercentage(100);
        try {
            t.setWidths(new float[]{30f, 70f});
        } catch (DocumentException e) {
            throw new IllegalStateException(e);
        }
        return t;
    }

    private void row(PdfPTable table, String label, String value) {
        PdfPCell l = new PdfPCell(new Phrase(label, bold));
        l.setBackgroundColor(LIGHT);
        l.setPadding(5);
        l.setBorder(Rectangle.BOTTOM);
        PdfPCell v = new PdfPCell(new Phrase(value == null ? "-" : value, body));
        v.setPadding(5);
        v.setBorder(Rectangle.BOTTOM);
        table.addCell(l);
        table.addCell(v);
    }

    private String date(LocalDate d) {
        return d == null ? "-" : d.format(DATE);
    }
}
