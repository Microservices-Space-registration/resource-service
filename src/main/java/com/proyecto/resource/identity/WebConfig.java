package com.proyecto.resource.identity;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** Todo lo que cuelga de /resources exige identidad; actuator y la documentación OpenAPI quedan fuera. */
@Configuration
public class WebConfig implements WebMvcConfigurer {

    private final IdentityInterceptor identity;

    public WebConfig(IdentityInterceptor identity) {
        this.identity = identity;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(identity).addPathPatterns("/resources/**");
    }
}
