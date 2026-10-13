package erp_marketing.backend.catalogo.controller;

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

import erp_marketing.backend.catalogo.dto.FiltroPromocao;
import erp_marketing.backend.catalogo.dto.ProdutoDetalhe;
import erp_marketing.backend.catalogo.dto.ProdutoRequest;
import erp_marketing.backend.catalogo.dto.ProdutoResumo;
import erp_marketing.backend.catalogo.service.ProdutoService;
import erp_marketing.backend.estoque.dto.SituacaoEstoque;
import jakarta.validation.Valid;

/** Produtos (RF18, RF20). Consulta para todos; alterações só Administrador. */
@RestController
@RequestMapping("/api/produtos")
public class ProdutoController {

	private final ProdutoService produtoService;

	public ProdutoController(ProdutoService produtoService) {
		this.produtoService = produtoService;
	}

	@GetMapping
	public Page<ProdutoResumo> listar(@RequestParam(required = false) String nome,
			@RequestParam(required = false) Long categoriaId, @RequestParam(required = false) Boolean ativo,
			@RequestParam(required = false) FiltroPromocao promocao, @RequestParam(required = false) Long lojaId,
			@RequestParam(required = false) SituacaoEstoque estoque,
			@PageableDefault(size = 20, sort = "nome", direction = Sort.Direction.ASC) Pageable pageable) {
		return produtoService.listar(new ProdutoService.Filtro(nome, categoriaId, ativo, promocao, lojaId, estoque),
				pageable);
	}

	@GetMapping("/{id}")
	public ProdutoDetalhe detalhar(@PathVariable Long id) {
		return produtoService.detalhar(id);
	}

	@PostMapping
	@PreAuthorize("hasRole('ADMINISTRADOR')")
	@ResponseStatus(HttpStatus.CREATED)
	public ProdutoDetalhe criar(@Valid @RequestBody ProdutoRequest request) {
		return produtoService.criar(request);
	}

	@PutMapping("/{id}")
	@PreAuthorize("hasRole('ADMINISTRADOR')")
	public ProdutoDetalhe editar(@PathVariable Long id, @Valid @RequestBody ProdutoRequest request) {
		return produtoService.editar(id, request);
	}

	@PatchMapping("/{id}/desativar")
	@PreAuthorize("hasRole('ADMINISTRADOR')")
	public ProdutoDetalhe desativar(@PathVariable Long id) {
		return produtoService.alterarSituacao(id, false);
	}

	@PatchMapping("/{id}/ativar")
	@PreAuthorize("hasRole('ADMINISTRADOR')")
	public ProdutoDetalhe ativar(@PathVariable Long id) {
		return produtoService.alterarSituacao(id, true);
	}

}
