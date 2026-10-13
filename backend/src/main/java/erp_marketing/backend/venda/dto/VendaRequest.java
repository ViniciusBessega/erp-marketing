package erp_marketing.backend.venda.dto;

import java.time.LocalDateTime;
import java.util.List;

import erp_marketing.backend.venda.entity.CanalVenda;
import erp_marketing.backend.venda.entity.FormaPagamento;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

/**
 * Registro de venda (RF31). Cliente opcional (RN03). Plataforma obrigatória só no canal ONLINE.
 * Data e hora opcionais: vazia = agora; no passado é aceita (venda anotada depois); no futuro é recusada.
 */
public record VendaRequest(
		@NotNull(message = "Escolha a loja.") Long lojaId,
		@NotNull(message = "Escolha o canal.") CanalVenda canal,
		Long plataformaOnlineId,
		@NotNull(message = "Escolha a forma de pagamento.") FormaPagamento formaPagamento,
		Long clienteId,
		LocalDateTime dataHora,
		@NotEmpty(message = "Inclua ao menos um item na venda.") List<@Valid @NotNull ItemVendaRequest> itens) {
}
