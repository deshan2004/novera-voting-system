package com.novera.voting.controller;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/auth")
@CrossOrigin(origins = "*")
public class AuthController {

    @Value("${novera.auth.admin-master-passcodes:}")
    private String adminMasterPasscodes;

    @Value("${novera.auth.admin-stage-passcodes:}")
    private String adminStagePasscodes;

    @Value("${novera.auth.judge-shared-passcodes:}")
    private String judgeSharedPasscodes;

    @Value("${novera.auth.judge-passcodes-json:}")
    private String judgePasscodesJson;

    private final ObjectMapper objectMapper = new ObjectMapper();

    private List<String> parseCodes(String raw) {
        if (raw == null || raw.isBlank()) {
            return Collections.emptyList();
        }
        return Arrays.stream(raw.split(","))
                .map(s -> s.trim().toLowerCase())
                .filter(s -> !s.isEmpty())
                .toList();
    }

    private List<Map<String, String>> parseJudges() {
        if (judgePasscodesJson == null || judgePasscodesJson.isBlank()) {
            return Collections.emptyList();
        }
        try {
            return objectMapper.readValue(judgePasscodesJson, new TypeReference<>() {});
        } catch (Exception e) {
            return Collections.emptyList();
        }
    }

    @PostMapping("/verify")
    public ResponseEntity<Map<String, Object>> verifyPasscode(@RequestBody Map<String, String> payload) {
        String portal = payload.getOrDefault("portal", "");
        String cleanPass = payload.getOrDefault("passcode", "").trim().toLowerCase();

        if (cleanPass.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of(
                    "authenticated", false,
                    "message", "Passcode is required."
            ));
        }

        if ("admin".equalsIgnoreCase(portal)) {
            List<String> masterCodes = parseCodes(adminMasterPasscodes);
            List<String> stageCodes = parseCodes(adminStagePasscodes);

            if (masterCodes.isEmpty() && stageCodes.isEmpty()) {
                return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(Map.of(
                        "authenticated", false,
                        "message", "Admin authentication is not configured on the server."
                ));
            }

            if (masterCodes.contains(cleanPass)) {
                return ResponseEntity.ok(Map.of("authenticated", true, "role", "master"));
            }
            if (stageCodes.contains(cleanPass)) {
                return ResponseEntity.ok(Map.of("authenticated", true, "role", "stage"));
            }
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of(
                    "authenticated", false,
                    "message", "Invalid Passcode. Please enter your authorized access code."
            ));
        }

        if ("judge".equalsIgnoreCase(portal)) {
            List<Map<String, String>> judges = parseJudges();
            List<String> sharedCodes = parseCodes(judgeSharedPasscodes);

            if (judges.isEmpty() && sharedCodes.isEmpty()) {
                return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(Map.of(
                        "authenticated", false,
                        "message", "Judge authentication is not configured on the server."
                ));
            }

            Map<String, String> matched = judges.stream()
                    .filter(j -> cleanPass.equalsIgnoreCase(j.getOrDefault("code", ""))
                            || j.getOrDefault("name", "").toLowerCase().contains(cleanPass))
                    .findFirst()
                    .orElse(null);

            if (matched == null && sharedCodes.contains(cleanPass)) {
                matched = judges.isEmpty()
                        ? Map.of("id", "judge_guest", "name", "Official Judge", "title", "Official Runway Judge · NOVERA '26")
                        : judges.get(0);
            }

            if (matched != null) {
                return ResponseEntity.ok(Map.of(
                        "authenticated", true,
                        "judge", Map.of(
                                "id", matched.getOrDefault("id", "judge_guest"),
                                "name", matched.getOrDefault("name", "Official Judge"),
                                "title", matched.getOrDefault("title", "Official Runway Judge · NOVERA '26")
                        )
                ));
            }
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of(
                    "authenticated", false,
                    "message", "Invalid Judge Passcode. Please enter your authorized name."
            ));
        }

        return ResponseEntity.badRequest().body(Map.of(
                "authenticated", false,
                "message", "Invalid portal type."
        ));
    }
}
