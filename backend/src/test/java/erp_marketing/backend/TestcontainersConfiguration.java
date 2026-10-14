package erp_marketing.backend;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

import erp_marketing.backend.slm.ModeloLinguagemFalso;

@TestConfiguration(proxyBeanMethods = false)
class TestcontainersConfiguration {

	@Bean
	@ServiceConnection
	PostgreSQLContainer postgresContainer() {
		return new PostgreSQLContainer(DockerImageName.parse("postgres:17"));
	}

	/** O Ollama não roda nos testes: a SLM é substituída por um modelo falso, no lugar do ClienteOllama. */
	@Bean
	@Primary
	ModeloLinguagemFalso modeloLinguagemFalso() {
		return new ModeloLinguagemFalso();
	}

}
