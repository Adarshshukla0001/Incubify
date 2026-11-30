package com.its.backend.service;

import com.its.backend.dto.AdminCenterUpdateRequest;
import com.its.backend.dto.CenterDto;
import com.its.backend.dto.CenterUpsertRequest;
import com.its.backend.enums.AvailabilityStatus;
import com.its.backend.enums.CenterStatus;
import com.its.backend.enums.NotificationType;
import com.its.backend.enums.Role;
import com.its.backend.exception.BadRequestException;
import com.its.backend.exception.ConflictException;
import com.its.backend.exception.ForbiddenException;
import com.its.backend.exception.ResourceNotFoundException;
import com.its.backend.exception.UnauthorizedException;
import com.its.backend.model.Center;
import com.its.backend.model.User;
import com.its.backend.model.Amenity;
import com.its.backend.repository.AmenityRepository;
import com.its.backend.repository.BookingRepository;
import com.its.backend.repository.CenterRepository;
import com.its.backend.repository.UserRepository;
import com.its.backend.security.AuthUser;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.HashSet;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CenterService {

    private final CenterRepository centerRepository;
    private final UserRepository userRepository;
    private final BookingRepository bookingRepository;
    private final NotificationService notificationService;
    private final AmenityRepository amenityRepository;
    private final LocalityIntelligenceService localityService;

    // ---------- partner ----------

    @Transactional
    public CenterDto createCenter(AuthUser me, CenterUpsertRequest request) {
        User partner = userRepository.findById(me.id()).orElseThrow(() -> new UnauthorizedException("Unauthorized"));

        Center center = Center.builder()
                .owner(partner)
                .status(CenterStatus.PENDING)             // an admin must approve it before it is public
                .availabilityStatus(AvailabilityStatus.AVAILABLE)
                .build();
        applyUpsert(center, request);
        if (center.getOwnerName() == null) {
            center.setOwnerName(partner.getName());
        }
        Center saved = centerRepository.save(center);
        notificationService.notifyAdmins(NotificationType.CENTER_SUBMITTED, "New center awaiting approval",
                partner.getName() + " submitted \"" + saved.getName() + "\" for approval.", "/admin/approvals");
        return toDto(saved, me);
    }

    public List<CenterDto> getPartnerCenters(AuthUser me) {
        return centerRepository.findByOwner_IdOrderByCreatedAtDesc(me.id()).stream()
                .map(c -> toDto(c, me)).toList();
    }

    @Transactional
    public CenterDto updateCenter(UUID id, AuthUser me, CenterUpsertRequest request) {
        Center center = loadCenter(id);
        requireOwner(center, me);
        Double oldLat = center.getLatitude();
        Double oldLon = center.getLongitude();
        applyUpsert(center, request);
        if (center.getStatus() == CenterStatus.APPROVED && pinMoved(oldLat, oldLon, center.getLatitude(), center.getLongitude())) {
            // neighbourhood data belongs to the old position: prepare the new one in the background
            warmUpLocalityAfterCommit(center.getId());
        }
        return toDto(centerRepository.save(center), me);
    }

    @Transactional
    public void deleteCenter(UUID id, AuthUser me) {
        Center center = loadCenter(id);
        requireOwnerOrAdmin(center, me);
        if (bookingRepository.existsByCenter_Id(id)) {
            throw new ConflictException(
                    "This center already has bookings and cannot be deleted. Mark it as occupied instead.");
        }
        centerRepository.delete(center);
    }

    @Transactional
    public CenterDto updateAvailability(UUID id, AvailabilityStatus availability, AuthUser me) {
        Center center = loadCenter(id);
        requireOwnerOrAdmin(center, me);
        center.setAvailabilityStatus(availability);
        return toDto(centerRepository.save(center), me);
    }

    // ---------- reading ----------

    public List<CenterDto> getApprovedAvailableCenters() {
        return centerRepository
                .findByStatusAndAvailabilityStatusOrderByCreatedAtDesc(CenterStatus.APPROVED, AvailabilityStatus.AVAILABLE)
                .stream().map(c -> CenterDto.from(c, false)).toList();
    }

    /** Visible to everyone when APPROVED; otherwise only to the owner and admins (others get 404). */
    public CenterDto getById(UUID id, AuthUser me) {
        Center center = loadCenter(id);
        if (center.getStatus() != CenterStatus.APPROVED && !isOwnerOrAdmin(center, me)) {
            throw new ResourceNotFoundException("Center not found");
        }
        return toDto(center, me);
    }

    // ---------- admin ----------

    public List<CenterDto> getAllCenters(AuthUser me) {
        return centerRepository.findAll().stream().map(c -> toDto(c, me)).toList();
    }

    public List<CenterDto> getPendingCenters(AuthUser me) {
        return centerRepository.findByStatusOrderByCreatedAtDesc(CenterStatus.PENDING).stream()
                .map(c -> toDto(c, me)).toList();
    }

    @Transactional
    public CenterDto updateStatus(UUID id, CenterStatus status, AuthUser me) {
        Center center = loadCenter(id);
        // Only a center that was NOT approved becomes AVAILABLE on approval,
        // so re-approving a booked center can never make it bookable twice.
        if (status == CenterStatus.APPROVED && center.getStatus() != CenterStatus.APPROVED) {
            center.setAvailabilityStatus(AvailabilityStatus.AVAILABLE);
        }
        CenterStatus previous = center.getStatus();
        center.setStatus(status);
        Center saved = centerRepository.save(center);
        notifyOwnerOfDecision(saved, previous);
        return toDto(saved, me);
    }

    @Transactional
    public CenterDto updateCenterByAdmin(UUID id, AdminCenterUpdateRequest r, AuthUser me) {
        Center center = loadCenter(id);

        center.setName(r.name().trim());
        center.setDescription(Texts.clean(r.description()));
        center.setAddress(Texts.clean(r.address()));
        center.setOwnerName(Texts.clean(r.ownerName()));
        center.setOwnerPhone(Texts.clean(r.ownerPhone()));
        center.setMonthlyPrice(r.monthlyPrice());
        center.setYearlyPrice(r.yearlyPrice());
        center.setSeatingCapacity(r.seatingCapacity());
        center.setAreaSquareFeet(r.areaSquareFeet());

        String ownerEmail = Texts.normalizeEmail(Texts.clean(r.ownerEmail()));
        if (ownerEmail != null && !ownerEmail.equals(center.getOwner().getEmail())) {
            User newOwner = userRepository.findByEmail(ownerEmail)
                    .orElseThrow(() -> new BadRequestException("No user exists with email " + ownerEmail));
            if (newOwner.getRole() != Role.PARTNER) {
                throw new BadRequestException("The new owner must be a partner account");
            }
            center.setOwner(newOwner);
        }
        CenterStatus previous = center.getStatus();
        if (r.status() != null) {
            if (r.status() == CenterStatus.APPROVED && center.getStatus() != CenterStatus.APPROVED) {
                center.setAvailabilityStatus(AvailabilityStatus.AVAILABLE);
            }
            center.setStatus(r.status());
        }
        if (r.availabilityStatus() != null) {
            center.setAvailabilityStatus(r.availabilityStatus());
        }
        Center saved = centerRepository.save(center);
        notifyOwnerOfDecision(saved, previous);
        return toDto(saved, me);
    }

    // ---------- helpers ----------

    /** Tell the partner when an admin approves or rejects their center. */
    private void notifyOwnerOfDecision(Center center, CenterStatus previous) {
        if (center.getStatus() == previous) {
            return;
        }
        if (center.getStatus() == CenterStatus.APPROVED) {
            warmUpLocalityAfterCommit(center.getId());
            notificationService.notify(center.getOwner(), NotificationType.CENTER_APPROVED, "Center approved",
                    "\"" + center.getName() + "\" is now live and visible to clients.", "/partner/centers");
        } else if (center.getStatus() == CenterStatus.REJECTED) {
            notificationService.notify(center.getOwner(), NotificationType.CENTER_REJECTED, "Center rejected",
                    "\"" + center.getName() + "\" was not approved. Please review the details and contact support.",
                    "/partner/centers");
        }
    }


    private static boolean pinMoved(Double oldLat, Double oldLon, Double newLat, Double newLon) {
        if (newLat == null || newLon == null) {
            return false;
        }
        if (oldLat == null || oldLon == null) {
            return true;
        }
        return GeoUtils.distanceMeters(oldLat, oldLon, newLat, newLon) > LocalityIntelligenceService.MOVED_METERS;
    }

    /** Starts the (slow) map search in the background, but only after this transaction has been saved. */
    private void warmUpLocalityAfterCommit(UUID centerId) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    localityService.warmUp(centerId);
                }
            });
        } else {
            localityService.warmUp(centerId);
        }
    }

    private Center loadCenter(UUID id) {
        return centerRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Center not found"));
    }

    private boolean isOwner(Center center, AuthUser me) {
        return me != null && center.getOwner().getId().equals(me.id());
    }

    private boolean isOwnerOrAdmin(Center center, AuthUser me) {
        return me != null && (me.isAdmin() || isOwner(center, me));
    }

    private void requireOwner(Center center, AuthUser me) {
        if (!isOwner(center, me)) {
            throw new ForbiddenException("You can only modify your own centers");
        }
    }

    private void requireOwnerOrAdmin(Center center, AuthUser me) {
        if (!isOwnerOrAdmin(center, me)) {
            throw new ForbiddenException("You can only modify your own centers");
        }
    }

    private CenterDto toDto(Center center, AuthUser me) {
        return CenterDto.from(center, isOwnerOrAdmin(center, me));
    }

    private void applyUpsert(Center c, CenterUpsertRequest r) {
        c.setName(r.name().trim());
        c.setDescription(Texts.clean(r.description()));
        String mainImage = Texts.clean(r.mainImage());
        if (mainImage != null) {
            c.setMainImage(mainImage);
        }
        if (r.images() != null) {
            c.getImages().clear();
            c.getImages().addAll(Texts.cleanList(r.images()));
        }
        c.setAddress(Texts.clean(r.address()));
        c.setLatitude(r.latitude());
        c.setLongitude(r.longitude());
        c.setOwnerName(Texts.clean(r.ownerName()));
        c.setOwnerPhone(Texts.clean(r.ownerPhone()));
        c.setMonthlyPrice(r.monthlyPrice());
        c.setYearlyPrice(r.yearlyPrice());
        c.setSeatingCapacity(r.seatingCapacity());
        c.setAreaSquareFeet(r.areaSquareFeet());
        c.setDuration(Texts.clean(r.duration()));
        if (r.internetWiFi() != null) {
            c.setInternetWiFi(r.internetWiFi());
        }
        if (r.meetingRooms() != null) {
            c.setMeetingRooms(r.meetingRooms());
        }
        if (r.labsInfrastructure() != null) {
            c.setLabsInfrastructure(r.labsInfrastructure());
        }
        if (r.verificationDocuments() != null) {
            c.getVerificationDocuments().clear();
            c.getVerificationDocuments().addAll(Texts.cleanList(r.verificationDocuments()));
        }
        if (r.amenityIds() != null) {
            List<UUID> wanted = r.amenityIds().stream().distinct().toList();
            List<Amenity> found = amenityRepository.findAllById(wanted);
            if (found.size() != wanted.size()) {
                throw new BadRequestException("One or more selected facilities do not exist");
            }
            c.getAmenities().clear();
            c.getAmenities().addAll(new HashSet<>(found));
            // the facility list is the source of truth; the three yes/no flags follow it
            c.setInternetWiFi(found.stream().anyMatch(a -> FacilityNames.WIFI.equals(a.getName())));
            c.setMeetingRooms(found.stream().anyMatch(a -> FacilityNames.MEETING_ROOMS.equals(a.getName())));
            c.setLabsInfrastructure(found.stream().anyMatch(a -> FacilityNames.LABS.equals(a.getName())));
        }
    }
}
