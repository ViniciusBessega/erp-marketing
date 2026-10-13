package erp_marketing.backend.venda.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import erp_marketing.backend.venda.entity.CanalVenda;
import erp_marketing.backend.venda.entity.FormaPagamento;
import erp_marketing.backend.venda.entity.StatusVenda;
import erp_marketing.backend.venda.entity.Venda;

/** Venda completa, com itens e dados do cancelamento. */
public record VendaDetalhe(Long id, LocalDateTime dataHora, Long lojaId, String lojaNome, CanalVenda canal,
		Long plataformaOnlineId, String plataformaNome, FormaPagamento formaPagamento, Long clienteId,
		String clienteNome, BigDecimal total, StatusVenda status, String usuarioNome, LocalDateTime canceladaEm,
		String canceladaPorNome, List<ItemVendaResponse> itens) {

	public static VendaDetalhe de(Venda v) {
		return new VendaDetalhe(v.getId(), v.getDataHora(), v.getLoja().getId(), v.getLoja().getNome(), v.getCanal(),
				v.getPlataformaOnline() == null ? null : v.getPlataformaOnline().getId(),
				v.getPlataformaOnline() == null ? null : v.getPlataformaOnline().getNome(), v.getFormaPagamento(),
				v.getCliente() == null ? null : v.getCliente().getId(),
				v.getCliente() == null ? null : v.getCliente().getNome(), v.getTotal(), v.getStatus(),
				v.getUsuario().getNome(), v.getCanceladaEm(),
				v.getCanceladaPor() == null ? null : v.getCanceladaPor().getNome(),
				v.getItens().stream().map(ItemVendaResponse::de).toList());
	}

}
