package com.remart.service;

import com.remart.model.Listing;
import com.remart.model.User;
import com.remart.repository.ListingRepository;
import com.remart.repository.UserRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

@Component
public class DataSeeder implements CommandLineRunner {

    private final ListingRepository listingRepository;
    private final UserRepository userRepository;

    public DataSeeder(ListingRepository listingRepository, UserRepository userRepository) {
        this.listingRepository = listingRepository;
        this.userRepository = userRepository;
    }

    @Override
    public void run(String... args) {
        if (listingRepository.count() > 0) return;

        User adminSeller = new User();
        adminSeller.setId("google_seed_admin");
        adminSeller.setAuthProvider("google");
        adminSeller.setGoogleId("seed_google_1001");
        adminSeller.setEmail("featured@remart.in");
        adminSeller.setName("ReMart Verified");
        adminSeller.setPhone("9876543210");
        adminSeller.setPhoneVerified(true);
        userRepository.save(adminSeller);

        createSeed(adminSeller, "Apple iPhone 15 Pro 256GB Natural Titanium (Mint Condition)",
                "Bought 6 months ago, 98% battery health, original box and cable included. Zero scratches, screen protector applied since day 1.",
                84500.0, "Electronics", "Karnataka", "Bengaluru", "560038", "Indiranagar",
                12.9784, 77.6408, "https://images.unsplash.com/photo-1695048133142-1a20484d2569?auto=format&fit=crop&w=800&q=80", 1);

        createSeed(adminSeller, "Royal Enfield Classic 350 Signals Edition (2022)",
                "Single owner, 11,200 km driven, comprehensive insurance valid till next year. All service records at authorized showroom.",
                168000.0, "Vehicles", "Maharashtra", "Mumbai", "400050", "Bandra West",
                19.0596, 72.8295, "https://images.unsplash.com/photo-1558981806-ec527fa84c39?auto=format&fit=crop&w=800&q=80", 2);

        createSeed(adminSeller, "Solid Sheesham Wood 6-Seater Dining Table with Chairs",
                "Handcrafted solid Sheesham wood dining table with 6 cushioned chairs. Moving out sale, excellent condition.",
                24500.0, "Furniture", "Delhi", "New Delhi", "110016", "Hauz Khas",
                28.5494, 77.2001, "https://images.unsplash.com/photo-1615066390971-03e4e1c36ddf?auto=format&fit=crop&w=800&q=80", 4);

        createSeed(adminSeller, "Sony PlayStation 5 Disc Edition + 2 DualSense Controllers",
                "PS5 Disc version in pristine condition with 2 controllers and FIFA 24 + Spider-Man 2.",
                41000.0, "Electronics", "Telangana", "Hyderabad", "500081", "Madhapur",
                17.4486, 78.3908, "https://images.unsplash.com/photo-1606813907291-d86efa9b94db?auto=format&fit=crop&w=800&q=80", 6);

        createSeed(adminSeller, "MacBook Air M2 13-inch 8GB/512GB Space Grey",
                "Indian unit with AppleCare+, 35 battery cycles only. Original 35W dual USB-C charger included.",
                76000.0, "Electronics", "Maharashtra", "Pune", "411038", "Kothrud",
                18.5074, 73.8077, "https://images.unsplash.com/photo-1517336714731-489689fd1ca8?auto=format&fit=crop&w=800&q=80", 8);

        createSeed(adminSeller, "Trek Marlin 6 Mountain Bike 29-inch Hydraulic Disc",
                "Barely ridden 29er MTB, Shimano Deore 1x10 drivetrain, front suspension lockout. Helmet included free.",
                32000.0, "Sports & Hobbies", "Karnataka", "Bengaluru", "560034", "Koramangala",
                12.9352, 77.6245, "https://images.unsplash.com/photo-1576435728678-68d0fbf94e91?auto=format&fit=crop&w=800&q=80", 12);
    }

    private void createSeed(User user, String title, String desc, Double price, String cat,
                            String state, String city, String pincode, String area,
                            double lat, double lng, String img, int hoursAgo) {
        Listing l = new Listing();
        l.setUser(user);
        l.setContactPhone(user.getPhone());
        l.setTitle(title);
        l.setDescription(desc);
        l.setPrice(price);
        l.setCategory(cat);
        l.setState(state);
        l.setCity(city);
        l.setPincode(pincode);
        l.setArea(area);
        l.setLatitude(lat);
        l.setLongitude(lng);
        l.setDetectedLat(lat);
        l.setDetectedLng(lng);
        l.setDetectedLocation(area + ", " + city + ", " + state);
        l.setImageUrl(img);
        l.setImageUrls("[\"" + img + "\"]");
        l.setStatus("APPROVED");
        l.setCreatedAt(Instant.now().minus(hoursAgo, ChronoUnit.HOURS));
        l.setUpdatedAt(Instant.now().minus(hoursAgo, ChronoUnit.HOURS));
        listingRepository.save(l);
    }
}
