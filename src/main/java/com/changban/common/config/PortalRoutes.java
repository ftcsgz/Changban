package com.changban.common.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ViewControllerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** History fallback only for client pages. API and missing asset errors remain HTTP errors. */
@Configuration
public class PortalRoutes implements WebMvcConfigurer {
    @Override
    public void addViewControllers(ViewControllerRegistry registry) {
        for (String route : new String[] {"/about", "/login", "/register", "/recovery", "/help", "/contact",
                "/terms", "/privacy", "/elder", "/elder/{page}", "/family", "/family/{page}"}) {
            registry.addViewController(route).setViewName("forward:/index.html");
        }
    }
}
