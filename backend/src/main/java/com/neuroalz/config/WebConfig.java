package com.neuroalz.config;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.nio.file.Path;
import java.nio.file.Paths;

@Configuration
public class WebConfig implements WebMvcConfigurer {

    @Value("${file.upload-dir}")
    private String uploadDir;

    @Autowired
    private AuthInterceptor authInterceptor;

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(authInterceptor)
                .addPathPatterns("/patient/**", "/caregiver/**"); // Apply strictly to these paths for now
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        Path uploadPath = Paths.get(uploadDir);
        
        registry.addResourceHandler("/" + uploadDir + "**")
                .addResourceLocations(uploadPath.toAbsolutePath().toUri().toString());
                
        Path conversationPath = Paths.get("uploads/conversations/");
        registry.addResourceHandler("/uploads/conversations/**")
                .addResourceLocations(conversationPath.toAbsolutePath().toUri().toString());
    }
}
