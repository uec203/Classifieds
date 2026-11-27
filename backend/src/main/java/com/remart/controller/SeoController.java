package com.remart.controller;

import com.remart.model.Listing;
import com.remart.repository.ListingRepository;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
public class SeoController {

    private final ListingRepository listingRepository;

    public SeoController(ListingRepository listingRepository) {
        this.listingRepository = listingRepository;
    }

    @GetMapping(value = "/sitemap.xml", produces = MediaType.APPLICATION_XML_VALUE)
    public ResponseEntity<String> sitemap() {
        List<Listing> approved = listingRepository.findByStatusAndIsDeletedFalseOrderByCreatedAtDesc("APPROVED");
        StringBuilder sb = new StringBuilder();
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
        sb.append("<urlset xmlns=\"http://www.sitemaps.org/schemas/sitemap/0.9\">\n");
        for (String path : List.of("/", "/sell", "/safety", "/terms", "/privacy")) {
            sb.append("  <url><loc>https://resalehubai.com").append(path).append("</loc></url>\n");
        }
        for (Listing l : approved) {
            sb.append("  <url><loc>https://resalehubai.com/listing/").append(l.getId()).append("</loc></url>\n");
        }
        sb.append("</urlset>");
        return ResponseEntity.ok(sb.toString());
    }
}
