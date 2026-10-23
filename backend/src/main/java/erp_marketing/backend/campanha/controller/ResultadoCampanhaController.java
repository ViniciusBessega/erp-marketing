package erp_marketing.backend.campanha.controller;

import java.time.LocalDate;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import erp_marketing.backend.campanha.dto.CampanhaDetalhe;
import erp_marketing.backend.campanha.dto.ComparativoResultados;
import erp_marketing.backend.campanha.dto.PublicacaoRequest;
import erp_marketing.backend.campanha.service.ResultadoCampanhaService;

/**
 * Publicação e resultado das campanhas (RF59–RF61). Só o Administrador (RN14); o Operador recebe 403.
 */
@RestController
@RequestMapping("/api/campanhas")
@PreAuthorize("hasRole('ADMINISTRADOR')")
public class ResultadoCampanhaController {

	private final ResultadoCampanhaService resultadoService;

	public ResultadoCampanhaController(ResultadoCampanhaService resultadoService) {
		this.resultadoService = resultadoService;
	}

	/**
	 * RF59: registra a publicação da campanha aprovada. Sem corpo (ou sem data) = publicada agora.
	 * Ex.: {"publicadaEm": "2026-10-20T19:30:00"}
	 */
	@PatchMapping("/{id}/publicar")
	public CampanhaDetalhe publicar(@PathVariable Long id, @RequestBody(required = false) PublicacaoRequest request) {
		return resultadoService.publicar(id, request);
	}

	/** RF60 sob demanda: mede (ou mede de novo) o resultado, se a janela já terminou. */
	@PostMapping("/{id}/resultado")
	public CampanhaDetalhe medir(@PathVariable Long id) {
		return resultadoService.medir(id);
	}

	/** Roda agora a rotina diária que mede as campanhas com a janela encerrada. */
	@PostMapping("/resultados/calcular")
	public ResultadoCampanhaService.Medicao medirPendentes() {
		return resultadoService.medirPendentes();
	}

	/** RF61: comparativo das campanhas publicadas. Datas sobre a publicação, ex.: dataInicio=2026-01-01. */
	@GetMapping("/resultados")
	public ComparativoResultados comparativo(@RequestParam(required = false) Long lojaId,
			@RequestParam(required = false) LocalDate dataInicio, @RequestParam(required = false) LocalDate dataFim) {
		return resultadoService.comparativo(new ResultadoCampanhaService.Filtro(lojaId, dataInicio, dataFim));
	}

}
