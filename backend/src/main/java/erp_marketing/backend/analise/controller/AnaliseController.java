package erp_marketing.backend.analise.controller;

import java.time.LocalDate;
import java.util.List;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import erp_marketing.backend.analise.dto.AnaliseClientesResponse;
import erp_marketing.backend.analise.dto.AnaliseVendasResponse;
import erp_marketing.backend.analise.dto.DashboardResponse;
import erp_marketing.backend.analise.dto.FiltroAnalise;
import erp_marketing.backend.analise.dto.PercentualIdentificadas;
import erp_marketing.backend.analise.service.AnaliseClientesService;
import erp_marketing.backend.analise.service.AnaliseVendasService;
import erp_marketing.backend.analise.service.DashboardService;
import erp_marketing.backend.venda.entity.CanalVenda;

/**
 * Análises de vendas e painel (RF37–RF40). Só Administrador: as análises servem ao marketing, que é tarefa dele.
 * Filtros opcionais em todos os endpoints: dataInicio e dataFim (aaaa-mm-dd; padrão: últimos 12 meses),
 * lojaId e canal. A dataFim inclui o dia inteiro.
 */
@RestController
@RequestMapping("/api/analises")
@PreAuthorize("hasRole('ADMINISTRADOR')")
public class AnaliseController {

	private final DashboardService dashboardService;
	private final AnaliseVendasService analiseVendasService;
	private final AnaliseClientesService analiseClientesService;

	public AnaliseController(DashboardService dashboardService, AnaliseVendasService analiseVendasService,
			AnaliseClientesService analiseClientesService) {
		this.dashboardService = dashboardService;
		this.analiseVendasService = analiseVendasService;
		this.analiseClientesService = analiseClientesService;
	}

	/** RF40: indicadores principais do painel. */
	@GetMapping("/dashboard")
	public DashboardResponse dashboard(@RequestParam(required = false) LocalDate dataInicio,
			@RequestParam(required = false) LocalDate dataFim, @RequestParam(required = false) Long lojaId,
			@RequestParam(required = false) CanalVenda canal) {
		return dashboardService.montar(new FiltroAnalise(dataInicio, dataFim, lojaId, canal));
	}

	/** RF37: "o quê e quando", com todas as vendas válidas. */
	@GetMapping("/vendas")
	public AnaliseVendasResponse vendas(@RequestParam(required = false) LocalDate dataInicio,
			@RequestParam(required = false) LocalDate dataFim, @RequestParam(required = false) Long lojaId,
			@RequestParam(required = false) CanalVenda canal) {
		return analiseVendasService.analisar(new FiltroAnalise(dataInicio, dataFim, lojaId, canal));
	}

	/** RF38: "quem", só com vendas identificadas. */
	@GetMapping("/clientes")
	public AnaliseClientesResponse clientes(@RequestParam(required = false) LocalDate dataInicio,
			@RequestParam(required = false) LocalDate dataFim, @RequestParam(required = false) Long lojaId,
			@RequestParam(required = false) CanalVenda canal) {
		return analiseClientesService.analisar(new FiltroAnalise(dataInicio, dataFim, lojaId, canal));
	}

	/** RF39: percentual de vendas identificadas por loja e canal (para gênero/idade e para cidade). */
	@GetMapping("/identificacao")
	public List<PercentualIdentificadas> identificacao(@RequestParam(required = false) LocalDate dataInicio,
			@RequestParam(required = false) LocalDate dataFim, @RequestParam(required = false) Long lojaId,
			@RequestParam(required = false) CanalVenda canal) {
		return analiseClientesService.identificacao(new FiltroAnalise(dataInicio, dataFim, lojaId, canal));
	}

}
