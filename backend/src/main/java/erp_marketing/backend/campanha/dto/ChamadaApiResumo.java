package erp_marketing.backend.campanha.dto;

import java.time.LocalDateTime;

/** Uma linha do registro de chamadas à IA externa (RF58). */
public record ChamadaApiResumo(Long id, LocalDateTime dataHora, String provedor, Integer duracaoMs, boolean sucesso,
		String mensagemErro) {
}
