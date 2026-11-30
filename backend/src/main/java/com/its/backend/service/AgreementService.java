package com.its.backend.service;

import com.its.backend.dto.AgreementDto;
import com.its.backend.enums.PaymentStatus;
import com.its.backend.exception.ForbiddenException;
import com.its.backend.exception.ResourceNotFoundException;
import com.its.backend.model.Agreement;
import com.its.backend.model.Booking;
import com.its.backend.model.Payment;
import com.its.backend.repository.AgreementRepository;
import com.its.backend.repository.PaymentRepository;
import com.its.backend.security.AuthUser;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AgreementService {

    /** A rendered PDF plus a safe download name. */
    public record PdfFile(String fileName, byte[] content) {
    }

    private final AgreementRepository agreementRepository;
    private final PaymentRepository paymentRepository;
    private final AgreementPdfGenerator pdfGenerator;

    /** Creates the agreement once per booking (calling it again returns the existing one). */
    @Transactional
    public Agreement createForBooking(Booking booking, LocalDateTime acceptedAt) {
        return agreementRepository.findByBooking_Id(booking.getId()).orElseGet(() ->
                agreementRepository.save(Agreement.builder()
                        .booking(booking)
                        .agreementNumber(newAgreementNumber())
                        .termsText(AgreementTerms.TEXT)
                        .clientAcceptedAt(acceptedAt)
                        .build()));
    }

    public AgreementDto getForBooking(UUID bookingId, AuthUser me) {
        return AgreementDto.from(loadAuthorized(bookingId, me));
    }

    public PdfFile renderPdf(UUID bookingId, AuthUser me) {
        Agreement agreement = loadAuthorized(bookingId, me);
        Payment paid = paymentRepository.findByBooking_IdOrderByCreatedAtDesc(bookingId).stream()
                .filter(p -> p.getStatus() == PaymentStatus.SUCCESS).findFirst().orElse(null);
        byte[] bytes = pdfGenerator.generate(agreement, paid);
        return new PdfFile(agreement.getAgreementNumber() + ".pdf", bytes);
    }

    /** Client of the booking, owner of the center, or admin. */
    private Agreement loadAuthorized(UUID bookingId, AuthUser me) {
        Agreement agreement = agreementRepository.findByBooking_Id(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Agreement is not available for this booking yet"));
        Booking booking = agreement.getBooking();
        boolean allowed = me.isAdmin() || booking.getClient().getId().equals(me.id())
                || booking.getCenter().getOwner().getId().equals(me.id());
        if (!allowed) {
            throw new ForbiddenException("You are not allowed to view this agreement");
        }
        return agreement;
    }

    private String newAgreementNumber() {
        String day = LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE);
        String random = UUID.randomUUID().toString().replace("-", "").substring(0, 6).toUpperCase();
        return "AGR-" + day + "-" + random;
    }
}
