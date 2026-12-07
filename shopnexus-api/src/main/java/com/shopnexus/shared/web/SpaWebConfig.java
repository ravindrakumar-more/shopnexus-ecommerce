package com.shopnexus.shared.web;

import java.io.IOException;

import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.resource.PathResourceResolver;

/**
 * Single-application mode (root Dockerfile): the React build is packaged into {@code classpath:/static}. Real files
 * are served as-is; any other non-API path (e.g. {@code /orders/SN123}) falls back to {@code index.html} so the
 * client-side router can handle it. Without a bundled UI (API-only image) nothing is served and the API is unaffected.
 */
@Configuration(proxyBeanMethods = false)
class SpaWebConfig implements WebMvcConfigurer {

    private static final Resource INDEX = new ClassPathResource("static/index.html");

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        registry.addResourceHandler("/**")
                .addResourceLocations("classpath:/static/")
                .resourceChain(true)
                .addResolver(new PathResourceResolver() {
                    @Override
                    protected Resource getResource(String path, Resource location) throws IOException {
                        Resource requested = location.createRelative(path);
                        if (requested.exists() && requested.isReadable()) return requested;
                        boolean backendPath = path.startsWith("api/") || path.startsWith("actuator")
                                || path.startsWith("v3/") || path.startsWith("swagger-ui");
                        boolean looksLikeFile = path.substring(path.lastIndexOf('/') + 1).contains(".");
                        return !backendPath && !looksLikeFile && INDEX.exists() ? INDEX : null;
                    }
                });
    }
}
