package erp_marketing.backend.catalogo.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/**
 * Cadastro de produto (RF18). A coerência da promoção (três campos juntos, preço promocional menor que o preço,
 * fim depois do início) é garantida pelo CHECK ck_produto_promocao, cuja violação é traduzida em português.
 */
public record ProdutoRequest(
		@NotNull(message = "Escolha a categoria.") Long categoriaId,
		@NotBlank(message = "Informe o nome do produto.") @Size(max = 150, message = "O nome deve ter até 150 caracteres.") String nome,
		String descricao,
		@NotNull(message = "Informe o preço.") @Positive(message = "O preço deve ser maior que zero.")
		@Digits(integer = 10, fraction = 2, message = "Use no máximo 2 casas decimais no preço.") BigDecimal preco,
		@Positive(message = "O preço promocional deve ser maior que zero.")
		@Digits(integer = 10, fraction = 2, message = "Use no máximo 2 casas decimais no preço promocional.") BigDecimal precoPromocional,
		LocalDate promocaoInicio,
		LocalDate promocaoFim) {
}
