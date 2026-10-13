package erp_marketing.backend.loja.controller;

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

import erp_marketing.backend.loja.dto.LojaRequest;
import erp_marketing.backend.loja.dto.LojaResponse;
import erp_marketing.backend.loja.dto.LojaResumo;
import erp_marketing.backend.loja.entity.TipoLoja;
import erp_marketing.backend.loja.service.LojaService;
import jakarta.validation.Valid;

/** Lojas (RF12–RF15). Consulta para todos (Operador só vê as vinculadas); alterações só Administrador. */
@RestController
@RequestMapping("/api/lojas")
public class LojaController {

	private final LojaService lojaService;

	public LojaController(LojaService lojaService) {
		this.lojaService = lojaService;
	}

	@GetMapping
	public Page<LojaResponse> listar(@RequestParam(required = false) String nome,
			@RequestParam(required = false) TipoLoja tipo, @RequestParam(required = false) Boolean ativo,
			@PageableDefault(size = 20, sort = "nome", direction = Sort.Direction.ASC) Pageable pageable) {
		return lojaService.listar(nome, tipo, ativo, pageable);
	}

	@GetMapping("/opcoes")
	public List<LojaResumo> opcoes() {
		return lojaService.opcoes();
	}

	@GetMapping("/{id}")
	public LojaResponse buscar(@PathVariable Long id) {
		return lojaService.buscar(id);
	}

	@PostMapping
	@PreAuthorize("hasRole('ADMINISTRADOR')")
	@ResponseStatus(HttpStatus.CREATED)
	public LojaResponse criar(@Valid @RequestBody LojaRequest request) {
		return lojaService.criar(request);
	}

	@PutMapping("/{id}")
	@PreAuthorize("hasRole('ADMINISTRADOR')")
	public LojaResponse editar(@PathVariable Long id, @Valid @RequestBody LojaRequest request) {
		return lojaService.editar(id, request);
	}

	@PatchMapping("/{id}/desativar")
	@PreAuthorize("hasRole('ADMINISTRADOR')")
	public LojaResponse desativar(@PathVariable Long id) {
		return lojaService.alterarSituacao(id, false);
	}

	@PatchMapping("/{id}/ativar")
	@PreAuthorize("hasRole('ADMINISTRADOR')")
	public LojaResponse ativar(@PathVariable Long id) {
		return lojaService.alterarSituacao(id, true);
	}

}
