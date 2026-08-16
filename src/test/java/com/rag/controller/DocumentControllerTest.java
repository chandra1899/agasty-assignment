package com.rag.controller;

import com.rag.service.DocumentIngestionService;
import com.rag.service.DocumentService;
import com.rag.entity.Document;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.hamcrest.Matchers.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ExtendWith(MockitoExtension.class)
class DocumentControllerTest {

    private MockMvc mockMvc;

    @Mock
    private DocumentIngestionService ingestionService;

    @Mock
    private DocumentService documentService;

    @Autowired
    private WebApplicationContext webApplicationContext;

    private String tenantId = "tenant-1";

    @BeforeEach
    void setUp() {
        // Create a DocumentController with mocked services
        DocumentController controller = new DocumentController(ingestionService, documentService);
        mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    @Test
    void testUploadDocumentSuccess() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "test.txt",
                "text/plain",
                "Test content".getBytes()
        );

        when(ingestionService.initiateIngestion(eq(tenantId), any(), anyString(), anyString()))
                .thenReturn("doc-uuid");

        mockMvc.perform(multipart("/api/v1/documents")
                .file(file)
                .param("title", "Test Document")
                .param("category", "FEES")
                .header("X-Tenant-Id", tenantId))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.id", is("doc-uuid")))
                .andExpect(jsonPath("$.data.status", is("PROCESSING")));
    }

    @Test
    void testUploadDocumentEmptyFile() throws Exception {
        MockMultipartFile emptyFile = new MockMultipartFile(
                "file",
                "test.txt",
                "text/plain",
                new byte[0]
        );

        mockMvc.perform(multipart("/api/v1/documents")
                .file(emptyFile)
                .header("X-Tenant-Id", tenantId))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success", is(false)))
                .andExpect(jsonPath("$.code", is("VALIDATION_ERROR")));
    }

    @Test
    void testListDocuments() throws Exception {
        Document doc1 = createTestDocument("doc-1", "Document 1");
        Document doc2 = createTestDocument("doc-2", "Document 2");

        Page<com.rag.dto.DocumentResponse> page = new PageImpl<>(
                List.of(
                        com.rag.dto.DocumentResponse.from(doc1, 5),
                        com.rag.dto.DocumentResponse.from(doc2, 8)
                ),
                PageRequest.of(0, 10),
                2
        );

        when(documentService.listDocuments(eq(tenantId), any()))
                .thenReturn(page);

        mockMvc.perform(get("/api/v1/documents?page=0&size=10")
                .header("X-Tenant-Id", tenantId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.content", hasSize(2)))
                .andExpect(jsonPath("$.data.totalElements", is(2)));
    }

    @Test
    void testListDocumentsInvalidPage() throws Exception {
        mockMvc.perform(get("/api/v1/documents?page=-1&size=10")
                .header("X-Tenant-Id", tenantId))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code", is("VALIDATION_ERROR")));
    }

    @Test
    void testGetDocument() throws Exception {
        Document doc = createTestDocument("doc-1", "Test Document");

        when(documentService.getDocument("doc-1", tenantId))
                .thenReturn(Optional.of(doc));
        when(documentService.getChunkCount("doc-1", tenantId))
                .thenReturn(5);

        mockMvc.perform(get("/api/v1/documents/doc-1")
                .header("X-Tenant-Id", tenantId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.id", is("doc-1")))
                .andExpect(jsonPath("$.data.chunkCount", is(5)));
    }

    @Test
    void testGetDocumentNotFound() throws Exception {
        when(documentService.getDocument("nonexistent", tenantId))
                .thenReturn(Optional.empty());

        mockMvc.perform(get("/api/v1/documents/nonexistent")
                .header("X-Tenant-Id", tenantId))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code", is("RESOURCE_NOT_FOUND")));
    }

    @Test
    void testDeleteDocument() throws Exception {
        Document doc = createTestDocument("doc-1", "Test Document");

        when(documentService.getDocument("doc-1", tenantId))
                .thenReturn(Optional.of(doc));

        mockMvc.perform(delete("/api/v1/documents/doc-1")
                .header("X-Tenant-Id", tenantId))
                .andExpect(status().isNoContent());

        verify(documentService, times(1)).deleteDocument("doc-1", tenantId);
    }

    @Test
    void testMissingTenantHeader() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "test.txt",
                "text/plain",
                "Test content".getBytes()
        );

        mockMvc.perform(multipart("/api/v1/documents")
                .file(file))
                .andExpect(status().isBadRequest());
    }

    // Helper method
    private Document createTestDocument(String id, String title) {
        Document doc = new Document();
        doc.setId(id);
        doc.setTenantId(tenantId);
        doc.setTitle(title);
        doc.setFilename(title + ".pdf");
        doc.setFileSizeBytes(1024L);
        doc.setStatus(Document.DocumentStatus.READY);
        doc.setCreatedAt(LocalDateTime.now());
        doc.setUpdatedAt(LocalDateTime.now());
        return doc;
    }
}
