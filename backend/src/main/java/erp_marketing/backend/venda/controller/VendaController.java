package erp_marketing.backend.venda.controller;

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
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import erp_marketing.backend.venda.dto.VendaDetalhe;
import erp_marketing.backend.venda.dto.VendaRequest;
import erp_marketing.backend.venda.dto.VendaResumo;
import erp_marketing.backend.venda.entity.CanalVenda;
import erp_marketing.backend.venda.entity.FormaPagamento;
import erp_marketing.backend.venda.entity.StatusVenda;
import erp_marketing.backend.venda.service.VendaService;
import jakarta.validation.Valid;

/**
 * Vendas (RF31–RF34). Registrar e consultar: os dois perfis, dentro das lojas de cada um (RN25).
 * Cancelar: só Administrador.
 */
@RestController
@RequestMapping("/api/vendas")
public class VendaController {

	private final VendaService vendaService;

	public VendaController(VendaService vendaService) {
		this.vendaService = vendaService;
	}

	@GetMapping
	public Page<VendaResumo> listar(@RequestParam(required = false) LocalDate dataInicio,
			@RequestParam(required = false) LocalDate dataFim, @RequestParam(required = false) Long lojaId,
			@RequestParam(required = false) CanalVenda canal,
			@RequestParam(required = false) FormaPagamento formaPagamento,
			@RequestParam(required = false) Long clienteId, @RequestParam(required = false) Long produtoId,
			@RequestParam(required = false) StatusVenda status,
			@PageableDefault(size = 20, sort = "dataHora", direction = Sort.Direction.DESC) Pageable pageable) {
		return vendaService.listar(new VendaService.Filtro(dataInicio, dataFim, lojaId, canal, formaPagamento,
				clienteId, produtoId, status), pageable);
	}

	@GetMapping("/{id}")
	public VendaDetalhe detalhar(@PathVariable Long id) {
		return vendaService.detalhar(id);
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	public VendaDetalhe registrar(@Valid @RequestBody VendaRequest request) {
		return vendaService.registrar(request);
	}

	@PostMapping("/{id}/cancelar")
	@PreAuthorize("hasRole('ADMINISTRADOR')")
	public VendaDetalhe cancelar(@PathVariable Long id) {
		return vendaService.cancelar(id);
	}

}
