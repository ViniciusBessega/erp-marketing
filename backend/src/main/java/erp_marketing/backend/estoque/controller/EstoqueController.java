package erp_marketing.backend.estoque.controller;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import erp_marketing.backend.estoque.dto.AjusteRequest;
import erp_marketing.backend.estoque.dto.AlertasEstoqueResponse;
import erp_marketing.backend.estoque.dto.EntradaRequest;
import erp_marketing.backend.estoque.dto.EstoqueMinimoRequest;
import erp_marketing.backend.estoque.dto.MovimentacaoResponse;
import erp_marketing.backend.estoque.dto.ProdutoParadoResponse;
import erp_marketing.backend.estoque.dto.SaldoResponse;
import erp_marketing.backend.estoque.dto.SituacaoEstoque;
import erp_marketing.backend.estoque.service.EstoqueService;
import erp_marketing.backend.estoque.service.ProdutoParadoService;
import jakarta.validation.Valid;

/**
 * Estoque (RF21–RF26). Consulta para todos, limitada às lojas do Operador (RN25);
 * entradas, ajustes, estoque mínimo e produtos parados só Administrador.
 */
@RestController
@RequestMapping("/api/estoque")
public class EstoqueController {

	private final EstoqueService estoqueService;
	private final ProdutoParadoService produtoParadoService;

	public EstoqueController(EstoqueService estoqueService, ProdutoParadoService produtoParadoService) {
		this.estoqueService = estoqueService;
		this.produtoParadoService = produtoParadoService;
	}

	@GetMapping
	public Page<SaldoResponse> listarSaldos(@RequestParam Long lojaId, @RequestParam(required = false) String nome,
			@RequestParam(required = false) Long categoriaId,
			@RequestParam(required = false) SituacaoEstoque situacao,
			@PageableDefault(size = 20, sort = "produto.nome", direction = Sort.Direction.ASC) Pageable pageable) {
		return estoqueService.listarSaldos(lojaId, nome, categoriaId, situacao, pageable);
	}

	@GetMapping("/lojas/{lojaId}/produtos/{produtoId}/movimentacoes")
	public Page<MovimentacaoResponse> historico(@PathVariable Long lojaId, @PathVariable Long produtoId,
			@PageableDefault(size = 20) Pageable pageable) {
		return estoqueService.historico(lojaId, produtoId, pageable);
	}

	@GetMapping("/alertas")
	public AlertasEstoqueResponse alertas() {
		return new AlertasEstoqueResponse(estoqueService.contarAbaixoDoMinimo());
	}

	@PostMapping("/entradas")
	@PreAuthorize("hasRole('ADMINISTRADOR')")
	@ResponseStatus(HttpStatus.CREATED)
	public SaldoResponse entrada(@Valid @RequestBody EntradaRequest request) {
		return estoqueService.registrarEntrada(request);
	}

	@PostMapping("/ajustes")
	@PreAuthorize("hasRole('ADMINISTRADOR')")
	@ResponseStatus(HttpStatus.CREATED)
	public SaldoResponse ajuste(@Valid @RequestBody AjusteRequest request) {
		return estoqueService.registrarAjuste(request);
	}

	@PutMapping("/lojas/{lojaId}/produtos/{produtoId}/minimo")
	@PreAuthorize("hasRole('ADMINISTRADOR')")
	public SaldoResponse definirMinimo(@PathVariable Long lojaId, @PathVariable Long produtoId,
			@Valid @RequestBody EstoqueMinimoRequest request) {
		return estoqueService.definirMinimo(produtoId, lojaId, request.estoqueMinimo());
	}

	@GetMapping("/produtos-parados")
	@PreAuthorize("hasRole('ADMINISTRADOR')")
	public List<ProdutoParadoResponse> produtosParados(@RequestParam(required = false) Long lojaId) {
		return produtoParadoService.listar(lojaId);
	}

}
