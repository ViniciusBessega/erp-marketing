package erp_marketing.backend.calendario.controller;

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
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import erp_marketing.backend.calendario.dto.DataComemorativaRequest;
import erp_marketing.backend.calendario.dto.DataComemorativaResponse;
import erp_marketing.backend.calendario.dto.OcorrenciaResponse;
import erp_marketing.backend.calendario.dto.OportunidadeResponse;
import erp_marketing.backend.calendario.service.DataComemorativaService;
import erp_marketing.backend.calendario.service.OportunidadeService;
import jakarta.validation.Valid;

/** Calendário comercial (RF41–RF45). Só Administrador: as datas servem às campanhas, que o Operador não gera. */
@RestController
@RequestMapping("/api/datas-comemorativas")
@PreAuthorize("hasRole('ADMINISTRADOR')")
public class DataComemorativaController {

	private final DataComemorativaService dataComemorativaService;
	private final OportunidadeService oportunidadeService;

	public DataComemorativaController(DataComemorativaService dataComemorativaService,
			OportunidadeService oportunidadeService) {
		this.dataComemorativaService = dataComemorativaService;
		this.oportunidadeService = oportunidadeService;
	}

	@GetMapping
	public Page<DataComemorativaResponse> listar(@RequestParam(required = false) String nome,
			@RequestParam(required = false) Boolean ativo,
			@PageableDefault(size = 20, sort = "nome", direction = Sort.Direction.ASC) Pageable pageable) {
		return dataComemorativaService.listar(nome, ativo, pageable);
	}

	@GetMapping("/{id}")
	public DataComemorativaResponse buscar(@PathVariable Long id) {
		return dataComemorativaService.buscar(id);
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	public DataComemorativaResponse criar(@Valid @RequestBody DataComemorativaRequest request) {
		return dataComemorativaService.criar(request);
	}

	@PutMapping("/{id}")
	public DataComemorativaResponse editar(@PathVariable Long id, @Valid @RequestBody DataComemorativaRequest request) {
		return dataComemorativaService.editar(id, request);
	}

	@PatchMapping("/{id}/desativar")
	public DataComemorativaResponse desativar(@PathVariable Long id) {
		return dataComemorativaService.alterarSituacao(id, false);
	}

	@PatchMapping("/{id}/ativar")
	public DataComemorativaResponse ativar(@PathVariable Long id) {
		return dataComemorativaService.alterarSituacao(id, true);
	}

	/** RF43: datas ativas com o dia calculado no ano (padrão: ano atual). */
	@GetMapping("/calendario")
	public List<OcorrenciaResponse> calendario(@RequestParam(required = false) Integer ano) {
		return dataComemorativaService.calendario(ano != null ? ano : LocalDate.now().getYear());
	}

	/**
	 * RF44/RF45: datas dentro da janela de antecedência na data de referência (padrão: hoje), com o comparativo
	 * do ano anterior. Informar outra data simula o que a rotina diária encontraria naquele dia.
	 */
	@GetMapping("/oportunidades")
	public List<OportunidadeResponse> oportunidades(@RequestParam(required = false) LocalDate data,
			@RequestParam(required = false) Long lojaId) {
		return oportunidadeService.oportunidades(data != null ? data : LocalDate.now(), lojaId);
	}

	/** RF45 de uma data: a ocorrência no ano informado (padrão: ano atual) comparada com a do ano anterior. */
	@GetMapping("/{id}/comparativo")
	public OportunidadeResponse comparativo(@PathVariable Long id, @RequestParam(required = false) Integer ano,
			@RequestParam(required = false) Long lojaId) {
		return oportunidadeService.comparativo(id, ano != null ? ano : LocalDate.now().getYear(), lojaId);
	}

}
