package com.its.backend.service;

/** Standard terms copied into every agreement at the moment the client accepts them. */
public final class AgreementTerms {

    private AgreementTerms() {
    }

    public static final String TEXT = String.join("\n",
            "1. Booking and Payment",
            "The client reserves the incubation center named in this agreement for the period stated above. "
                    + "The booking becomes binding only after the payment has been verified by Incubify.",
            "2. Exclusive Allocation",
            "The center is allotted exclusively to the client for the agreed period. Incubify prevents overlapping "
                    + "bookings of the same center; the allotment is not transferable.",
            "3. Duration and Renewal",
            "The agreement runs for the plan selected (Monthly, Quarterly, Half-Yearly or Yearly). "
                    + "Renewal is subject to availability and payment of the applicable fees.",
            "4. Cancellation",
            "An unpaid reservation can be cancelled at any time. After the seat is confirmed, cancellation and "
                    + "refunds are subject to the individual policy of the incubation center.",
            "5. Code of Conduct",
            "The client must follow the rules and regulations of the center. A serious violation may lead to "
                    + "cancellation of the booking without refund.",
            "6. Role of Incubify and Limitation of Liability",
            "Incubify is a platform that connects startups with incubation centers. Incubify is not liable for "
                    + "disputes arising from the services provided by a center.",
            "7. Digital Acceptance",
            "The client accepted these terms electronically on the date shown in this document. "
                    + "No physical signature is required.");
}
