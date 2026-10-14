package erp_marketing.backend.slm.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/** Liga as propriedades app.slm.* ao record PropriedadesSlm. */
@Configuration
@EnableConfigurationProperties(PropriedadesSlm.class)
public class SlmConfig {
}
