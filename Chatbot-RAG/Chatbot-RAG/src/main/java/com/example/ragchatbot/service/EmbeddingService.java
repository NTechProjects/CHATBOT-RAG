package com.example.ragchatbot.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.embedding.EmbeddingClient;
import org.springframework.ai.embedding.EmbeddingRequest;
import org.springframework.ai.embedding.EmbeddingResponse;
import org.springframework.ai.embedding.EmbeddingOptions;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Service responsible for generating embeddings for text using Spring AI's EmbeddingClient.
 * This service handles the conversion of text to vector representations for similarity search.
 */
@Service
public class EmbeddingService {
    
    private static final Logger logger = LoggerFactory.getLogger(EmbeddingService.class);
    
    private final EmbeddingClient embeddingClient;

    @Autowired
    public EmbeddingService(EmbeddingClient embeddingClient) {
        this.embeddingClient = embeddingClient;
    }

    /**
     * Generates embeddings for a single text input.
     * 
     * @param text The text to generate embeddings for
     * @return List of float values representing the embedding vector
     */
    public List<Float> generateEmbedding(String text) {
        logger.debug("Generating embedding for text: {}", text.substring(0, Math.min(text.length(), 100)));
        
        try {
            EmbeddingRequest request = new EmbeddingRequest(List.of(text), null);
            
            EmbeddingResponse response = embeddingClient.call(request);
            List<Double> embedding = response.getResult().getOutput();
            
            // Convert List<Double> to List<Float>
            List<Float> embeddingList = new ArrayList<>();
            for (Double d : embedding) {
                embeddingList.add(d.floatValue());
            }
            
            logger.debug("Generated embedding with {} dimensions", embeddingList.size());
            return embeddingList;
            
        } catch (Exception e) {
            logger.error("Error generating embedding for text", e);
            throw new RuntimeException("Failed to generate embedding: " + e.getMessage(), e);
        }
    }

    /**
     * Generates embeddings for multiple text inputs in batch.
     * 
     * @param texts List of texts to generate embeddings for
     * @return List of embedding vectors
     */
    public List<List<Float>> generateEmbeddings(List<String> texts) {
        logger.info("Generating embeddings for {} texts", texts.size());
        
        try {
            EmbeddingRequest request = new EmbeddingRequest(texts, null);
            
            EmbeddingResponse response = embeddingClient.call(request);
            List<List<Double>> embeddings = response.getResults().stream()
                    .map(result -> result.getOutput())
                    .toList();
            
            // Convert List<List<Double>> to List<List<Float>>
            List<List<Float>> embeddingLists = new ArrayList<>();
            for (List<Double> embedding : embeddings) {
                List<Float> embeddingList = new ArrayList<>();
                for (Double d : embedding) {
                    embeddingList.add(d.floatValue());
                }
                embeddingLists.add(embeddingList);
            }
            
            logger.info("Generated {} embeddings", embeddingLists.size());
            return embeddingLists;
            
        } catch (Exception e) {
            logger.error("Error generating embeddings for batch", e);
            throw new RuntimeException("Failed to generate embeddings: " + e.getMessage(), e);
        }
    }

    /**
     * Calculates cosine similarity between two embedding vectors.
     * 
     * @param embedding1 First embedding vector
     * @param embedding2 Second embedding vector
     * @return Cosine similarity score between 0 and 1
     */
    public double calculateCosineSimilarity(List<Float> embedding1, List<Float> embedding2) {
        if (embedding1.size() != embedding2.size()) {
            throw new IllegalArgumentException("Embedding dimensions must match");
        }
        
        double dotProduct = 0.0;
        double norm1 = 0.0;
        double norm2 = 0.0;
        
        for (int i = 0; i < embedding1.size(); i++) {
            double val1 = embedding1.get(i);
            double val2 = embedding2.get(i);
            
            dotProduct += val1 * val2;
            norm1 += val1 * val1;
            norm2 += val2 * val2;
        }
        
        double denominator = Math.sqrt(norm1) * Math.sqrt(norm2);
        if (denominator == 0.0) {
            return 0.0;
        }
        
        return dotProduct / denominator;
    }

    /**
     * Validates that an embedding vector has the expected dimensions.
     * 
     * @param embedding The embedding vector to validate
     * @param expectedDimensions The expected number of dimensions
     * @return true if the embedding has the correct dimensions, false otherwise
     */
    public boolean validateEmbeddingDimensions(List<Float> embedding, int expectedDimensions) {
        if (embedding == null) {
            logger.warn("Embedding is null");
            return false;
        }
        
        if (embedding.size() != expectedDimensions) {
            logger.warn("Embedding has {} dimensions, expected {}", embedding.size(), expectedDimensions);
            return false;
        }
        
        return true;
    }
} 