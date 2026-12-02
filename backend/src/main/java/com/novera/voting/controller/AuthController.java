package com.novera.voting.controller;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/auth")
@CrossOrigin(origins = "*")
public class AuthController {

    @Value("${novera.auth.admin-master-passcodes:novera2026,admin2026,master2026}")
    private String adminMasterPasscodes;

    @Value("${novera.auth.admin-stage-passcodes:stage2026,stage,noverastage}")
    private String adminStagePasscodes;

    @Value("${novera.auth.judge-shared-passcodes:judge2026,novera}")
    private String judgeSharedPasscodes;

    private static final List<Map<String, String>> OFFICIAL_JUDGES = List.of(
            Map.of("id", "judge_mayuri", "name", "Judge Mayuri", "title", "Official Runway Judge · NOVERA '26", "code", "mayuri"),
            Map.of("id", "judge_kalpani", "name", "Judge Kalpani", "title", "Official Runway Judge · NOVERA '26", "code", "kalpani"),
            Map.of("id", "judge_piyumi", "name", "Judge Piyumi", "title", "Official Runway Judge · NOVERA '26", "code", "piyumi"),
            Map.of("id", "judge_kalwani", "name", "Judge Kalwani", "title", "Official Runway Judge · NOVERA '26", "code", "kalwani"),
            Map.of("id", "judge_devdunu", "name", "Judge Devdunu", "title", "Official Runway Judge · NOVERA '26", "code", "devdunu"),
            Map.of("id", "judge_erusha", "name", "Judge Erusha", "title", "Official Runway Judge · NOVERA '26", "code", "erusha"),
            Map.of("id", "judge_sachith", "name", "Judge Sachith", "title", "Official Runway Judge · NOVERA '26", "code", "sachith"),
            Map.of("id", "judge_dulmi", "name", "Judge Dulmi", "title", "Official Runway Judge · NOVERA '26", "code", "dulmi")
    );

    private List<String> parseCodes(String raw) {
        return Arrays.stream(raw.split(","))
                .map(s -> s.trim().toLowerCase())
                .filter(s -> !s.isEmpty())
                .toList();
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
            if (parseCodes(adminMasterPasscodes).contains(cleanPass)) {
                return ResponseEntity.ok(Map.of("authenticated", true, "role", "master"));
            }
            if (parseCodes(adminStagePasscodes).contains(cleanPass)) {
                return ResponseEntity.ok(Map.of("authenticated", true, "role", "stage"));
            }
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of(
                    "authenticated", false,
                    "message", "Invalid Passcode. Please enter your authorized access code."
            ));
        }

        if ("judge".equalsIgnoreCase(portal)) {
            Map<String, String> matched = OFFICIAL_JUDGES.stream()
                    .filter(j -> j.get("code").equalsIgnoreCase(cleanPass)
                            || j.get("name").toLowerCase().contains(cleanPass))
                    .findFirst()
                    .orElse(parseCodes(judgeSharedPasscodes).contains(cleanPass) ? OFFICIAL_JUDGES.get(0) : null);

            if (matched != null) {
                return ResponseEntity.ok(Map.of(
                        "authenticated", true,
                        "judge", Map.of(
                                "id", matched.get("id"),
                                "name", matched.get("name"),
                                "title", matched.get("title")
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
