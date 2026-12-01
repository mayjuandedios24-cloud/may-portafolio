package com.example.demo.util;

import jakarta.servlet.ServletContext;
import jakarta.servlet.http.Part;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public class FileUploadUtil {

    /**
     * Determina el directorio principal donde se guardan los archivos subidos.
     * Soporta entorno local (src/main/webapp/uploads) y Docker/Render (UPLOAD_DIR o webapp/uploads).
     */
    public static File getPrimaryUploadDirectory(ServletContext context) {
        String envDir = System.getenv("UPLOAD_DIR");
        if (envDir != null && !envDir.trim().isEmpty()) {
            File dir = new File(envDir.trim());
            if (!dir.exists()) dir.mkdirs();
            if (dir.isDirectory()) return dir;
        }

        if (context != null) {
            String realPath = context.getRealPath("/uploads");
            if (realPath != null && !realPath.trim().isEmpty()) {
                File dir = new File(realPath);
                if (!dir.exists()) dir.mkdirs();
                return dir;
            }
        }

        File localWebapp = new File(System.getProperty("user.dir"),
                "src" + File.separator + "main" + File.separator + "webapp");
        if (localWebapp.isDirectory()) {
            File dir = new File(localWebapp, "uploads");
            if (!dir.exists()) dir.mkdirs();
            return dir;
        }

        File dir = new File(System.getProperty("user.dir"), "uploads");
        if (!dir.exists()) dir.mkdirs();
        return dir;
    }

    /**
     * Busca un archivo subido en todas las rutas candidatas (local, Tomcat embebido, Docker/Render).
     */
    public static File findUploadedFile(ServletContext context, String rawFileName) {
        if (rawFileName == null || rawFileName.trim().isEmpty()) return null;
        String cleanName = new File(rawFileName.trim()).getName();
        if (cleanName.isEmpty() || ".".equals(cleanName) || "..".equals(cleanName)) return null;

        for (File dir : getCandidateUploadDirectories(context)) {
            File candidate = new File(dir, cleanName);
            if (candidate.exists() && candidate.isFile()) {
                return candidate;
            }
        }
        return null;
    }

    /**
     * Copia el archivo a src/main/webapp/uploads en desarrollo local si difiere del directorio primario.
     */
    public static void mirrorToLocalWebappUploads(File sourceFile, String fileName) {
        if (sourceFile == null || !sourceFile.exists() || fileName == null) return;
        try {
            File webappDir = new File(System.getProperty("user.dir"),
                    "src" + File.separator + "main" + File.separator + "webapp");
            if (!webappDir.isDirectory()) return;

            File localDir = new File(webappDir, "uploads");
            if (!localDir.exists()) localDir.mkdirs();

            File localFile = new File(localDir, fileName);
            if (!sourceFile.getCanonicalPath().equals(localFile.getCanonicalPath())) {
                Files.copy(sourceFile.toPath(), localFile.toPath(), StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (Exception ignored) {}
    }

    private static List<File> getCandidateUploadDirectories(ServletContext context) {
        Set<String> seen = new LinkedHashSet<>();
        List<File> dirs = new ArrayList<>();

        String envDir = System.getenv("UPLOAD_DIR");
        if (envDir != null && !envDir.trim().isEmpty()) {
            addDirIfUnique(new File(envDir.trim()), seen, dirs);
        }

        if (context != null) {
            String realPath = context.getRealPath("/uploads");
            if (realPath != null && !realPath.trim().isEmpty()) {
                addDirIfUnique(new File(realPath), seen, dirs);
            }
        }

        String userDir = System.getProperty("user.dir");
        addDirIfUnique(new File(userDir, "src" + File.separator + "main" + File.separator + "webapp" + File.separator + "uploads"), seen, dirs);
        addDirIfUnique(new File(userDir, "webapp" + File.separator + "uploads"), seen, dirs);
        addDirIfUnique(new File(userDir, "uploads"), seen, dirs);
        addDirIfUnique(new File("src" + File.separator + "main" + File.separator + "webapp" + File.separator + "uploads"), seen, dirs);
        addDirIfUnique(new File("webapp" + File.separator + "uploads"), seen, dirs);
        addDirIfUnique(new File("uploads"), seen, dirs);

        return dirs;
    }

    private static void addDirIfUnique(File dir, Set<String> seen, List<File> dirs) {
        try {
            String key = dir.getCanonicalPath();
            if (seen.add(key)) {
                dirs.add(dir);
            }
        } catch (Exception e) {
            String key = dir.getAbsolutePath();
            if (seen.add(key)) {
                dirs.add(dir);
            }
        }
    }

    public static String guardarImagen(Part filePart, ServletContext context, String prefix) {
        if (filePart == null || filePart.getSize() <= 0) return null;
        try {
            String submitted = filePart.getSubmittedFileName();
            if (submitted == null || submitted.trim().isEmpty()) return null;

            String clean = new File(submitted).getName().replaceAll("[^a-zA-Z0-9._-]", "_");
            String nombre = prefix + "_" + System.currentTimeMillis() + "_" + clean;

            // 1. Guardar en el directorio principal de ejecución del webapp
            File dir = getPrimaryUploadDirectory(context);
            File destFile = new File(dir, nombre);
            filePart.write(destFile.getAbsolutePath());

            // 2. Copiar a src/main/webapp/uploads si está en entorno local para que no se pierda al reiniciar
            mirrorToLocalWebappUploads(destFile, nombre);

            return "uploads/" + nombre;
        } catch (Exception e) {
            System.err.println("[FileUploadUtil] Error al procesar subida de imagen: " + e.getMessage());
            return null;
        }
    }
}
