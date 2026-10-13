package erp_marketing.backend.venda.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import erp_marketing.backend.venda.entity.CanalVenda;
import erp_marketing.backend.venda.entity.FormaPagamento;
import erp_marketing.backend.venda.entity.StatusVenda;
import erp_marketing.backend.venda.entity.Venda;

/** Linha da listagem de vendas (RF34), sem os itens. */
public record VendaResumo(Long id, LocalDateTime dataHora, Long lojaId, String lojaNome, CanalVenda canal,
		String plataformaNome, FormaPagamento formaPagamento, Long clienteId, String clienteNome, BigDecimal total,
		StatusVenda status, String usuarioNome) {

	public static VendaResumo de(Venda v) {
		return new VendaResumo(v.getId(), v.getDataHora(), v.getLoja().getId(), v.getLoja().getNome(), v.getCanal(),
				v.getPlataformaOnline() == null ? null : v.getPlataformaOnline().getNome(), v.getFormaPagamento(),
				v.getCliente() == null ? null : v.getCliente().getId(),
				v.getCliente() == null ? null : v.getCliente().getNome(), v.getTotal(), v.getStatus(),
				v.getUsuario().getNome());
	}

}
