package com.example.ragchatbot.service;

import com.example.ragchatbot.model.DocumentChunk;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Service responsible for parsing PDF documents and splitting them into chunks.
 * Uses Apache PDFBox for PDF text extraction and implements a sliding window
 * approach for text chunking with overlap.
 */
@Service
public class DocumentParserService {
    
    private static final Logger logger = LoggerFactory.getLogger(DocumentParserService.class);
    
    @Value("${app.rag.chunk-size:300}")
    private int chunkSize;
    
    @Value("${app.rag.chunk-overlap:50}")
    private int chunkOverlap;

    /**
     * Parses a PDF file and extracts text content.
     * 
     * @param file The PDF file to parse
     * @return The extracted text content
     * @throws IOException if the file cannot be read or parsed
     */
    public String parsePdf(MultipartFile file) throws IOException {
        logger.info("Parsing PDF file: {}", file.getOriginalFilename());
        
        try (PDDocument document = PDDocument.load(file.getInputStream())) {
            PDFTextStripper stripper = new PDFTextStripper();
            String text = stripper.getText(document);
            
            logger.info("Successfully parsed PDF with {} characters", text.length());
            return text;
        } catch (IOException e) {
            logger.error("Error parsing PDF file: {}", file.getOriginalFilename(), e);
            throw new IOException("Failed to parse PDF file: " + e.getMessage(), e);
        }
    }

    /**
     * Splits text into chunks with overlap for better context preservation.
     * Uses a sliding window approach to create overlapping chunks.
     * 
     * @param text The text to split into chunks
     * @param documentName The name of the source document
     * @return List of document chunks with unique IDs
     */
    public List<DocumentChunk> splitIntoChunks(String text, String documentName) {
        logger.info("Splitting text into chunks of size {} with overlap {}", chunkSize, chunkOverlap);
        
        List<DocumentChunk> chunks = new ArrayList<>();
        List<String> words = splitIntoWords(text);
        
        int startIndex = 0;
        int chunkIndex = 0;
        
        while (startIndex < words.size()) {
            int endIndex = Math.min(startIndex + chunkSize, words.size());
            List<String> chunkWords = words.subList(startIndex, endIndex);
            String chunkText = String.join(" ", chunkWords);
            
            // Create unique ID for the chunk
            String chunkId = UUID.randomUUID().toString();
            
            DocumentChunk chunk = new DocumentChunk(
                chunkId,
                chunkText.trim(),
                null, // Embedding will be set later
                documentName,
                chunkIndex
            );
            
            chunks.add(chunk);
            logger.debug("Created chunk {}: {} words", chunkIndex, chunkWords.size());
            
            // Move start index by chunk size minus overlap
            startIndex += (chunkSize - chunkOverlap);
            chunkIndex++;
        }
        
        logger.info("Created {} chunks from document: {}", chunks.size(), documentName);
        return chunks;
    }

    /**
     * Splits text into words, handling various whitespace and punctuation.
     * 
     * @param text The text to split
     * @return List of words
     */
    private List<String> splitIntoWords(String text) {
        if (text == null || text.trim().isEmpty()) {
            return new ArrayList<>();
        }
        
        // Split by whitespace and filter out empty strings
        String[] words = text.split("\\s+");
        List<String> result = new ArrayList<>();
        
        for (String word : words) {
            if (!word.trim().isEmpty()) {
                result.add(word.trim());
            }
        }
        
        return result;
    }

    /**
     * Validates if the uploaded file is a valid PDF.
     * 
     * @param file The file to validate
     * @return true if the file is a valid PDF, false otherwise
     */
    public boolean isValidPdf(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            return false;
        }
        
        String contentType = file.getContentType();
        String fileName = file.getOriginalFilename();
        
        // Check content type
        if (contentType != null && contentType.equals("application/pdf")) {
            return true;
        }
        
        // Check file extension as fallback
        if (fileName != null && fileName.toLowerCase().endsWith(".pdf")) {
            return true;
        }
        
        return false;
    }
} 