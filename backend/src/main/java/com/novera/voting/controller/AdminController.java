package com.novera.voting.controller;

import com.novera.voting.service.VotingService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final VotingService votingService;

    @Value("${novera.auth.admin-master-passcodes:}")
    private String adminMasterPasscodes;

    public AdminController(VotingService votingService) {
        this.votingService = votingService;
    }

    private List<String> getMasterPasscodes() {
        if (adminMasterPasscodes == null || adminMasterPasscodes.isBlank()) {
            return Collections.emptyList();
        }
        return Arrays.stream(adminMasterPasscodes.split(","))
                .map(s -> s.trim().toLowerCase())
                .filter(s -> !s.isEmpty())
                .toList();
    }

    @PostMapping("/reset")
    public ResponseEntity<Map<String, Object>> resetVotes(
            @RequestHeader(value = "X-Admin-Passcode", required = false) String adminPasscode
    ) {
        List<String> masterCodes = getMasterPasscodes();
        if (masterCodes.isEmpty()) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(Map.of(
                    "success", false,
                    "message", "Admin authorization is not configured on the server."
            ));
        }

        String cleanPass = adminPasscode != null ? adminPasscode.trim().toLowerCase() : "";
        if (cleanPass.isEmpty() || !masterCodes.contains(cleanPass)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of(
                    "success", false,
                    "message", "Unauthorized: valid X-Admin-Passcode header is required."
            ));
        }

        votingService.resetAllVotes();
        return ResponseEntity.ok(Map.of(
                "success", true,
                "message", "All voting tallies, persistent snapshots, and Firestore sessions have been reset."
        ));
    }
}
