package google_drive.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Bean;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.web.servlet.config.annotation.AsyncSupportConfigurer;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
@EnableConfigurationProperties(CorsProperties.class)
public class WebConfig implements WebMvcConfigurer {
    private final CorsProperties properties;
    private final PreviewProperties previewProperties;

    public WebConfig(CorsProperties properties, PreviewProperties previewProperties) {
        this.properties = properties;
        this.previewProperties = previewProperties;
    }

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/api/**")
            .allowedOrigins(properties.allowedOrigin())
            .allowedMethods("GET", "POST", "PUT", "DELETE", "OPTIONS")
            .allowedHeaders("Authorization", "Content-Type", "Range")
            .exposedHeaders("Content-Type", "Content-Length", "Content-Range", "Accept-Ranges", "Content-Disposition", "ETag", "Last-Modified")
            .allowCredentials(true);
    }

    @Bean(name = "previewTaskExecutor")
    public ThreadPoolTaskExecutor previewTaskExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(previewProperties.executorCorePoolSize());
        executor.setMaxPoolSize(previewProperties.executorMaxPoolSize());
        executor.setQueueCapacity(previewProperties.executorQueueCapacity());
        executor.setThreadNamePrefix("preview-");
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(30);
        executor.initialize();
        return executor;
    }

    @Override
    public void configureAsyncSupport(AsyncSupportConfigurer configurer) {
        configurer.setTaskExecutor(previewTaskExecutor());
        configurer.setDefaultTimeout(previewProperties.asyncTimeout());
    }
}
