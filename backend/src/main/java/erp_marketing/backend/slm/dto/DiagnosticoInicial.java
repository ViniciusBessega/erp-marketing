package erp_marketing.backend.slm.dto;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/** O que a SLM entendeu do negócio na carga inicial (RF46). É mostrado ao Administrador. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record DiagnosticoInicial(String resumo, List<String> pontosFortes, String sazonalidade,
		List<String> oportunidades, List<String> alertas) {
}
