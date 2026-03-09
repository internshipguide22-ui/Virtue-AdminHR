package com.virtuehire.service;

import com.virtuehire.model.AssessmentResult;
import com.virtuehire.model.Candidate;
import com.virtuehire.repository.AssessmentResultRepository;
import com.virtuehire.repository.CandidateRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.ArrayList;
import java.util.stream.Collectors;
import java.util.Optional;

@Service
public class AssessmentResultService {

    @Autowired
    private AssessmentResultRepository resultRepo;

    @Autowired
    private CandidateRepository candidateRepo;

    public static final int PASS_MARKS = 50;

    public boolean hasAttempted(Long candidateId, int level) {
        return !resultRepo.findByCandidateIdAndLevel(candidateId, level).isEmpty();
    }

    public boolean hasAttempted(Candidate candidate, int level) {
        return hasAttempted(candidate.getId(), level);
    }

    // In AssessmentResultService.java - Update the saveResult method
    public void saveResult(Candidate candidate, int level, int score) {
        if (hasAttempted(candidate, level))
            return;
        AssessmentResult result = new AssessmentResult();
        result.setCandidate(candidate);
        result.setLevel(level);
        result.setScore(score);
        resultRepo.save(result);

        // NEW: Update candidate's overall score if this is their highest score
        if (candidate.getScore() == null || score > candidate.getScore()) {
            candidate.setScore(score);
            candidateRepo.save(candidate);
        }

        if (level == 3) {
            updateCandidateBadge(candidate);
        }
    }

    public List<AssessmentResult> getCandidateResults(Long candidateId) {
        return resultRepo.findByCandidateId(candidateId);
    }

    public List<Map<String, Object>> getCandidateCumulativeResults(Long candidateId) {
        List<AssessmentResult> results = getCandidateResults(candidateId);

        // Group results by subject
        Map<String, List<AssessmentResult>> grouped = new HashMap<>();
        for (AssessmentResult r : results) {
            String sub = r.getSubject() != null ? r.getSubject() : "General";
            grouped.computeIfAbsent(sub, k -> new java.util.ArrayList<>()).add(r);
        }

        List<Map<String, Object>> finalResults = new java.util.ArrayList<>();

        for (String subject : grouped.keySet()) {
            List<AssessmentResult> subjectResults = grouped.get(subject);

            // Calculate cumulative percentage
            double totalScore = subjectResults.stream()
                    .mapToDouble(AssessmentResult::getScore)
                    .sum();
            double maxScore = subjectResults.size() * 100;
            double percentage = Math.round((totalScore / maxScore) * 100);

            // Determine badge
            String badge = percentage > 95 ? subject + " Expert" : "No Badge";

            Map<String, Object> subjectResult = new HashMap<>();
            subjectResult.put("subject", subject);
            subjectResult.put("cumulativePercentage", percentage);
            subjectResult.put("badge", badge);
            subjectResult.put("candidateId", candidateId);

            finalResults.add(subjectResult);
        }

        return finalResults;
    }

    public void updateCandidateBadge(Candidate candidate) {
        List<Map<String, Object>> cumulativeResults = getCandidateCumulativeResults(candidate.getId());

        List<String> expertBadges = cumulativeResults.stream()
                .map(res -> (String) res.get("badge"))
                .filter(b -> b != null && b.endsWith("Expert"))
                .distinct()
                .collect(Collectors.toList());

        if (expertBadges.isEmpty()) {
            candidate.setBadge("No badge");
        } else {
            candidate.setBadge(String.join(", ", expertBadges));
        }
        candidateRepo.save(candidate); // Save the candidate with the new badge
    }

    public Map<Integer, Boolean> getLevelResults(Candidate candidate) {
        List<AssessmentResult> results = getCandidateResults(candidate.getId());
        Map<Integer, Boolean> map = new HashMap<>();
        for (AssessmentResult r : results) {
            map.put(r.getLevel(), r.getScore() >= PASS_MARKS);
        }
        return map;
    }

    public boolean hasPassed(Candidate candidate, int level) {
        // Updated to be subject agnostic for backward compatibility or use default
        return getCandidateResults(candidate.getId()).stream()
                .anyMatch(r -> r.getLevel() == level && r.getScore() >= PASS_MARKS);
    }
}
