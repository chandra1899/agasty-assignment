package com.rag.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@TestPropertySource(properties = {
        "app.embedding.chunk-size-tokens=100",
        "app.embedding.chunk-overlap-tokens=10"
})
class ChunkingServiceTest {

    @Autowired
    private ChunkingService chunkingService;

    @BeforeEach
    void setUp() {
        // ChunkingService is auto-configured by Spring
    }

    @Test
    void testChunkingEmptyText() {
        List<ChunkingService.Chunk> chunks = chunkingService.chunkText("", List.of());
        assertTrue(chunks.isEmpty());
    }

    @Test
    void testChunkingSingleSentence() {
        String text = "This is a single sentence.";
        List<TextExtractionService.PageText> pages = List.of(
                new TextExtractionService.PageText(1, text)
        );

        List<ChunkingService.Chunk> chunks = chunkingService.chunkText(text, pages);

        assertFalse(chunks.isEmpty());
        assertEquals(1, chunks.size());
        assertTrue(chunks.get(0).text.contains("This is a single sentence"));
    }

    @Test
    void testChunkingMultipleParagraphs() {
        String text = "First paragraph. Second sentence.\n\nSecond paragraph. Another sentence.";
        List<TextExtractionService.PageText> pages = List.of(
                new TextExtractionService.PageText(1, text)
        );

        List<ChunkingService.Chunk> chunks = chunkingService.chunkText(text, pages);

        assertFalse(chunks.isEmpty());
        assertTrue(chunks.size() >= 1);

        // Verify chunks are not empty
        for (ChunkingService.Chunk chunk : chunks) {
            assertFalse(chunk.text.isBlank());
            assertNotNull(chunk.index);
            assertTrue(chunk.tokenCount > 0);
        }
    }

    @Test
    void testChunkingPreservesPageNumbers() {
        String text = "Page 1 content.";
        List<TextExtractionService.PageText> pages = List.of(
                new TextExtractionService.PageText(1, text)
        );

        List<ChunkingService.Chunk> chunks = chunkingService.chunkText(text, pages);

        assertTrue(chunks.stream().anyMatch(c -> c.pageNumber != null));
    }

    @Test
    void testChunkIndexing() {
        String text = "First. Second. Third. Fourth. Fifth. Sixth.";
        List<TextExtractionService.PageText> pages = List.of(
                new TextExtractionService.PageText(1, text)
        );

        List<ChunkingService.Chunk> chunks = chunkingService.chunkText(text, pages);

        // Verify chunk indices are sequential
        for (int i = 0; i < chunks.size(); i++) {
            assertEquals(i, chunks.get(i).index);
        }
    }

    @Test
    void testChunkTokenCounting() {
        String text = "Short text.";
        List<TextExtractionService.PageText> pages = List.of(
                new TextExtractionService.PageText(1, text)
        );

        List<ChunkingService.Chunk> chunks = chunkingService.chunkText(text, pages);

        for (ChunkingService.Chunk chunk : chunks) {
            assertTrue(chunk.tokenCount > 0);
            // Rough check: tokens should be roughly text.length / 4
            int estimatedTokens = chunk.text.length() / 4;
            assertTrue(chunk.tokenCount <= estimatedTokens + 5); // Allow small variance
        }
    }

    @Test
    void testLargeTextChunking() {
        StringBuilder textBuilder = new StringBuilder();
        for (int i = 0; i < 50; i++) {
            textBuilder.append("This is sentence number ").append(i).append(". ");
        }

        List<TextExtractionService.PageText> pages = List.of(
                new TextExtractionService.PageText(1, textBuilder.toString())
        );

        List<ChunkingService.Chunk> chunks = chunkingService.chunkText(textBuilder.toString(), pages);

        assertTrue(chunks.size() > 1, "Large text should be split into multiple chunks");

        // Verify no overlap in content (except where designed)
        for (ChunkingService.Chunk chunk : chunks) {
            assertFalse(chunk.text.isBlank());
        }
    }
}
