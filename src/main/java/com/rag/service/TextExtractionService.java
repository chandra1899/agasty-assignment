package com.rag.service;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

public class TextExtractionService {

    public static class ExtractedText {
        public String fullText;
        public List<PageText> pages;

        public ExtractedText(String fullText, List<PageText> pages) {
            this.fullText = fullText;
            this.pages = pages;
        }

        public ExtractedText() {}

        public String getFullText() { return fullText; }
        public void setFullText(String fullText) { this.fullText = fullText; }
        public List<PageText> getPages() { return pages; }
        public void setPages(List<PageText> pages) { this.pages = pages; }
    }

    public static class PageText {
        public int pageNumber;
        public String text;

        public PageText() {}

        public PageText(int pageNumber, String text) {
            this.pageNumber = pageNumber;
            this.text = text;
        }

        public int getPageNumber() { return pageNumber; }
        public void setPageNumber(int pageNumber) { this.pageNumber = pageNumber; }
        public String getText() { return text; }
        public void setText(String text) { this.text = text; }
    }

    public static ExtractedText extractText(MultipartFile file) throws IOException {
        String filename = file.getOriginalFilename();
        if (filename == null) {
            throw new IllegalArgumentException("File has no name");
        }

        String extension = getFileExtension(filename).toLowerCase();

        return switch (extension) {
            case "pdf" -> extractFromPdf(file);
            case "docx" -> extractFromDocx(file);
            case "txt" -> extractFromTxt(file);
            case "markdown", "md" -> extractFromMarkdown(file);
            default -> throw new IllegalArgumentException("Unsupported file type: " + extension);
        };
    }

    private static ExtractedText extractFromPdf(MultipartFile file) throws IOException {
        try (PDDocument document = Loader.loadPDF(file.getBytes())) {
            PDFTextStripper stripper = new PDFTextStripper();
            StringBuilder fullText = new StringBuilder();
            List<PageText> pages = new ArrayList<>();

            int numPages = document.getNumberOfPages();
            for (int pageNum = 1; pageNum <= numPages; pageNum++) {
                stripper.setStartPage(pageNum);
                stripper.setEndPage(pageNum);
                String pageText = stripper.getText(document).trim();
                if (!pageText.isEmpty()) {
                    fullText.append(pageText).append("\n");
                    pages.add(new PageText(pageNum, pageText));
                }
            }

            return new ExtractedText(fullText.toString().trim(), pages);
        }
    }

    private static ExtractedText extractFromDocx(MultipartFile file) throws IOException {
        try (XWPFDocument document = new XWPFDocument(file.getInputStream())) {
            StringBuilder fullText = new StringBuilder();
            List<PageText> pages = new ArrayList<>();

            for (XWPFParagraph paragraph : document.getParagraphs()) {
                String text = paragraph.getText();
                if (!text.isBlank()) {
                    fullText.append(text).append("\n");
                }
            }

            pages.add(new PageText(1, fullText.toString().trim()));
            return new ExtractedText(fullText.toString().trim(), pages);
        }
    }

    private static ExtractedText extractFromTxt(MultipartFile file) throws IOException {
        String content = new String(file.getBytes(), StandardCharsets.UTF_8);
        List<PageText> pages = new ArrayList<>();
        pages.add(new PageText(1, content.trim()));
        return new ExtractedText(content.trim(), pages);
    }

    private static ExtractedText extractFromMarkdown(MultipartFile file) throws IOException {
        String content = new String(file.getBytes(), StandardCharsets.UTF_8);
        List<PageText> pages = new ArrayList<>();
        pages.add(new PageText(1, content.trim()));
        return new ExtractedText(content.trim(), pages);
    }

    private static String getFileExtension(String filename) {
        int lastDot = filename.lastIndexOf('.');
        if (lastDot > 0) {
            return filename.substring(lastDot + 1);
        }
        return "";
    }
}
