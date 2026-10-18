package erp_marketing.backend.analise.controller;

import java.time.LocalDate;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import erp_marketing.backend.analise.dto.FiltroAnalise;
import erp_marketing.backend.analise.dto.ItemVendido;
import erp_marketing.backend.analise.dto.VendasProduto;
import erp_marketing.backend.analise.service.VendasProdutoService;
import erp_marketing.backend.venda.entity.CanalVenda;

/**
 * Histórico de vendas de um produto, por loja. Administrador e Operador (o Operador consulta produtos e só vê as
 * lojas vinculadas a ele, RN25). Filtros opcionais como nas análises: dataInicio e dataFim (padrão: últimos 12
 * meses), lojaId e canal.
 */
@RestController
@RequestMapping("/api/produtos/{produtoId}/vendas")
public class VendasProdutoController {

	private final VendasProdutoService service;

	public VendasProdutoController(VendasProdutoService service) {
		this.service = service;
	}

	/** Totais do produto, uma linha por loja e um ponto por mês (só vendas concluídas). */
	@GetMapping("/resumo")
	public VendasProduto resumo(@PathVariable Long produtoId, @RequestParam(required = false) LocalDate dataInicio,
			@RequestParam(required = false) LocalDate dataFim, @RequestParam(required = false) Long lojaId,
			@RequestParam(required = false) CanalVenda canal) {
		return service.resumir(produtoId, new FiltroAnalise(dataInicio, dataFim, lojaId, canal));
	}

	/** As vendas do produto, item a item, da mais recente para a mais antiga (inclui as canceladas). */
	@GetMapping
	public Page<ItemVendido> historico(@PathVariable Long produtoId,
			@RequestParam(required = false) LocalDate dataInicio, @RequestParam(required = false) LocalDate dataFim,
			@RequestParam(required = false) Long lojaId, @RequestParam(required = false) CanalVenda canal,
			@PageableDefault(size = 10) Pageable pageable) {
		return service.historico(produtoId, new FiltroAnalise(dataInicio, dataFim, lojaId, canal), pageable);
	}

}
