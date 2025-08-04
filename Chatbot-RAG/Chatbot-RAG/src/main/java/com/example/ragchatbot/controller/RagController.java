package com.example.ragchatbot.controller;

import com.example.ragchatbot.model.ChatRequest;
import com.example.ragchatbot.model.ChatResponse;
import com.example.ragchatbot.model.DocumentChunk;
import com.example.ragchatbot.service.ChatService;
import com.example.ragchatbot.service.DocumentParserService;
import com.example.ragchatbot.service.EmbeddingService;
import com.example.ragchatbot.service.VectorStoreService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import jakarta.validation.Valid;
import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * REST Controller for the RAG Chatbot application.
 * Provides endpoints for uploading PDF documents and chatting with the AI.
 */
@RestController
@RequestMapping("/api/v1")
@CrossOrigin(origins = "*")
@Tag(name = "RAG Chatbot API", description = "Endpoints for uploading documents and chatting with AI")
public class RagController {
    
    private static final Logger logger = LoggerFactory.getLogger(RagController.class);
    
    private final DocumentParserService documentParserService;
    private final EmbeddingService embeddingService;
    private final VectorStoreService vectorStoreService;
    private final ChatService chatService;

    @Autowired
    public RagController(DocumentParserService documentParserService,
                        EmbeddingService embeddingService,
                        VectorStoreService vectorStoreService,
                        ChatService chatService) {
        this.documentParserService = documentParserService;
        this.embeddingService = embeddingService;
        this.vectorStoreService = vectorStoreService;
        this.chatService = chatService;
    }

    /**
     * Upload endpoint for processing PDF documents.
     * 
     * @param file The PDF file to upload and process
     * @return ResponseEntity with upload status and metadata
     */
    @Operation(
        summary = "Upload PDF Document",
        description = "Upload a PDF document to be processed and stored in the vector database for RAG functionality"
    )
    @ApiResponses(value = {
        @ApiResponse(
            responseCode = "200",
            description = "Document uploaded successfully",
            content = @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = Map.class),
                examples = @ExampleObject(
                    name = "Success Response",
                    value = """
                        {
                          "message": "Document uploaded and processed successfully",
                          "filename": "sample.pdf",
                          "chunksCreated": 15,
                          "totalChunksInStore": 15
                        }
                        """
                )
            )
        ),
        @ApiResponse(
            responseCode = "400",
            description = "Invalid file or processing error",
            content = @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = Map.class),
                examples = @ExampleObject(
                    name = "Error Response",
                    value = """
                        {
                          "error": "Invalid PDF file"
                        }
                        """
                )
            )
        ),
        @ApiResponse(
            responseCode = "500",
            description = "Internal server error",
            content = @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = Map.class)
            )
        )
    })
    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Map<String, Object>> uploadDocument(
            @Parameter(description = "PDF file to upload", required = true)
            @RequestParam("file") MultipartFile file) {
        logger.info("Received upload request for file: {}", file.getOriginalFilename());
        
        Map<String, Object> response = new HashMap<>();
        
        try {
            // Validate file
            if (file.isEmpty()) {
                response.put("error", "File is empty");
                return ResponseEntity.badRequest().body(response);
            }
            
            if (!documentParserService.isValidPdf(file)) {
                response.put("error", "Invalid PDF file");
                return ResponseEntity.badRequest().body(response);
            }
            
            // Parse PDF and extract text
            String documentText = documentParserService.parsePdf(file);
            if (documentText.trim().isEmpty()) {
                response.put("error", "PDF contains no text");
                return ResponseEntity.badRequest().body(response);
            }
            
            // Split text into chunks
            List<DocumentChunk> chunks = documentParserService.splitIntoChunks(
                    documentText, file.getOriginalFilename());
            
            // Generate embeddings for chunks
            List<String> chunkTexts = chunks.stream()
                    .map(DocumentChunk::getContent)
                    .toList();
            
            List<List<Float>> embeddings = embeddingService.generateEmbeddings(chunkTexts);
            
            // Set embeddings in chunks
            for (int i = 0; i < chunks.size(); i++) {
                chunks.get(i).setEmbedding(embeddings.get(i));
            }
            
            // Store chunks in vector store
            vectorStoreService.storeChunks(chunks);
            
            // Prepare response
            response.put("message", "Document uploaded and processed successfully");
            response.put("filename", file.getOriginalFilename());
            response.put("chunksCreated", chunks.size());
            response.put("totalChunksInStore", vectorStoreService.getChunkCount());
            
            logger.info("Successfully processed document: {} chunks created", chunks.size());
            return ResponseEntity.ok(response);
            
        } catch (IOException e) {
            logger.error("Error processing PDF file", e);
            response.put("error", "Failed to process PDF file: " + e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(response);
        } catch (Exception e) {
            logger.error("Unexpected error during upload", e);
            response.put("error", "Unexpected error: " + e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(response);
        }
    }

    /**
     * Chat endpoint for asking questions to the AI.
     * 
     * @param chatRequest The chat request containing the question
     * @return ResponseEntity with the AI's response
     */
    @Operation(
        summary = "Chat with AI",
        description = "Ask a question to the AI. If documents are loaded, uses RAG (Retrieval-Augmented Generation) to provide context-aware answers."
    )
    @ApiResponses(value = {
        @ApiResponse(
            responseCode = "200",
            description = "AI response generated successfully",
            content = @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = ChatResponse.class),
                examples = @ExampleObject(
                    name = "Success Response",
                    value = """
                        {
                          "answer": "Based on the document content, the main topic is...",
                          "modelUsed": "gpt-3.5-turbo",
                          "responseTimeMs": 1250
                        }
                        """
                )
            )
        ),
        @ApiResponse(
            responseCode = "400",
            description = "Invalid request",
            content = @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = ChatResponse.class)
            )
        ),
        @ApiResponse(
            responseCode = "500",
            description = "Internal server error",
            content = @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = ChatResponse.class)
            )
        )
    })
    @PostMapping("/chat")
    public ResponseEntity<ChatResponse> chat(
            @Parameter(description = "Chat request containing the question", required = true)
            @Valid @RequestBody ChatRequest chatRequest) {
        logger.info("Received chat request: {}", chatRequest.getQuestion());
        
        try {
            ChatResponse response;
            
            // Check if we have documents loaded for RAG
            if (chatService.hasDocuments()) {
                response = chatService.processChatRequest(chatRequest.getQuestion());
            } else {
                // Fallback to simple chat without RAG
                response = chatService.processSimpleChatRequest(chatRequest.getQuestion());
            }
            
            return ResponseEntity.ok(response);
            
        } catch (Exception e) {
            logger.error("Error processing chat request", e);
            ChatResponse errorResponse = new ChatResponse(
                    "Sorry, I encountered an error processing your request. Please try again.",
                    "error",
                    0
            );
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(errorResponse);
        }
    }

    /**
     * Get statistics about the vector store.
     * 
     * @return ResponseEntity with vector store statistics
     */
    @Operation(
        summary = "Get Vector Store Statistics",
        description = "Retrieve statistics about the vector store including total chunks, configuration, and chunks by document"
    )
    @ApiResponses(value = {
        @ApiResponse(
            responseCode = "200",
            description = "Statistics retrieved successfully",
            content = @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = Map.class),
                examples = @ExampleObject(
                    name = "Statistics Response",
                    value = """
                        {
                          "totalChunks": 15,
                          "topK": 3,
                          "similarityThreshold": 0.7,
                          "chunksByDocument": {
                            "sample.pdf": 15
                          }
                        }
                        """
                )
            )
        )
    })
    @GetMapping("/stats")
    public ResponseEntity<Map<String, Object>> getStats() {
        logger.info("Received stats request");
        
        Map<String, Object> stats = vectorStoreService.getStatistics();
        return ResponseEntity.ok(stats);
    }

    /**
     * Clear all documents from the vector store.
     * 
     * @return ResponseEntity with clear status
     */
    @Operation(
        summary = "Clear All Documents",
        description = "Remove all documents and their chunks from the vector store"
    )
    @ApiResponses(value = {
        @ApiResponse(
            responseCode = "200",
            description = "Documents cleared successfully",
            content = @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = Map.class),
                examples = @ExampleObject(
                    name = "Clear Response",
                    value = """
                        {
                          "message": "All documents cleared successfully",
                          "totalChunks": 0
                        }
                        """
                )
            )
        )
    })
    @DeleteMapping("/documents")
    public ResponseEntity<Map<String, Object>> clearDocuments() {
        logger.info("Received clear documents request");
        
        Map<String, Object> response = new HashMap<>();
        vectorStoreService.clearAllChunks();
        
        response.put("message", "All documents cleared successfully");
        response.put("totalChunks", 0);
        
        return ResponseEntity.ok(response);
    }

    /**
     * Get retrieved context for a query (for debugging purposes).
     * 
     * @param query The query to test retrieval
     * @return ResponseEntity with retrieved context details
     */
    @Operation(
        summary = "Get Retrieved Context",
        description = "Test retrieval by getting the context that would be used for a specific query (debugging endpoint)"
    )
    @ApiResponses(value = {
        @ApiResponse(
            responseCode = "200",
            description = "Retrieved context details",
            content = @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = Map.class),
                examples = @ExampleObject(
                    name = "Context Response",
                    value = """
                        {
                          "query": "What is the main topic?",
                          "chunksRetrieved": 2,
                          "chunks": [
                            {
                              "id": "chunk_1",
                              "source": "document.pdf",
                              "index": 0,
                              "similarityScore": 0.85,
                              "content": "Document content here..."
                            }
                          ]
                        }
                        """
                )
            )
        )
    })
    @GetMapping("/debug/context")
    public ResponseEntity<Map<String, Object>> getRetrievedContext(
            @Parameter(description = "Query to test retrieval", required = true)
            @RequestParam("query") String query) {
        
        logger.info("Debug request for query: {}", query);
        
        try {
            // Generate embedding for the query
            List<Float> queryEmbedding = embeddingService.generateEmbedding(query);
            
            // Find similar chunks
            List<DocumentChunk> similarChunks = vectorStoreService.findSimilarChunks(queryEmbedding);
            
            // Build response
            Map<String, Object> response = new HashMap<>();
            response.put("query", query);
            response.put("chunksRetrieved", similarChunks.size());
            
            List<Map<String, Object>> chunkDetails = similarChunks.stream()
                    .map(chunk -> {
                        Map<String, Object> chunkInfo = new HashMap<>();
                        chunkInfo.put("id", chunk.getId());
                        chunkInfo.put("source", chunk.getSourceDocument());
                        chunkInfo.put("index", chunk.getChunkIndex());
                        chunkInfo.put("similarityScore", chunk.getSimilarityScore());
                        chunkInfo.put("content", chunk.getContent());
                        chunkInfo.put("contentLength", chunk.getContent().length());
                        return chunkInfo;
                    })
                    .collect(Collectors.toList());
            
            response.put("chunks", chunkDetails);
            
            return ResponseEntity.ok(response);
            
        } catch (Exception e) {
            logger.error("Error getting retrieved context", e);
            Map<String, Object> errorResponse = new HashMap<>();
            errorResponse.put("error", "Failed to get retrieved context: " + e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(errorResponse);
        }
    }

    /**
     * Health check endpoint.
     * 
     * @return ResponseEntity with health status
     */
    @Operation(
        summary = "Health Check",
        description = "Check the health status of the application and vector store"
    )
    @ApiResponses(value = {
        @ApiResponse(
            responseCode = "200",
            description = "Application is healthy",
            content = @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = Map.class),
                examples = @ExampleObject(
                    name = "Health Response",
                    value = """
                        {
                          "status": "UP",
                          "timestamp": 1640995200000,
                          "totalChunks": 15,
                          "hasDocuments": true
                        }
                        """
                )
            )
        )
    })
    @GetMapping("/health")
    public ResponseEntity<Map<String, Object>> health() {
        Map<String, Object> health = new HashMap<>();
        health.put("status", "UP");
        health.put("timestamp", System.currentTimeMillis());
        health.put("totalChunks", vectorStoreService.getChunkCount());
        health.put("hasDocuments", chatService.hasDocuments());
        
        return ResponseEntity.ok(health);
    }
} 