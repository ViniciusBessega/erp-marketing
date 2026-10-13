package erp_marketing.backend.catalogo.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import erp_marketing.backend.estoque.dto.SaldoResponse;

/** Produto completo: dados, imagens (sem bytes) e saldo em cada loja visível ao usuário. */
public record ProdutoDetalhe(Long id, String nome, String descricao, Long categoriaId, String categoriaCaminho,
		BigDecimal preco, BigDecimal precoPromocional, LocalDate promocaoInicio, LocalDate promocaoFim,
		boolean emPromocao, boolean ativo, LocalDateTime criadoEm, List<ProdutoImagemResponse> imagens,
		List<SaldoResponse> saldos) {
}
