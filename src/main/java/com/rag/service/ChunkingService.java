package com.rag.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

@Service
public class ChunkingService {

    @Value("${app.embedding.chunk-size-tokens:512}")
    private int chunkSizeTokens;

    @Value("${app.embedding.chunk-overlap-tokens:50}")
    private int chunkOverlapTokens;

    private static final Pattern SENTENCE_SPLITTER = Pattern.compile("(?<=[.!?])\\s+");
    private static final Pattern PARAGRAPH_SPLITTER = Pattern.compile("\n\n+");

    public static class Chunk {
        public int index;
        public String text;
        public Integer pageNumber;
        public String sectionTitle;
        public int tokenCount;

        public Chunk(int index, String text, Integer pageNumber, String sectionTitle, int tokenCount) {
            this.index = index;
            this.text = text;
            this.pageNumber = pageNumber;
            this.sectionTitle = sectionTitle;
            this.tokenCount = tokenCount;
        }
    }

    public List<Chunk> chunkText(String fullText, List<TextExtractionService.PageText> pageTexts) {
        List<Chunk> chunks = new ArrayList<>();

        // Split into sentences first
        String[] sentences = SENTENCE_SPLITTER.split(fullText);

        StringBuilder currentChunk = new StringBuilder();
        int currentTokens = 0;
        int chunkIndex = 0;

        for (String sentence : sentences) {
            int sentenceTokens = estimateTokens(sentence);

            // If adding this sentence would exceed limit, save current chunk and start new one
            if (currentTokens + sentenceTokens > chunkSizeTokens && currentChunk.length() > 0) {
                String chunkText = currentChunk.toString().trim();
                Integer pageNumber = findPageNumber(chunkText, pageTexts);
                String sectionTitle = extractSectionTitle(chunkText);

                chunks.add(new Chunk(chunkIndex, chunkText, pageNumber, sectionTitle, currentTokens));
                chunkIndex++;

                // Add overlap: keep last sentences
                String[] words = chunkText.split("\\s+");
                int overlapWords = (chunkOverlapTokens * 4) / 5; // rough conversion
                StringBuilder overlap = new StringBuilder();
                for (int i = Math.max(0, words.length - overlapWords); i < words.length; i++) {
                    if (overlap.length() > 0) overlap.append(" ");
                    overlap.append(words[i]);
                }

                currentChunk = new StringBuilder(overlap.toString());
                currentTokens = estimateTokens(overlap.toString());
            }

            if (currentChunk.length() > 0) currentChunk.append(" ");
            currentChunk.append(sentence.trim());
            currentTokens += sentenceTokens;
        }

        // Save final chunk
        if (currentChunk.length() > 0) {
            String chunkText = currentChunk.toString().trim();
            Integer pageNumber = findPageNumber(chunkText, pageTexts);
            String sectionTitle = extractSectionTitle(chunkText);
            chunks.add(new Chunk(chunkIndex, chunkText, pageNumber, sectionTitle, currentTokens));
        }

        return chunks;
    }

    private Integer findPageNumber(String chunkText, List<TextExtractionService.PageText> pageTexts) {
        // Find which page this chunk likely came from
        String[] words = chunkText.split("\\s+");
        if (words.length == 0) return null;

        String firstWords = String.join(" ", java.util.Arrays.copyOf(words, Math.min(3, words.length)));

        for (TextExtractionService.PageText pageText : pageTexts) {
            if (pageText.getText().contains(firstWords)) {
                return pageText.getPageNumber();
            }
        }
        return null;
    }

    private String extractSectionTitle(String chunkText) {
        // Extract first line as potential section title
        String[] lines = chunkText.split("\n");
        if (lines.length > 0) {
            String firstLine = lines[0].trim();
            if (firstLine.startsWith("#") || firstLine.matches("^[A-Z][A-Za-z ]*$")) {
                return firstLine.replaceAll("^#+\\s*", "").trim();
            }
        }
        return null;
    }

    private int estimateTokens(String text) {
        // Rough token estimation: ~4 characters per token
        if (text == null || text.isEmpty()) return 1;
        return Math.max(1, text.length() / 4);
    }
}
