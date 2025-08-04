package com.example.ragchatbot.service;

import com.example.ragchatbot.model.DocumentChunk;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * In-memory vector store service for storing and retrieving document chunks with embeddings.
 * This service provides similarity search functionality using cosine similarity.
 */
@Service
public class VectorStoreService {
    
    private static final Logger logger = LoggerFactory.getLogger(VectorStoreService.class);
    
    // In-memory storage using ConcurrentHashMap for thread safety
    private final Map<String, DocumentChunk> chunks = new ConcurrentHashMap<>();
    
    private final EmbeddingService embeddingService;
    
    @Value("${app.rag.top-k:3}")
    private int topK;
    
    @Value("${app.rag.similarity-threshold:0.7}")
    private double similarityThreshold;

    @Autowired
    public VectorStoreService(EmbeddingService embeddingService) {
        this.embeddingService = embeddingService;
    }

    /**
     * Stores a list of document chunks with their embeddings in the vector store.
     * 
     * @param chunks List of document chunks to store
     */
    public void storeChunks(List<DocumentChunk> chunks) {
        logger.info("Storing {} chunks in vector store", chunks.size());
        
        for (DocumentChunk chunk : chunks) {
            if (chunk.getEmbedding() != null) {
                this.chunks.put(chunk.getId(), chunk);
                logger.debug("Stored chunk: {}", chunk.getId());
            } else {
                logger.warn("Skipping chunk {} - no embedding available", chunk.getId());
            }
        }
        
        logger.info("Successfully stored {} chunks in vector store", this.chunks.size());
    }

    /**
     * Stores a single document chunk with its embedding.
     * 
     * @param chunk The document chunk to store
     */
    public void storeChunk(DocumentChunk chunk) {
        if (chunk.getEmbedding() != null) {
            chunks.put(chunk.getId(), chunk);
            logger.debug("Stored chunk: {}", chunk.getId());
        } else {
            logger.warn("Cannot store chunk {} - no embedding available", chunk.getId());
        }
    }

    /**
     * Finds the most similar chunks to a query embedding using cosine similarity.
     * 
     * @param queryEmbedding The embedding of the query text
     * @return List of most similar document chunks, sorted by similarity score
     */
    public List<DocumentChunk> findSimilarChunks(List<Float> queryEmbedding) {
        logger.info("Searching for similar chunks with top-k: {}", topK);
        
        if (chunks.isEmpty()) {
            logger.warn("Vector store is empty, no chunks to search");
            return new ArrayList<>();
        }

        // Calculate similarity scores for all chunks
        List<Map.Entry<String, Double>> allSimilarityScores = chunks.entrySet().stream()
                .map(entry -> {
                    DocumentChunk chunk = entry.getValue();
                    double similarity = embeddingService.calculateCosineSimilarity(
                            queryEmbedding, chunk.getEmbedding());
                    return new AbstractMap.SimpleEntry<>(entry.getKey(), similarity);
                })
                .sorted(Map.Entry.<String, Double>comparingByValue().reversed())
                .collect(Collectors.toList());

        // Log all similarity scores for debugging
        logger.info("=== ALL SIMILARITY SCORES ===");
        for (int i = 0; i < Math.min(allSimilarityScores.size(), 10); i++) {
            Map.Entry<String, Double> entry = allSimilarityScores.get(i);
            DocumentChunk chunk = chunks.get(entry.getKey());
            logger.info("Rank {}: {} (score: {:.4f}) - Source: {}", 
                i + 1, entry.getKey(), entry.getValue(), chunk.getSourceDocument());
        }
        logger.info("=== END ALL SIMILARITY SCORES ===");

        // Filter by threshold and limit to top-k
        List<Map.Entry<String, Double>> similarityScores = allSimilarityScores.stream()
                .filter(entry -> entry.getValue() >= similarityThreshold)
                .limit(topK)
                .collect(Collectors.toList());

        // Convert to DocumentChunk objects and add similarity scores
        List<DocumentChunk> similarChunks = similarityScores.stream()
                .map(entry -> {
                    DocumentChunk chunk = chunks.get(entry.getKey());
                    if (chunk != null) {
                        // Create a copy with similarity score for logging
                        DocumentChunk chunkWithScore = new DocumentChunk(
                            chunk.getId(),
                            chunk.getContent(),
                            chunk.getEmbedding(),
                            chunk.getSourceDocument(),
                            chunk.getChunkIndex()
                        );
                        chunkWithScore.setSimilarityScore(entry.getValue());
                        return chunkWithScore;
                    }
                    return null;
                })
                .filter(Objects::nonNull)
                .collect(Collectors.toList());

        // Log detailed similarity information
        logger.info("=== SIMILARITY SEARCH RESULTS ===");
        logger.info("Query threshold: {}", similarityThreshold);
        logger.info("Top-k setting: {}", topK);
        logger.info("Total chunks in store: {}", chunks.size());
        logger.info("Chunks above threshold: {}", similarChunks.size());
        
        // If no chunks above threshold, use the top chunks anyway (fallback)
        if (similarChunks.isEmpty() && !allSimilarityScores.isEmpty()) {
            logger.warn("No chunks above threshold {}. Using top {} chunks as fallback.", similarityThreshold, topK);
            similarityScores = allSimilarityScores.stream()
                    .limit(topK)
                    .collect(Collectors.toList());
            
            // Convert to DocumentChunk objects and add similarity scores
            similarChunks = similarityScores.stream()
                    .map(entry -> {
                        DocumentChunk chunk = chunks.get(entry.getKey());
                        if (chunk != null) {
                            DocumentChunk chunkWithScore = new DocumentChunk(
                                chunk.getId(),
                                chunk.getContent(),
                                chunk.getEmbedding(),
                                chunk.getSourceDocument(),
                                chunk.getChunkIndex()
                            );
                            chunkWithScore.setSimilarityScore(entry.getValue());
                            return chunkWithScore;
                        }
                        return null;
                    })
                    .filter(Objects::nonNull)
                    .collect(Collectors.toList());
        }
        
        for (int i = 0; i < similarChunks.size(); i++) {
            DocumentChunk chunk = similarChunks.get(i);
            logger.info("Rank {}: {} (score: {:.4f})", 
                i + 1, chunk.getId(), chunk.getSimilarityScore());
        }
        logger.info("=== END SIMILARITY SEARCH ===");
        
        return similarChunks;
    }

    /**
     * Clears all stored chunks from the vector store.
     */
    public void clearAllChunks() {
        logger.info("Clearing all chunks from vector store");
        chunks.clear();
    }

    /**
     * Removes chunks from a specific document.
     * 
     * @param documentName The name of the document whose chunks should be removed
     */
    public void removeChunksByDocument(String documentName) {
        logger.info("Removing chunks for document: {}", documentName);
        
        List<String> chunksToRemove = chunks.values().stream()
                .filter(chunk -> documentName.equals(chunk.getSourceDocument()))
                .map(DocumentChunk::getId)
                .collect(Collectors.toList());
        
        chunksToRemove.forEach(chunks::remove);
        logger.info("Removed {} chunks for document: {}", chunksToRemove.size(), documentName);
    }

    /**
     * Gets the total number of chunks stored in the vector store.
     * 
     * @return The number of stored chunks
     */
    public int getChunkCount() {
        return chunks.size();
    }

    /**
     * Gets all chunks stored in the vector store.
     * 
     * @return List of all stored chunks
     */
    public List<DocumentChunk> getAllChunks() {
        return new ArrayList<>(chunks.values());
    }

    /**
     * Gets chunks from a specific document.
     * 
     * @param documentName The name of the document
     * @return List of chunks from the specified document
     */
    public List<DocumentChunk> getChunksByDocument(String documentName) {
        return chunks.values().stream()
                .filter(chunk -> documentName.equals(chunk.getSourceDocument()))
                .sorted(Comparator.comparing(DocumentChunk::getChunkIndex))
                .collect(Collectors.toList());
    }

    /**
     * Gets statistics about the vector store.
     * 
     * @return Map containing statistics
     */
    public Map<String, Object> getStatistics() {
        Map<String, Object> stats = new HashMap<>();
        stats.put("totalChunks", chunks.size());
        stats.put("topK", topK);
        stats.put("similarityThreshold", similarityThreshold);
        
        // Count chunks by document
        Map<String, Long> chunksByDocument = chunks.values().stream()
                .collect(Collectors.groupingBy(
                        DocumentChunk::getSourceDocument,
                        Collectors.counting()));
        stats.put("chunksByDocument", chunksByDocument);
        
        return stats;
    }
} 