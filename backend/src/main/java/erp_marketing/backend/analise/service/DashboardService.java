package erp_marketing.backend.analise.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import erp_marketing.backend.analise.dto.DashboardResponse;
import erp_marketing.backend.analise.dto.FiltroAnalise;
import erp_marketing.backend.analise.dto.PercentualIdentificadas;
import erp_marketing.backend.analise.dto.ResumoVendas;
import erp_marketing.backend.configuracao.service.ConfiguracaoService;
import erp_marketing.backend.estoque.service.EstoqueService;
import erp_marketing.backend.estoque.service.ProdutoParadoService;

/**
 * RF40 — painel de indicadores: reúne um resumo das análises de vendas e de clientes com os alertas de
 * estoque já existentes (RF22, RF26).
 */
@Service
public class DashboardService {

	private static final int LIMITE_TOP = 5;

	private final AnaliseVendasService vendas;
	private final AnaliseClientesService clientes;
	private final EstoqueService estoqueService;
	private final ProdutoParadoService produtoParadoService;
	private final ConfiguracaoService configuracaoService;

	public DashboardService(AnaliseVendasService vendas, AnaliseClientesService clientes,
			EstoqueService estoqueService, ProdutoParadoService produtoParadoService,
			ConfiguracaoService configuracaoService) {
		this.vendas = vendas;
		this.clientes = clientes;
		this.estoqueService = estoqueService;
		this.produtoParadoService = produtoParadoService;
		this.configuracaoService = configuracaoService;
	}

	@Transactional(readOnly = true)
	public DashboardResponse montar(FiltroAnalise filtro) {
		ResumoVendas resumo = vendas.resumo(filtro);
		int minimo = configuracaoService.obter().getMinimoVendasAnalise();
		return new DashboardResponse(filtro.dataInicio(), filtro.dataFim(), resumo,
				PercentualIdentificadas.total(clientes.identificacao(filtro)), vendas.porMes(filtro),
				vendas.produtosMaisVendidos(filtro, LIMITE_TOP), vendas.categoriasMaisVendidas(filtro, LIMITE_TOP),
				vendas.porLojaECanal(filtro), estoqueService.contarAbaixoDoMinimo(),
				produtoParadoService.listar(filtro.lojaId()).size(), minimo, resumo.vendas() < minimo);
	}

}
