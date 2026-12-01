package com.example.demo.servlet;

import com.example.demo.util.FileUploadUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Map;

@WebServlet(urlPatterns = {"/download-archivo", "/ver-archivo", "/download"})
public class FileDownloadServlet extends HttpServlet {

    private static final Map<String, String> MIME_TYPES = Map.ofEntries(
            // Imágenes
            Map.entry("jpg",  "image/jpeg"),
            Map.entry("jpeg", "image/jpeg"),
            Map.entry("png",  "image/png"),
            Map.entry("webp", "image/webp"),
            Map.entry("gif",  "image/gif"),
            Map.entry("svg",  "image/svg+xml"),
            Map.entry("bmp",  "image/bmp"),
            Map.entry("ico",  "image/x-icon"),
            Map.entry("avif", "image/avif"),
            // Documentos / Texto / Código
            Map.entry("pdf",  "application/pdf"),
            Map.entry("txt",  "text/plain; charset=UTF-8"),
            Map.entry("log",  "text/plain; charset=UTF-8"),
            Map.entry("md",   "text/plain; charset=UTF-8"),
            Map.entry("csv",  "text/csv; charset=UTF-8"),
            Map.entry("java", "text/plain; charset=UTF-8"),
            Map.entry("sql",  "text/plain; charset=UTF-8"),
            Map.entry("jsp",  "text/plain; charset=UTF-8"),
            Map.entry("html", "text/html; charset=UTF-8"),
            Map.entry("htm",  "text/html; charset=UTF-8"),
            Map.entry("css",  "text/css; charset=UTF-8"),
            Map.entry("js",   "application/javascript; charset=UTF-8"),
            Map.entry("json", "application/json; charset=UTF-8"),
            Map.entry("xml",  "application/xml; charset=UTF-8"),
            // Multimedia
            Map.entry("mp4",  "video/mp4"),
            Map.entry("webm", "video/webm"),
            Map.entry("mp3",  "audio/mpeg"),
            Map.entry("wav",  "audio/wav"),
            // Comprimidos / Binarios / Office
            Map.entry("zip",  "application/zip"),
            Map.entry("rar",  "application/x-rar-compressed"),
            Map.entry("7z",   "application/x-7z-compressed"),
            Map.entry("tar",  "application/x-tar"),
            Map.entry("gz",   "application/gzip"),
            Map.entry("apk",  "application/vnd.android.package-archive"),
            Map.entry("jar",  "application/java-archive"),
            Map.entry("doc",  "application/msword"),
            Map.entry("docx", "application/vnd.openxmlformats-officedocument.wordprocessingml.document"),
            Map.entry("xls",  "application/vnd.ms-excel"),
            Map.entry("xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"),
            Map.entry("ppt",  "application/vnd.ms-powerpoint"),
            Map.entry("pptx", "application/vnd.openxmlformats-officedocument.presentationml.presentation")
    );

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        String nombre = request.getParameter("nombre");
        if (nombre == null || nombre.trim().isEmpty()) {
            nombre = request.getParameter("file");
        }
        if (nombre == null || nombre.trim().isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND, "Nombre de archivo no especificado");
            return;
        }

        try {
            nombre = URLDecoder.decode(nombre, StandardCharsets.UTF_8);
        } catch (IllegalArgumentException ignored) {
            // Mantener valor original si no contiene secuencias URL válidas
        }

        // Protección contra Directory Traversal
        String cleanName = new File(nombre).getName();
        File file = FileUploadUtil.findUploadedFile(getServletContext(), cleanName);

        if (file == null || !file.exists() || file.isDirectory()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND,
                    "El archivo solicitado no existe en el servidor: " + cleanName);
            return;
        }

        String contentType = resolveContentType(file.getName());
        String disposition = resolveDisposition(request, contentType);

        String safeHeaderName = cleanName.replace("\"", "_");
        String encodedName = URLEncoder.encode(cleanName, StandardCharsets.UTF_8).replace("+", "%20");

        response.setContentType(contentType);
        response.setContentLengthLong(file.length());
        response.setHeader("X-Content-Type-Options", "nosniff");
        response.setHeader("Content-Disposition",
                disposition + "; filename=\"" + safeHeaderName + "\"; filename*=UTF-8''" + encodedName);

        try (InputStream in = new FileInputStream(file);
             OutputStream out = response.getOutputStream()) {
            byte[] buffer = new byte[8192];
            int bytesRead;
            while ((bytesRead = in.read(buffer)) != -1) {
                out.write(buffer, 0, bytesRead);
            }
        }
    }

    private String resolveContentType(String fileName) {
        String ext = "";
        int dot = fileName.lastIndexOf('.');
        if (dot >= 0 && dot < fileName.length() - 1) {
            ext = fileName.substring(dot + 1).toLowerCase(Locale.ROOT);
        }

        String mapped = MIME_TYPES.get(ext);
        if (mapped != null) {
            return mapped;
        }

        String detected = getServletContext().getMimeType(fileName);
        return (detected != null && !detected.isBlank()) ? detected : "application/octet-stream";
    }

    private String resolveDisposition(HttpServletRequest request, String contentType) {
        String uri = request.getRequestURI();
        if (uri != null && uri.endsWith("/ver-archivo")) {
            return "inline";
        }

        String downloadParam = request.getParameter("download");
        String modoParam = request.getParameter("modo");
        String dispositionParam = request.getParameter("disposition");

        if ("true".equalsIgnoreCase(downloadParam)
                || "1".equals(downloadParam)
                || "download".equalsIgnoreCase(modoParam)
                || "attachment".equalsIgnoreCase(dispositionParam)) {
            return "attachment";
        }

        if ("false".equalsIgnoreCase(downloadParam)
                || "inline".equalsIgnoreCase(modoParam)
                || "inline".equalsIgnoreCase(dispositionParam)
                || "true".equalsIgnoreCase(request.getParameter("inline"))) {
            return "inline";
        }

        return isBrowserViewable(contentType) ? "inline" : "attachment";
    }

    private boolean isBrowserViewable(String contentType) {
        if (contentType == null) return false;
        String base = contentType.split(";")[0].trim().toLowerCase(Locale.ROOT);
        return base.startsWith("image/")
                || base.startsWith("text/")
                || base.startsWith("video/")
                || base.startsWith("audio/")
                || "application/pdf".equals(base)
                || "application/json".equals(base)
                || "application/xml".equals(base)
                || "application/javascript".equals(base);
    }
}
