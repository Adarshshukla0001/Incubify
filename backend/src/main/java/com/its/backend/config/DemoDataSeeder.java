package com.its.backend.config;

import com.its.backend.enums.AvailabilityStatus;
import com.its.backend.enums.CenterStatus;
import com.its.backend.enums.Role;
import com.its.backend.model.Center;
import com.its.backend.model.Review;
import com.its.backend.model.User;
import com.its.backend.model.Amenity;
import com.its.backend.repository.AmenityRepository;
import com.its.backend.repository.CenterRepository;
import com.its.backend.repository.ReviewRepository;
import com.its.backend.repository.UserRepository;
import com.its.backend.service.Texts;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.List;

/**
 * Optional demo data for development and the viva (SEED_DEMO_DATA=true): one partner, three clients and
 * six sample centers with reviews. Safe to leave on: it does nothing once the demo partner exists.
 * NEVER enable it on a public server (the demo accounts share a known password).
 */
@Component
@Order(2)
@ConditionalOnProperty(name = "app.seed.demo-data", havingValue = "true")
public class DemoDataSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoDataSeeder.class);
    static final String PARTNER_EMAIL = "partner@incubify.demo";

    private final UserRepository userRepository;
    private final CenterRepository centerRepository;
    private final ReviewRepository reviewRepository;
    private final AmenityRepository amenityRepository;
    private final PasswordEncoder passwordEncoder;
    private final TransactionTemplate tx;
    private final String demoPassword;
    private Map<String, Amenity> amenitiesByName = Map.of();

    public DemoDataSeeder(UserRepository userRepository, CenterRepository centerRepository,
                          ReviewRepository reviewRepository, AmenityRepository amenityRepository,
                          PasswordEncoder passwordEncoder,
                          TransactionTemplate tx,
                          @Value("${app.seed.demo-password:}") String demoPassword) {
        this.userRepository = userRepository;
        this.centerRepository = centerRepository;
        this.reviewRepository = reviewRepository;
        this.amenityRepository = amenityRepository;
        this.passwordEncoder = passwordEncoder;
        this.tx = tx;
        this.demoPassword = demoPassword;
    }

    @Override
    public void run(String... args) {
        if (Texts.clean(demoPassword) == null || demoPassword.length() < 8) {
            log.warn("SEED_DEMO_DATA=true but DEMO_PASSWORD is missing or shorter than 8 characters: demo data skipped.");
            return;
        }
        if (userRepository.existsByEmail(PARTNER_EMAIL)) {
            log.info("Demo data already present, skipping.");
            return;
        }
        tx.executeWithoutResult(status -> seed());
        log.info("Demo data created: partner {} and clients client1..3@incubify.demo, 6 centers.", PARTNER_EMAIL);
    }

    private void seed() {
        amenitiesByName = amenityRepository.findAll().stream()
                .collect(Collectors.toMap(Amenity::getName, Function.identity()));
        User partner = saveUser("Demo Partner", PARTNER_EMAIL, Role.PARTNER);
        List<User> clients = List.of(
                saveUser("Aarav Sharma", "client1@incubify.demo", Role.CLIENT),
                saveUser("Diya Patel", "client2@incubify.demo", Role.CLIENT),
                saveUser("Kabir Singh", "client3@incubify.demo", Role.CLIENT));

        addCenter(partner, clients, "Connaught Innovation Hub", "Delhi",
                "Block F, Connaught Place, New Delhi 110001", 28.6315, 77.2167,
                "18000", "180000", 120, 6000.0, true, true, false, new double[]{5, 4, 4.5});
        addCenter(partner, clients, "Koramangala Startup Studio", "Bengaluru",
                "80 Feet Road, Koramangala 4th Block, Bengaluru 560034", 12.9352, 77.6245,
                "22000", "230000", 200, 9500.0, true, true, true, new double[]{5, 5, 4});
        addCenter(partner, clients, "HITEC City Launchpad", "Hyderabad",
                "Madhapur, HITEC City, Hyderabad 500081", 17.4435, 78.3772,
                "15000", "150000", 150, 7200.0, true, true, false, new double[]{4, 4, 4});
        addCenter(partner, clients, "Powai Founders Garage", "Mumbai",
                "Hiranandani Gardens, Powai, Mumbai 400076", 19.1176, 72.9060,
                "26000", "270000", 80, 4200.0, true, false, true, new double[]{4.5, 4, 5});
        addCenter(partner, clients, "Hinjewadi Tech Nest", "Pune",
                "Rajiv Gandhi Infotech Park, Hinjewadi, Pune 411057", 18.5912, 73.7389,
                "12000", "125000", 100, 5000.0, true, true, false, new double[]{3.5, 4, 4});
        addCenter(partner, clients, "Taramani Research Park Incubator", "Chennai",
                "Taramani, Chennai 600113", 12.9855, 80.2417,
                "9000", "95000", 60, 3000.0, true, false, true, new double[]{4, 3.5, 4.5});
    }

    private void addAmenity(Center center, String name) {
        Amenity amenity = amenitiesByName.get(name);
        if (amenity != null) {
            center.getAmenities().add(amenity);
        }
    }

    private User saveUser(String name, String email, Role role) {
        return userRepository.save(User.builder()
                .name(name).email(email)
                .password(passwordEncoder.encode(demoPassword))
                .role(role).status(true).build());
    }

    private void addCenter(User partner, List<User> clients, String name, String city, String address,
                           double lat, double lon, String monthly, String yearly, int seats, double area,
                           boolean wifi, boolean meeting, boolean labs, double[] ratings) {
        List<String> gallery = new ArrayList<>();
        gallery.add(placeholder(name, "#10b981", "#0e7490"));
        gallery.add(placeholder(city, "#4f46e5", "#06b6d4"));

        Center center = Center.builder()
                .owner(partner)
                .name(name)
                .description(name + " is a demo incubation center in " + city + " with flexible desks, "
                        + "private cabins, mentor sessions and a vibrant startup community.")
                .mainImage(gallery.get(0))
                .images(gallery)
                .address(address).latitude(lat).longitude(lon)
                .ownerName(partner.getName()).ownerPhone("+91 98765 43210")
                .monthlyPrice(new BigDecimal(monthly)).yearlyPrice(new BigDecimal(yearly))
                .seatingCapacity(seats).areaSquareFeet(area)
                .duration("Monthly")
                .internetWiFi(wifi).meetingRooms(meeting).labsInfrastructure(labs)
                .status(CenterStatus.APPROVED).availabilityStatus(AvailabilityStatus.AVAILABLE)
                .build();

        double sum = 0;
        for (double r : ratings) {
            sum += r;
        }
        center.setRating(BigDecimal.valueOf(sum / ratings.length).setScale(1, RoundingMode.HALF_UP).doubleValue());
        center.setTotalReviews(ratings.length);
        // facilities: the three flags become real facilities, plus a few common ones so filters have data
        if (wifi) {
            addAmenity(center, "High-speed Wi-Fi");
        }
        if (meeting) {
            addAmenity(center, "Meeting Rooms");
        }
        if (labs) {
            addAmenity(center, "Labs & Prototyping");
        }
        addAmenity(center, "Power Backup");
        addAmenity(center, "Air Conditioning");
        if (seats >= 100) {
            addAmenity(center, "Cafeteria");
            addAmenity(center, "Parking");
        }
        if (new BigDecimal(monthly).compareTo(new BigDecimal("20000")) >= 0) {
            addAmenity(center, "Mentorship Programs");
        }
        Center saved = centerRepository.save(center);

        for (int i = 0; i < ratings.length; i++) {
            reviewRepository.save(Review.builder()
                    .center(saved).client(clients.get(i))
                    .rating(ratings[i]).comment("Great space, helpful community and reliable internet.")
                    .build());
        }
    }

    /** A small offline SVG picture (no external image links that could break during a demo). */
    private static String placeholder(String label, String c1, String c2) {
        String svg = "<svg xmlns='http://www.w3.org/2000/svg' width='800' height='500'>"
                + "<defs><linearGradient id='g' x1='0' y1='0' x2='1' y2='1'>"
                + "<stop offset='0' stop-color='" + c1 + "'/><stop offset='1' stop-color='" + c2 + "'/>"
                + "</linearGradient></defs><rect width='800' height='500' fill='url(#g)'/>"
                + "<text x='400' y='270' font-family='Arial' font-size='46' font-weight='bold' "
                + "fill='white' text-anchor='middle'>" + label.replace("&", "and") + "</text></svg>";
        return "data:image/svg+xml;utf8," + URLEncoder.encode(svg, StandardCharsets.UTF_8).replace("+", "%20");
    }
}
