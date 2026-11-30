package com.its.backend.controller;

import com.its.backend.dto.AgreementDto;
import com.its.backend.security.AuthUser;
import com.its.backend.service.AgreementService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/agreements")
@RequiredArgsConstructor
public class AgreementController {

    private final AgreementService agreementService;

    @GetMapping("/booking/{bookingId}")
    public AgreementDto getAgreement(@PathVariable UUID bookingId, @AuthenticationPrincipal AuthUser me) {
        return agreementService.getForBooking(bookingId, me);
    }

    @GetMapping("/booking/{bookingId}/pdf")
    public ResponseEntity<byte[]> downloadPdf(@PathVariable UUID bookingId, @AuthenticationPrincipal AuthUser me) {
        AgreementService.PdfFile pdf = agreementService.renderPdf(bookingId, me);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(pdf.fileName()).build().toString())
                .body(pdf.content());
    }
}
