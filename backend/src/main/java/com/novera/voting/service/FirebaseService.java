package com.novera.voting.service;

import com.google.auth.oauth2.GoogleCredentials;
import com.google.cloud.firestore.DocumentReference;
import com.google.cloud.firestore.Firestore;
import com.google.cloud.firestore.QueryDocumentSnapshot;
import com.google.cloud.firestore.WriteBatch;
import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;
import com.google.firebase.cloud.FirestoreClient;
import com.novera.voting.model.VoterStatus;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.InputStream;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class FirebaseService {

    private static final Logger log = LoggerFactory.getLogger(FirebaseService.class);
    private static final int FIRESTORE_BATCH_LIMIT = 450;

    @Value("${firebase.config.path:}")
    private String firebaseConfigPath;

    private Firestore firestore;
    private boolean initialized = false;

    @PostConstruct
    public void init() {
        try {
            if (FirebaseApp.getApps().isEmpty()) {
                InputStream serviceAccount;
                if (firebaseConfigPath != null && !firebaseConfigPath.trim().isEmpty()) {
                    serviceAccount = getClass().getClassLoader().getResourceAsStream(firebaseConfigPath.replace("classpath:", ""));
                } else {
                    serviceAccount = getClass().getClassLoader().getResourceAsStream("serviceAccountKey.json");
                }

                if (serviceAccount != null) {
                    FirebaseOptions options = FirebaseOptions.builder()
                            .setCredentials(GoogleCredentials.fromStream(serviceAccount))
                            .build();
                    FirebaseApp.initializeApp(options);
                    this.firestore = FirestoreClient.getFirestore();
                    this.initialized = true;
                    log.info("Firebase Admin SDK successfully initialized for NOVERA '26 Voting System.");
                } else {
                    log.info("No serviceAccountKey.json found. Spring Boot running with persistent file snapshot state.");
                }
            } else {
                this.firestore = FirestoreClient.getFirestore();
                this.initialized = true;
            }
        } catch (Exception e) {
            log.warn("Firebase initialization skipped: {}. Operating with local snapshot persistence.", e.getMessage());
        }
    }

    public void syncCandidateVote(String candidateId, int newVoteCount) {
        if (!initialized || firestore == null) return;
        try {
            firestore.collection("candidates").document(candidateId).update("votes", newVoteCount);
        } catch (Exception e) {
            log.error("Failed to sync vote to Firestore for candidate {}: {}", candidateId, e.getMessage());
        }
    }

    public void syncVoterStatus(VoterStatus status) {
        if (!initialized || firestore == null) return;
        try {
            Map<String, Object> data = new HashMap<>();
            data.put("voterId", status.getVoterId());
            data.put("hasVotedBoy", status.isHasVotedBoy());
            data.put("hasVotedGirl", status.isHasVotedGirl());
            data.put("boyVotedFor", status.getBoyVotedFor());
            data.put("girlVotedFor", status.getGirlVotedFor());
            data.put("votedAt", status.getVotedAt());

            firestore.collection("voters").document(status.getVoterId()).set(data);
        } catch (Exception e) {
            log.error("Failed to sync voter status to Firestore: {}", e.getMessage());
        }
    }

    public Map<String, Integer> loadCandidateVotesFromFirestore() {
        Map<String, Integer> votesMap = new HashMap<>();
        if (!initialized || firestore == null) return votesMap;
        try {
            List<QueryDocumentSnapshot> docs = firestore.collection("candidates").get().get().getDocuments();
            for (QueryDocumentSnapshot doc : docs) {
                Long votes = doc.getLong("votes");
                if (votes != null) {
                    votesMap.put(doc.getId(), votes.intValue());
                }
            }
        } catch (Exception e) {
            log.warn("Could not hydrate candidate votes from Firestore: {}", e.getMessage());
        }
        return votesMap;
    }

    public Map<String, VoterStatus> loadVoterRegistryFromFirestore() {
        Map<String, VoterStatus> registry = new HashMap<>();
        if (!initialized || firestore == null) return registry;
        try {
            List<QueryDocumentSnapshot> docs = firestore.collection("voters").get().get().getDocuments();
            for (QueryDocumentSnapshot doc : docs) {
                VoterStatus status = new VoterStatus(doc.getId());
                status.setHasVotedBoy(Boolean.TRUE.equals(doc.getBoolean("hasVotedBoy")));
                status.setHasVotedGirl(Boolean.TRUE.equals(doc.getBoolean("hasVotedGirl")));
                status.setBoyVotedFor(doc.getString("boyVotedFor"));
                status.setGirlVotedFor(doc.getString("girlVotedFor"));
                Long votedAt = doc.getLong("votedAt");
                if (votedAt != null) {
                    status.setVotedAt(votedAt);
                }
                registry.put(doc.getId(), status);
            }
        } catch (Exception e) {
            log.warn("Could not hydrate voter registry from Firestore: {}", e.getMessage());
        }
        return registry;
    }

    public void resetAllInFirestore() {
        if (!initialized || firestore == null) return;
        try {
            // Reset all candidate vote counts to 0 in batches
            List<QueryDocumentSnapshot> candidateDocs = firestore.collection("candidates").get().get().getDocuments();
            WriteBatch batch = firestore.batch();
            int opCount = 0;

            for (QueryDocumentSnapshot doc : candidateDocs) {
                DocumentReference ref = doc.getReference();
                batch.update(ref, "votes", 0);
                opCount++;
                if (opCount >= FIRESTORE_BATCH_LIMIT) {
                    batch.commit().get();
                    batch = firestore.batch();
                    opCount = 0;
                }
            }
            if (opCount > 0) {
                batch.commit().get();
            }

            // Delete all voter records in batches
            List<QueryDocumentSnapshot> voterDocs = firestore.collection("voters").get().get().getDocuments();
            batch = firestore.batch();
            opCount = 0;
            for (QueryDocumentSnapshot doc : voterDocs) {
                batch.delete(doc.getReference());
                opCount++;
                if (opCount >= FIRESTORE_BATCH_LIMIT) {
                    batch.commit().get();
                    batch = firestore.batch();
                    opCount = 0;
                }
            }
            if (opCount > 0) {
                batch.commit().get();
            }

            log.info("Successfully reset {} candidate tallies and deleted {} voter records in Firestore.",
                    candidateDocs.size(), voterDocs.size());
        } catch (Exception e) {
            log.error("Error resetting Firestore: {}", e.getMessage());
        }
    }

    public boolean isInitialized() {
        return initialized;
    }
}
