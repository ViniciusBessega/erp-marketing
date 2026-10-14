package erp_marketing.backend.slm.controller;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import erp_marketing.backend.comum.seguranca.UsuarioLogado;
import erp_marketing.backend.slm.dto.AvaliacaoRequest;
import erp_marketing.backend.slm.dto.ComparacaoRequest;
import erp_marketing.backend.slm.dto.ComparacaoResponse;
import erp_marketing.backend.slm.dto.ComparacaoResumo;
import erp_marketing.backend.slm.dto.ResultadoModeloResponse;
import erp_marketing.backend.slm.service.ComparacaoModelosService;
import jakarta.validation.Valid;

/** Comparação de modelos da SLM (metodologia do artigo). Só Administrador. */
@RestController
@RequestMapping("/api/slm/comparacoes")
@PreAuthorize("hasRole('ADMINISTRADOR')")
public class ComparacaoModelosController {

	private final ComparacaoModelosService service;

	public ComparacaoModelosController(ComparacaoModelosService service) {
		this.service = service;
	}

	/** Prepara e coloca a comparação na fila (202); acompanhe pelo GET /{id}. */
	@PostMapping
	@ResponseStatus(HttpStatus.ACCEPTED)
	public ComparacaoResponse iniciar(@Valid @RequestBody ComparacaoRequest request) {
		return service.iniciar(request, UsuarioLogado.id());
	}

	@GetMapping
	public Page<ComparacaoResumo> listar(
			@PageableDefault(size = 20, sort = "id", direction = Sort.Direction.DESC) Pageable pageable) {
		return service.listar(pageable);
	}

	@GetMapping("/{id}")
	public ComparacaoResponse detalhar(@PathVariable Long id) {
		return service.detalhar(id);
	}

	/** Avaliação humana de uma execução: notas de 1 a 5 e observação, todas opcionais. */
	@PutMapping("/{id}/resultados/{resultadoId}/avaliacao")
	public ResultadoModeloResponse avaliar(@PathVariable Long id, @PathVariable Long resultadoId,
			@Valid @RequestBody AvaliacaoRequest avaliacao) {
		return service.avaliar(id, resultadoId, avaliacao);
	}

	/** Resultados em CSV (ponto e vírgula, UTF-8), para a planilha do artigo. */
	@GetMapping("/{id}/csv")
	public ResponseEntity<String> csv(@PathVariable Long id) {
		return ResponseEntity.ok()
				.header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"comparacao-modelos-" + id + ".csv\"")
				.contentType(new MediaType("text", "csv", java.nio.charset.StandardCharsets.UTF_8))
				.body(service.csv(id));
	}

}
