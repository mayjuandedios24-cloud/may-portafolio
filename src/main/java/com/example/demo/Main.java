package com.example.demo;

import org.apache.catalina.WebResourceRoot;
import org.apache.catalina.core.StandardContext;
import org.apache.catalina.startup.Tomcat;
import org.apache.catalina.webresources.DirResourceSet;
import org.apache.catalina.webresources.StandardRoot;

import java.io.File;

public class Main {

    public static void main(String[] args) throws Exception {
        // Leer puerto desde variable de entorno PORT (utilizado por plataformas cloud
        // como Render)
        String envPort = System.getenv("PORT");
        int port = (envPort != null && !envPort.trim().isEmpty()) ? Integer.parseInt(envPort.trim()) : 8080;

        Tomcat tomcat = new Tomcat();
        tomcat.setPort(port);
        tomcat.getConnector();

        String webappDir = new File("src/main/webapp").getAbsolutePath();
        if (!new File(webappDir).exists()) {
            webappDir = new File("webapp").getAbsolutePath();
        }

        // Asegurar que la carpeta de uploads exista dentro del webapp (local y Docker/Render)
        File uploadsInWebapp = new File(webappDir, "uploads");
        if (!uploadsInWebapp.exists()) {
            uploadsInWebapp.mkdirs();
        }

        StandardContext ctx = (StandardContext) tomcat.addWebapp("", webappDir);

        File classesDir = new File("classes");
        if (!classesDir.exists()) {
            classesDir = new File("target/classes");
        }

        WebResourceRoot resources = new StandardRoot(ctx);
        boolean hasPreResources = false;

        if (classesDir.exists()) {
            resources.addPreResources(new DirResourceSet(
                    resources,
                    "/WEB-INF/classes",
                    classesDir.getAbsolutePath(),
                    "/"));
            hasPreResources = true;
        }

        // Soporte opcional para volumen externo en Docker/Render (UPLOAD_DIR)
        String envUploadDir = System.getenv("UPLOAD_DIR");
        if (envUploadDir != null && !envUploadDir.trim().isEmpty()) {
            File extUploadDir = new File(envUploadDir.trim());
            if (!extUploadDir.exists()) {
                extUploadDir.mkdirs();
            }
            if (extUploadDir.isDirectory()) {
                resources.addPreResources(new DirResourceSet(
                        resources,
                        "/uploads",
                        extUploadDir.getAbsolutePath(),
                        "/"));
                hasPreResources = true;
            }
        }

        if (hasPreResources) {
            ctx.setResources(resources);
        }

        System.out.println("====================================================================");
        System.out.println("🚀 [LMS / Portafolio] Servidor Apache Tomcat iniciado en puerto: " + port);
        System.out.println("👉 URL de Acceso Local: http://localhost:" + port + "/");
        System.out.println("====================================================================");

        tomcat.start();
        tomcat.getServer().await();
    }
}