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
import erp_marketing.backend.campanha.dto.EdicaoBriefingRequest;
import erp_marketing.backend.campanha.dto.PromocaoRequest;
import erp_marketing.backend.campanha.dto.RegenerarBriefingRequest;
import erp_marketing.backend.campanha.dto.ResultadoRotina;
import erp_marketing.backend.campanha.dto.SugestoesRequest;
import erp_marketing.backend.campanha.dto.TarefaIa;
import erp_marketing.backend.campanha.entity.OrigemCampanha;
import erp_marketing.backend.campanha.entity.StatusCampanha;
import erp_marketing.backend.campanha.service.CampanhaService;
import erp_marketing.backend.campanha.service.TarefasIaService;
import erp_marketing.backend.comum.seguranca.UsuarioLogado;
import jakarta.validation.Valid;

/**
 * Campanhas (RF48–RF50, RF57). Só o Administrador gera campanhas (RN14); o Operador recebe 403.
 * As chamadas que usam a SLM rodam em segundo plano (TarefasIaService): respondem na hora com a tarefa e a
 * tela acompanha a situação dela.
 */
@RestController
@RequestMapping("/api/campanhas")
@PreAuthorize("hasRole('ADMINISTRADOR')")
public class CampanhaController {

	private final CampanhaService campanhaService;
	private final TarefasIaService tarefasIa;

	public CampanhaController(CampanhaService campanhaService, TarefasIaService tarefasIa) {
		this.campanhaService = campanhaService;
		this.tarefasIa = tarefasIa;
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

	/**
	 * RF48: até 3 sugestões da SLM para a loja, em segundo plano. Responde na hora (202) com a tarefa; o resultado
	 * sai em GET /api/campanhas/tarefas-ia/{id}. Não grava campanha.
	 */
	@PostMapping("/sugestoes")
	@ResponseStatus(HttpStatus.ACCEPTED)
	public TarefaIa sugerir(@Valid @RequestBody SugestoesRequest request) {
		return tarefasIa.pedirSugestoes(request, UsuarioLogado.id());
	}

	/**
	 * RF49, RF50: gera o briefing na SLM, em segundo plano, e grava a campanha como rascunho. Responde na hora
	 * (202) com a tarefa; quando ela termina, traz o id da campanha criada.
	 */
	@PostMapping
	@ResponseStatus(HttpStatus.ACCEPTED)
	public TarefaIa criar(@Valid @RequestBody CampanhaRequest request) {
		return tarefasIa.criarCampanha(request, UsuarioLogado.id());
	}

	/**
	 * Gera de novo o briefing de um rascunho (mesmo produto; rede e formato podem mudar), em segundo plano.
	 * As instruções opcionais dizem à IA o que o usuário quer diferente nesta versão.
	 */
	@PostMapping("/{id}/briefing")
	@ResponseStatus(HttpStatus.ACCEPTED)
	public TarefaIa regenerarBriefing(@PathVariable Long id,
			@Valid @RequestBody(required = false) RegenerarBriefingRequest request) {
		return tarefasIa.regenerarBriefing(id, request, UsuarioLogado.id());
	}

	/**
	 * O Administrador corrige os textos do briefing de um rascunho antes da IA externa. Responde com a campanha
	 * atualizada; o texto original da IA continua no envio (contexto_slm).
	 */
	@PatchMapping("/{id}/briefing")
	public CampanhaDetalhe editarBriefing(@PathVariable Long id, @Valid @RequestBody EdicaoBriefingRequest request) {
		return campanhaService.editarBriefing(id, request);
	}

	/**
	 * Grava no produto a promoção revisada pelo Administrador (preço e período). Ela passa a valer nas vendas do
	 * período e na geração de imagem e legenda; substitui a promoção que o produto tinha.
	 */
	@PostMapping("/{id}/promocao")
	public CampanhaDetalhe aplicarPromocao(@PathVariable Long id, @Valid @RequestBody PromocaoRequest request) {
		return campanhaService.aplicarPromocao(id, request);
	}

	/** Pedidos à IA feitos desde que o sistema ligou (os últimos 50), do mais novo para o mais antigo. */
	@GetMapping("/tarefas-ia")
	public List<TarefaIa> listarTarefasIa() {
		return tarefasIa.listar();
	}

	@GetMapping("/tarefas-ia/{id}")
	public TarefaIa obterTarefaIa(@PathVariable Long id) {
		return tarefasIa.obter(id);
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
