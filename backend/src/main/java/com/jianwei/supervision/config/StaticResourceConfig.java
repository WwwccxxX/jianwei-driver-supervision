package com.jianwei.supervision.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.nio.file.Path;
import java.nio.file.Paths;

@Configuration
public class StaticResourceConfig implements WebMvcConfigurer {
    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        Path runtimeRoot = Paths.get(System.getProperty("user.dir"), "runtime-data");
        Path evidencePath = runtimeRoot.resolve("evidence");
        Path uploadPath = runtimeRoot.resolve("uploads");
        Path playbackPath = runtimeRoot.resolve("playback");
        Path audioPath = Paths.get(System.getProperty("user.dir"), "..", "public", "audio").normalize();
        registry.addResourceHandler("/evidence/**")
                .addResourceLocations(evidencePath.toUri().toString() + "/");
        registry.addResourceHandler("/uploads/**")
                .addResourceLocations(uploadPath.toUri().toString() + "/");
        registry.addResourceHandler("/playback/**")
                .addResourceLocations(playbackPath.toUri().toString() + "/");
        registry.addResourceHandler("/audio/**")
                .addResourceLocations(audioPath.toUri().toString() + "/");
    }
}
