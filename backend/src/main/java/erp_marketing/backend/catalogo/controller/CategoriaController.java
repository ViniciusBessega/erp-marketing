package erp_marketing.backend.catalogo.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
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

import erp_marketing.backend.catalogo.dto.CategoriaEdicaoRequest;
import erp_marketing.backend.catalogo.dto.CategoriaNo;
import erp_marketing.backend.catalogo.dto.CategoriaRequest;
import erp_marketing.backend.catalogo.service.CategoriaService;
import jakarta.validation.Valid;

/** Categorias em árvore (RF16, RF17). Consulta para todos; alterações só Administrador. */
@RestController
@RequestMapping("/api/categorias")
public class CategoriaController {

	private final CategoriaService categoriaService;

	public CategoriaController(CategoriaService categoriaService) {
		this.categoriaService = categoriaService;
	}

	@GetMapping("/arvore")
	public List<CategoriaNo> arvore(@RequestParam(defaultValue = "true") boolean incluirInativas) {
		return categoriaService.arvore(incluirInativas);
	}

	@PostMapping
	@PreAuthorize("hasRole('ADMINISTRADOR')")
	@ResponseStatus(HttpStatus.CREATED)
	public CategoriaNo criar(@Valid @RequestBody CategoriaRequest request) {
		return categoriaService.criar(request.nome(), request.categoriaPaiId());
	}

	@PutMapping("/{id}")
	@PreAuthorize("hasRole('ADMINISTRADOR')")
	public CategoriaNo renomear(@PathVariable Long id, @Valid @RequestBody CategoriaEdicaoRequest request) {
		return categoriaService.renomear(id, request.nome());
	}

	@PatchMapping("/{id}/desativar")
	@PreAuthorize("hasRole('ADMINISTRADOR')")
	public CategoriaNo desativar(@PathVariable Long id) {
		return categoriaService.alterarSituacao(id, false);
	}

	@PatchMapping("/{id}/ativar")
	@PreAuthorize("hasRole('ADMINISTRADOR')")
	public CategoriaNo ativar(@PathVariable Long id) {
		return categoriaService.alterarSituacao(id, true);
	}

	@DeleteMapping("/{id}")
	@PreAuthorize("hasRole('ADMINISTRADOR')")
	public ResponseEntity<Void> excluir(@PathVariable Long id) {
		categoriaService.excluir(id);
		return ResponseEntity.noContent().build();
	}

}
