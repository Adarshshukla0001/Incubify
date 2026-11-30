package com.its.backend.service;

import com.its.backend.dto.CenterRequestDto;
import com.its.backend.dto.SubmitCenterRequest;
import com.its.backend.enums.CenterStatus;
import com.its.backend.enums.NotificationType;
import com.its.backend.enums.RequestStatus;
import com.its.backend.exception.BadRequestException;
import com.its.backend.exception.ConflictException;
import com.its.backend.exception.ForbiddenException;
import com.its.backend.exception.ResourceNotFoundException;
import com.its.backend.exception.UnauthorizedException;
import com.its.backend.model.Center;
import com.its.backend.model.CenterRequest;
import com.its.backend.model.User;
import com.its.backend.repository.CenterRepository;
import com.its.backend.repository.CenterRequestRepository;
import com.its.backend.repository.UserRepository;
import com.its.backend.security.AuthUser;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.EnumSet;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CenterRequestService {

    private final CenterRequestRepository requestRepository;
    private final CenterRepository centerRepository;
    private final UserRepository userRepository;
    private final NotificationService notificationService;

    @Transactional
    public CenterRequestDto createRequest(UUID centerId, AuthUser me, SubmitCenterRequest form) {
        User client = userRepository.findById(me.id()).orElseThrow(() -> new UnauthorizedException("Unauthorized"));
        Center center = centerRepository.findById(centerId)
                .orElseThrow(() -> new ResourceNotFoundException("Center not found"));

        if (center.getStatus() != CenterStatus.APPROVED) {
            throw new BadRequestException("Center is not open for requests");
        }
        if (requestRepository.existsByClient_IdAndCenter_IdAndStatusIn(client.getId(), centerId,
                EnumSet.of(RequestStatus.PENDING, RequestStatus.APPROVED))) {
            throw new ConflictException("Request already submitted for this center");
        }

        CenterRequest request = CenterRequest.builder()
                .center(center)
                .client(client)
                .note(Texts.clean(form.note()))
                .status(RequestStatus.PENDING)
                .startupName(form.startupName().trim())
                .industry(form.industry().trim())
                .startupDescription(form.startupDescription().trim())
                .teamSize(form.teamSize())
                .seatsRequired(form.seatsRequired())
                .duration(form.duration())
                .preferredJoiningDate(form.preferredJoiningDate())
                .additionalRequirements(Texts.clean(form.additionalRequirements()))
                .build();
        CenterRequest saved = requestRepository.save(request);
        notificationService.notify(center.getOwner(), NotificationType.REQUEST_RECEIVED, "New booking request",
                client.getName() + " (" + saved.getStartupName() + ") applied for " + center.getName() + ".",
                "/partner/requests");
        return CenterRequestDto.from(saved);
    }

    public List<CenterRequestDto> getMyRequests(AuthUser me) {
        return requestRepository.findByClient_IdOrderByCreatedAtDesc(me.id()).stream()
                .map(CenterRequestDto::from).toList();
    }

    /** Requests for one center: only that center's owner or an admin. */
    public List<CenterRequestDto> getCenterRequests(UUID centerId, AuthUser me) {
        Center center = centerRepository.findById(centerId)
                .orElseThrow(() -> new ResourceNotFoundException("Center not found"));
        if (!me.isAdmin() && !center.getOwner().getId().equals(me.id())) {
            throw new ForbiddenException("You can only view requests for your own centers");
        }
        return requestRepository.findByCenter_IdOrderByCreatedAtDesc(centerId).stream()
                .map(CenterRequestDto::from).toList();
    }

    public List<CenterRequestDto> getAllRequestsForPartner(AuthUser me) {
        return requestRepository.findByCenter_Owner_IdOrderByCreatedAtDesc(me.id()).stream()
                .map(CenterRequestDto::from).toList();
    }

    @Transactional
    public CenterRequestDto approveRequest(UUID requestId, AuthUser me) {
        CenterRequest request = loadOwnedByPartner(requestId, me);
        requirePending(request, "approved");
        request.setStatus(RequestStatus.APPROVED);
        CenterRequest saved = requestRepository.save(request);
        notificationService.notify(saved.getClient(), NotificationType.REQUEST_APPROVED, "Request approved",
                "Your request for " + saved.getCenter().getName() + " was approved. Complete the payment to confirm your seat.",
                "/client/approved");
        return CenterRequestDto.from(saved);
    }

    @Transactional
    public CenterRequestDto rejectRequest(UUID requestId, AuthUser me) {
        CenterRequest request = loadOwnedByPartner(requestId, me);
        requirePending(request, "rejected");
        request.setStatus(RequestStatus.REJECTED);
        CenterRequest saved = requestRepository.save(request);
        notificationService.notify(saved.getClient(), NotificationType.REQUEST_REJECTED, "Request rejected",
                "Your request for " + saved.getCenter().getName() + " was not accepted. You can apply to another center.",
                "/client/requests");
        return CenterRequestDto.from(saved);
    }

    @Transactional
    public CenterRequestDto cancelRequest(UUID requestId, AuthUser me) {
        CenterRequest request = requestRepository.findById(requestId)
                .orElseThrow(() -> new ResourceNotFoundException("Request not found"));
        if (!request.getClient().getId().equals(me.id())) {
            throw new ForbiddenException("You can only cancel your own requests");
        }
        if (request.getStatus() != RequestStatus.PENDING && request.getStatus() != RequestStatus.APPROVED) {
            throw new ConflictException("Only pending or approved requests can be cancelled");
        }
        request.setStatus(RequestStatus.CANCELLED);
        return CenterRequestDto.from(requestRepository.save(request));
    }

    private CenterRequest loadOwnedByPartner(UUID requestId, AuthUser me) {
        CenterRequest request = requestRepository.findById(requestId)
                .orElseThrow(() -> new ResourceNotFoundException("Request not found"));
        if (!request.getCenter().getOwner().getId().equals(me.id())) {
            throw new ForbiddenException("This request does not belong to one of your centers");
        }
        return request;
    }

    private void requirePending(CenterRequest request, String action) {
        if (request.getStatus() != RequestStatus.PENDING) {
            throw new ConflictException("Only pending requests can be " + action);
        }
    }
}
