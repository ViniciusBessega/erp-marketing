package erp_marketing.backend.configuracao.dto;

import erp_marketing.backend.configuracao.entity.PosicaoLogo;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record ConfiguracaoRequest(
		@NotBlank(message = "Informe o modelo da SLM.") @Size(max = 80, message = "O modelo deve ter até 80 caracteres.") String modeloSlm,
		@NotNull(message = "Informe os dias sem venda.") @Positive(message = "Os dias sem venda devem ser maiores que zero.") Integer diasProdutoParado,
		@NotNull(message = "Informe o mínimo de vendas.") @Positive(message = "O mínimo de vendas deve ser maior que zero.") Integer minimoVendasAnalise,
		@NotNull(message = "Informe a janela de resultado.") @Positive(message = "A janela de resultado deve ser maior que zero.") Integer janelaResultadoDias,
		@NotNull(message = "Informe a posição do logo.") PosicaoLogo posicaoLogo) {
}
