package erp_marketing.backend.slm.controller;

import java.time.LocalDate;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import erp_marketing.backend.comum.seguranca.UsuarioLogado;
import erp_marketing.backend.slm.dto.CargaInicialResponse;
import erp_marketing.backend.slm.dto.ContextoSlmDetalhe;
import erp_marketing.backend.slm.dto.ContextoSlmResumo;
import erp_marketing.backend.slm.dto.ProgressoCarga;
import erp_marketing.backend.slm.dto.SituacaoSlmResponse;
import erp_marketing.backend.slm.entity.FinalidadeContexto;
import erp_marketing.backend.slm.service.CargaInicialService;
import erp_marketing.backend.slm.service.ConsultaSlmService;

/** IA interna (RF46, RF47): situação do Ollama, carga inicial e envios registrados. Só Administrador. */
@RestController
@RequestMapping("/api/slm")
@PreAuthorize("hasRole('ADMINISTRADOR')")
public class SlmController {

	private final ConsultaSlmService consultaService;
	private final CargaInicialService cargaInicialService;

	public SlmController(ConsultaSlmService consultaService, CargaInicialService cargaInicialService) {
		this.consultaService = consultaService;
		this.cargaInicialService = cargaInicialService;
	}

	@GetMapping("/situacao")
	public SituacaoSlmResponse situacao() {
		return consultaService.situacao();
	}

	/** Inicia a carga inicial em segundo plano (202); acompanhe pelo GET. */
	@PostMapping("/carga-inicial")
	@ResponseStatus(HttpStatus.ACCEPTED)
	public ProgressoCarga iniciarCargaInicial() {
		return cargaInicialService.iniciar(UsuarioLogado.id());
	}

	@GetMapping("/carga-inicial")
	public CargaInicialResponse cargaInicial() {
		return cargaInicialService.consultar();
	}

	/** Envios à SLM, do mais recente para o mais antigo (sem o JSON enviado). */
	@GetMapping("/contextos")
	public Page<ContextoSlmResumo> contextos(@RequestParam(required = false) FinalidadeContexto finalidade,
			@RequestParam(required = false) LocalDate dataInicio, @RequestParam(required = false) LocalDate dataFim,
			@PageableDefault(size = 20, sort = "id", direction = Sort.Direction.DESC) Pageable pageable) {
		return consultaService.listar(finalidade, dataInicio, dataFim, pageable);
	}

	/** Um envio com o JSON exato mandado ao Ollama e a resposta. */
	@GetMapping("/contextos/{id}")
	public ContextoSlmDetalhe contexto(@PathVariable Long id) {
		return consultaService.detalhar(id);
	}

}
