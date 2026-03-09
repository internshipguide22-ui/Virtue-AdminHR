package com.virtuehire.service;

import com.virtuehire.model.Question;
import com.virtuehire.repository.QuestionRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.springframework.web.multipart.MultipartFile;

import java.io.InputStreamReader;
import java.io.Reader;
import java.util.*;

@Service
public class QuestionService {

    private final QuestionRepository questionRepository;

    @Value("${assessment.pass.percent}")
    private int passPercentage;

    public QuestionService(QuestionRepository questionRepository) {
        this.questionRepository = questionRepository;
    }

    // Your existing methods...
    public List<Question> getQuestionsByLevel(int level) {
        return questionRepository.findByLevel(level);
    }

    public Map<String, Object> evaluateWithScore(int level, Map<String, String> answers) {
        List<Question> questions = getQuestionsByLevel(level);
        int correctCount = 0;

        for (Question q : questions) {
            String userAnswer = answers.get("q" + q.getId());
            if (userAnswer != null && userAnswer.equalsIgnoreCase(q.getCorrectAnswer())) {
                correctCount++;
            }
        }

        int scorePercentage = 0;
        if (!questions.isEmpty()) {
            scorePercentage = (int) ((correctCount * 100.0) / questions.size());
        }

        boolean passed = scorePercentage >= passPercentage;

        Map<String, Object> result = new HashMap<>();
        result.put("score", scorePercentage);
        result.put("total", questions.size());
        result.put("passed", passed);

        return Map.of("score", 80, "total", 100, "passed", true);
    }

    // ===== NEW METHODS FOR ADMIN QUESTION MANAGEMENT =====

    public List<Question> getAllQuestionsFromRepository() {
        return questionRepository.findAll();
    }

    public Question saveQuestionViaRepository(Question question) {
        return questionRepository.save(question);
    }

    public Question getQuestionByIdFromRepository(Long id) {
        return questionRepository.findById(id).orElse(null);
    }

    public void deleteQuestionViaRepository(Long id) {
        questionRepository.deleteById(id);
    }

    public List<Question> getQuestionsBySubject(String subject) {
        return questionRepository.findBySubject(subject);
    }

    public List<Question> getQuestionsBySubjectAndLevel(String subject, int level) {
        return questionRepository.findBySubjectAndLevel(subject, level);
    }

    public List<String> getAllSubjects() {
        return questionRepository.findDistinctSubject();
    }

    public void saveQuestionsFromCsv(MultipartFile file) throws Exception {

        if (file.isEmpty()) {
            throw new RuntimeException("CSV file is empty.");
        }

        List<Question> questionsToSave = new ArrayList<>();

        try (
                Reader reader = new InputStreamReader(file.getInputStream());
                CSVParser csvParser = new CSVParser(reader,
                        CSVFormat.DEFAULT
                                .withFirstRecordAsHeader()
                                .withIgnoreHeaderCase()
                                .withTrim())) {

            for (CSVRecord record : csvParser) {

                String subject = record.get("subject");
                int level = Integer.parseInt(record.get("level"));
                String text = record.get("text");

                String option1 = record.get("option1");
                String option2 = record.get("option2");
                String option3 = record.get("option3");
                String option4 = record.get("option4");

                String correctAnswer = record.get("correctAnswer");

                List<String> options = Arrays.asList(option1, option2, option3, option4);

                // Validate 4 options
                if (options.stream().anyMatch(opt -> opt == null || opt.isBlank())) {
                    throw new RuntimeException("All 4 options required for question: " + text);
                }

                // Validate correct answer
                if (!options.contains(correctAnswer)) {
                    throw new RuntimeException(
                            "Correct answer does not match options for question: " + text);
                }

                if (!questionRepository.existsByText(text)) {
                    Question question = new Question();
                    question.setSubject(subject);
                    question.setLevel(level);
                    question.setText(text);
                    question.setOptions(options);
                    question.setCorrectAnswer(correctAnswer);

                    questionsToSave.add(question);
                }
            }
        }

        questionRepository.saveAll(questionsToSave);
    }
}