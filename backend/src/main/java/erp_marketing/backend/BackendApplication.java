package erp_marketing.backend;

import java.util.TimeZone;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.data.web.config.EnableSpringDataWebSupport;
import org.springframework.scheduling.annotation.EnableScheduling;

import static org.springframework.data.web.config.EnableSpringDataWebSupport.PageSerializationMode.VIA_DTO;

@SpringBootApplication
// Páginas serializadas como { content, page: { size, number, totalElements, totalPages } }
@EnableSpringDataWebSupport(pageSerializationMode = VIA_DTO)
// Rotinas agendadas com @Scheduled (ex.: calendário comercial, RF44)
@EnableScheduling
public class BackendApplication {

	public static void main(String[] args) {
		// O horário local da loja importa para as análises por hora e dia da semana
		TimeZone.setDefault(TimeZone.getTimeZone("America/Sao_Paulo"));
		SpringApplication.run(BackendApplication.class, args);
	}

}
