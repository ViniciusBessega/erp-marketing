package erp_marketing.backend.campanha.controller;

import java.time.LocalDate;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import erp_marketing.backend.campanha.dto.CampanhaDetalhe;
import erp_marketing.backend.campanha.dto.CampanhaRequest;
import erp_marketing.backend.campanha.dto.CampanhaResumo;
import erp_marketing.backend.campanha.dto.RegenerarBriefingRequest;
import erp_marketing.backend.campanha.dto.ResultadoRotina;
import erp_marketing.backend.campanha.dto.SugestoesRequest;
import erp_marketing.backend.campanha.dto.SugestoesResponse;
import erp_marketing.backend.campanha.entity.OrigemCampanha;
import erp_marketing.backend.campanha.entity.StatusCampanha;
import erp_marketing.backend.campanha.service.CampanhaService;
import erp_marketing.backend.comum.seguranca.UsuarioLogado;
import jakarta.validation.Valid;

/**
 * Campanhas (RF48–RF50, RF57). Só o Administrador gera campanhas (RN14); o Operador recebe 403.
 * As chamadas que usam a SLM podem levar até o tempo limite configurado (app.slm.timeout-segundos).
 */
@RestController
@RequestMapping("/api/campanhas")
@PreAuthorize("hasRole('ADMINISTRADOR')")
public class CampanhaController {

	private final CampanhaService campanhaService;

	public CampanhaController(CampanhaService campanhaService) {
		this.campanhaService = campanhaService;
	}

	@GetMapping
	public Page<CampanhaResumo> listar(@RequestParam(required = false) StatusCampanha status,
			@RequestParam(required = false) Long lojaId, @RequestParam(required = false) OrigemCampanha origem,
			@RequestParam(required = false) LocalDate dataInicio, @RequestParam(required = false) LocalDate dataFim,
			@PageableDefault(size = 20, sort = "criadaEm", direction = Sort.Direction.DESC) Pageable pageable) {
		return campanhaService.listar(new CampanhaService.Filtro(status, lojaId, origem, dataInicio, dataFim),
				pageable);
	}

	@GetMapping("/{id}")
	public CampanhaDetalhe detalhar(@PathVariable Long id) {
		return campanhaService.detalhar(id);
	}

	/** RF48: até 3 sugestões da SLM para a loja. Não grava campanha. */
	@PostMapping("/sugestoes")
	public SugestoesResponse sugerir(@Valid @RequestBody SugestoesRequest request) {
		return campanhaService.sugerir(request, UsuarioLogado.id());
	}

	/** RF49, RF50: gera o briefing na SLM e grava a campanha como rascunho. */
	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	public CampanhaDetalhe criar(@Valid @RequestBody CampanhaRequest request) {
		return campanhaService.criar(request, UsuarioLogado.id());
	}

	/** Gera de novo o briefing de um rascunho (mesmo produto; rede e formato podem mudar). */
	@PostMapping("/{id}/briefing")
	public CampanhaDetalhe regenerarBriefing(@PathVariable Long id,
			@RequestBody(required = false) RegenerarBriefingRequest request) {
		return campanhaService.regenerarBriefing(id, request, UsuarioLogado.id());
	}

	@PatchMapping("/{id}/descartar")
	public CampanhaDetalhe descartar(@PathVariable Long id) {
		return campanhaService.descartar(id);
	}

	/**
	 * RF44 sob demanda: roda agora a rotina diária das datas comemorativas. Informar a data simula o que a rotina
	 * faria naquele dia. Pode demorar: a SLM é chamada para cada data × loja.
	 */
	@PostMapping("/datas-comemorativas/executar")
	public List<ResultadoRotina> executarRotina(@RequestParam(required = false) LocalDate data) {
		return campanhaService.executarRotinaDatas(data != null ? data : LocalDate.now());
	}

}
