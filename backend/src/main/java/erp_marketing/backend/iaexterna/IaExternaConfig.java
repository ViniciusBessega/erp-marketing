package erp_marketing.backend.iaexterna;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.resilience.annotation.EnableResilientMethods;

/**
 * Liga as propriedades app.ia-externa.* ao record PropriedadesIaExterna e ativa o @Retryable nativo do
 * Spring Framework 7 (@EnableResilientMethods), usado nas novas tentativas da IA externa (RNF10).
 */
@Configuration
@EnableConfigurationProperties(PropriedadesIaExterna.class)
@EnableResilientMethods
public class IaExternaConfig {
}
