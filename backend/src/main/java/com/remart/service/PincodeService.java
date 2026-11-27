package com.remart.service;

import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

@Service
public class PincodeService {

    public record PincodeInfo(String pincode, String officeName, String district, String state, double latitude, double longitude) {}

    private static final List<PincodeInfo> SEED_PINCODES = List.of(
        new PincodeInfo("110001", "Connaught Place", "New Delhi", "Delhi", 28.6328, 77.2197),
        new PincodeInfo("110016", "Hauz Khas", "South Delhi", "Delhi", 28.5494, 77.2001),
        new PincodeInfo("110075", "Dwarka", "South West Delhi", "Delhi", 28.5921, 77.0460),
        new PincodeInfo("400001", "Fort", "Mumbai", "Maharashtra", 18.9322, 72.8333),
        new PincodeInfo("400050", "Bandra West", "Mumbai Suburban", "Maharashtra", 19.0596, 72.8295),
        new PincodeInfo("400053", "Andheri West", "Mumbai Suburban", "Maharashtra", 19.1363, 72.8277),
        new PincodeInfo("411001", "Pune Camp", "Pune", "Maharashtra", 18.5196, 73.8780),
        new PincodeInfo("411038", "Kothrud", "Pune", "Maharashtra", 18.5074, 73.8077),
        new PincodeInfo("560001", "MG Road", "Bengaluru", "Karnataka", 12.9756, 77.6066),
        new PincodeInfo("560038", "Indiranagar", "Bengaluru", "Karnataka", 12.9784, 77.6408),
        new PincodeInfo("560034", "Koramangala", "Bengaluru", "Karnataka", 12.9352, 77.6245),
        new PincodeInfo("500001", "Abids", "Hyderabad", "Telangana", 17.3887, 78.4770),
        new PincodeInfo("500081", "Madhapur / HITEC City", "Hyderabad", "Telangana", 17.4486, 78.3908),
        new PincodeInfo("600001", "Parrys", "Chennai", "Tamil Nadu", 13.0897, 80.2896),
        new PincodeInfo("600020", "Adyar", "Chennai", "Tamil Nadu", 13.0012, 80.2565),
        new PincodeInfo("700001", "BBD Bagh", "Kolkata", "West Bengal", 22.5726, 88.3480),
        new PincodeInfo("700091", "Salt Lake", "North 24 Parganas", "West Bengal", 22.5867, 88.4171),
        new PincodeInfo("380001", "Lal Darwaja", "Ahmedabad", "Gujarat", 23.0258, 72.5800),
        new PincodeInfo("380015", "Satellite", "Ahmedabad", "Gujarat", 23.0285, 72.5210),
        new PincodeInfo("302001", "MI Road", "Jaipur", "Rajasthan", 26.9154, 75.8065),
        new PincodeInfo("226001", "Hazratganj", "Lucknow", "Uttar Pradesh", 26.8467, 80.9462),
        new PincodeInfo("201301", "Noida Sector 18", "Gautam Buddha Nagar", "Uttar Pradesh", 28.5708, 77.3261),
        new PincodeInfo("122001", "Gurugram", "Gurugram", "Haryana", 28.4595, 77.0266),
        new PincodeInfo("160001", "Sector 17", "Chandigarh", "Chandigarh", 30.7415, 76.7834),
        new PincodeInfo("682001", "Fort Kochi", "Ernakulam", "Kerala", 9.9658, 76.2421),
        new PincodeInfo("462001", "Bhopal", "Bhopal", "Madhya Pradesh", 23.2599, 77.4126),
        new PincodeInfo("800001", "Patna GPO", "Patna", "Bihar", 25.6093, 85.1376),
        new PincodeInfo("751001", "Bhubaneswar", "Khordha", "Odisha", 20.2706, 85.8334),
        new PincodeInfo("781001", "Panbazar", "Kamrup Metro", "Assam", 26.1887, 91.7458)
    );

    public List<PincodeInfo> lookup(String query) {
        if (query == null || query.isBlank()) return List.of();
        String q = query.trim().toLowerCase();
        return SEED_PINCODES.stream()
                .filter(p -> p.pincode().startsWith(q)
                        || p.district().toLowerCase().contains(q)
                        || p.officeName().toLowerCase().contains(q)
                        || p.state().toLowerCase().contains(q))
                .limit(15)
                .toList();
    }

    public PincodeInfo findExact(String pincode) {
        if (pincode == null) return null;
        return SEED_PINCODES.stream()
                .filter(p -> p.pincode().equals(pincode.trim()))
                .findFirst()
                .orElse(null);
    }

    public PincodeInfo findByCity(String city) {
        if (city == null || city.isBlank()) return null;
        String c = city.trim().toLowerCase();
        return SEED_PINCODES.stream()
                .filter(p -> p.district().toLowerCase().contains(c) || p.officeName().toLowerCase().contains(c))
                .findFirst()
                .orElse(null);
    }

    public double calculateDistanceKm(double lat1, double lon1, double lat2, double lon2) {
        final double R = 6371.0;
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
        return Math.round((R * c) * 10.0) / 10.0;
    }

    public Map<String, Object> inferStateFromPrefix(String pincode) {
        if (pincode == null || pincode.length() != 6) return null;
        char first = pincode.charAt(0);
        return switch (first) {
            case '1' -> Map.of("state", "Delhi", "city", "New Delhi", "lat", 28.6139, "lng", 77.2090);
            case '2' -> Map.of("state", "Uttar Pradesh", "city", "Lucknow", "lat", 26.8467, "lng", 80.9462);
            case '3' -> Map.of("state", "Gujarat", "city", "Ahmedabad", "lat", 23.0225, "lng", 72.5714);
            case '4' -> Map.of("state", "Maharashtra", "city", "Mumbai", "lat", 19.0760, "lng", 72.8777);
            case '5' -> Map.of("state", "Karnataka", "city", "Bengaluru", "lat", 12.9716, "lng", 77.5946);
            case '6' -> Map.of("state", "Tamil Nadu", "city", "Chennai", "lat", 13.0827, "lng", 80.2707);
            case '7' -> Map.of("state", "West Bengal", "city", "Kolkata", "lat", 22.5726, "lng", 88.3639);
            case '8' -> Map.of("state", "Bihar", "city", "Patna", "lat", 25.5941, "lng", 85.1376);
            default -> Map.of("state", "India", "city", "India", "lat", 20.5937, "lng", 78.9629);
        };
    }
}
