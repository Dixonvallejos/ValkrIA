package com.qwenchat;

import org.apache.tika.exception.TikaException;
import org.apache.tika.metadata.Metadata;
import org.apache.tika.metadata.TikaCoreProperties;
import org.apache.tika.parser.AutoDetectParser;
import org.apache.tika.parser.ParseContext;
import org.apache.tika.sax.BodyContentHandler;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.xml.sax.SAXException;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;

@Service
public class DocumentTextExtractor {

    private static final int MAX_DOCUMENT_CHARS = 200_000;
    private static final int MAX_TOTAL_CHARS = 600_000;
    private final AutoDetectParser parser = new AutoDetectParser();

    public String extract(List<MultipartFile> documents) {
        if (documents == null || documents.isEmpty()) {
            return "";
        }

        StringBuilder content = new StringBuilder();

        for (MultipartFile document : documents) {
            if (document == null || document.isEmpty()) {
                continue;
            }

            if (content.length() >= MAX_TOTAL_CHARS) {
                content.append("\n\n[Se omitieron documentos porque se alcanzo el limite de texto para esta consulta.]");
                break;
            }

            String text = extractSingle(document);

            content.append("\n\n--- Documento: ")
                    .append(document.getOriginalFilename())
                    .append(" ---\n");
            appendWithinLimit(content, text);
        }

        return content.toString().trim();
    }

    private void appendWithinLimit(StringBuilder content, String text) {
        int remaining = MAX_TOTAL_CHARS - content.length();

        if (text.length() <= remaining) {
            content.append(text);
            return;
        }

        content.append(text, 0, Math.max(0, remaining));
        content.append("\n[Documento truncado por limite de texto.]");
    }

    private String extractSingle(MultipartFile document) {
        try (InputStream inputStream = document.getInputStream()) {
            BodyContentHandler handler = new BodyContentHandler(MAX_DOCUMENT_CHARS);
            Metadata metadata = new Metadata();
            metadata.set(TikaCoreProperties.RESOURCE_NAME_KEY, document.getOriginalFilename());

            parser.parse(inputStream, handler, metadata, new ParseContext());
            String text = handler.toString().trim();

            if (text.isBlank()) {
                return "[No se encontro texto legible en este documento.]";
            }

            return text;
        } catch (IOException | SAXException | TikaException e) {
            return "[No se pudo leer este documento: " + e.getMessage() + "]";
        }
    }
}
