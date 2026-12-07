package madstodolist.config;

import madstodolist.github.SincronizacionGitHubInterceptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class WebConfig implements WebMvcConfigurer {

    @Autowired
    private SincronizacionGitHubInterceptor sincronizacionGitHubInterceptor;

    // Sincronización con GitHub de los equipos conectados
    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(sincronizacionGitHubInterceptor).addPathPatterns("/equipos/**", "/categorias/**");
    }
}
