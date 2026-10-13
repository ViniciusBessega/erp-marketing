package erp_marketing.backend.cliente.controller;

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

import erp_marketing.backend.cliente.dto.ClienteDetalhe;
import erp_marketing.backend.cliente.dto.ClienteOpcao;
import erp_marketing.backend.cliente.dto.ClienteRequest;
import erp_marketing.backend.cliente.dto.ClienteResumo;
import erp_marketing.backend.cliente.dto.ConsentimentoRequest;
import erp_marketing.backend.cliente.entity.TipoPessoa;
import erp_marketing.backend.cliente.service.ClienteService;
import erp_marketing.backend.cliente.service.ConsentimentoService;
import jakarta.validation.Valid;

/**
 * Clientes e consentimento LGPD (RF27–RF30). Cadastro, edição e consentimento para os dois perfis;
 * desativar e anonimizar só Administrador.
 */
@RestController
@RequestMapping("/api/clientes")
public class ClienteController {

	private final ClienteService clienteService;
	private final ConsentimentoService consentimentoService;

	public ClienteController(ClienteService clienteService, ConsentimentoService consentimentoService) {
		this.clienteService = clienteService;
		this.consentimentoService = consentimentoService;
	}

	/** nome: nome, razão social ou nome fantasia; documento: CPF ou CNPJ, com ou sem pontuação. */
	@GetMapping
	public Page<ClienteResumo> listar(@RequestParam(required = false) String nome,
			@RequestParam(required = false) String documento, @RequestParam(required = false) TipoPessoa tipoPessoa,
			@RequestParam(required = false) Boolean ativo,
			@PageableDefault(size = 20, sort = "nome", direction = Sort.Direction.ASC) Pageable pageable) {
		return clienteService.listar(nome, documento, tipoPessoa, ativo, pageable);
	}

	/** Busca da venda: tipoPessoa=FISICA só pessoas, JURIDICA só empresas, vazio = todos. */
	@GetMapping("/opcoes")
	public List<ClienteOpcao> opcoes(@RequestParam(required = false) String busca,
			@RequestParam(required = false) TipoPessoa tipoPessoa) {
		return clienteService.opcoes(busca, tipoPessoa);
	}

	@GetMapping("/{id}")
	public ClienteDetalhe detalhar(@PathVariable Long id) {
		return clienteService.detalhar(id);
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	public ClienteDetalhe criar(@Valid @RequestBody ClienteRequest request) {
		return clienteService.criar(request);
	}

	@PutMapping("/{id}")
	public ClienteDetalhe editar(@PathVariable Long id, @Valid @RequestBody ClienteRequest request) {
		return clienteService.editar(id, request);
	}

	@PatchMapping("/{id}/desativar")
	@PreAuthorize("hasRole('ADMINISTRADOR')")
	public ClienteDetalhe desativar(@PathVariable Long id) {
		return clienteService.alterarSituacao(id, false);
	}

	@PatchMapping("/{id}/ativar")
	@PreAuthorize("hasRole('ADMINISTRADOR')")
	public ClienteDetalhe ativar(@PathVariable Long id) {
		return clienteService.alterarSituacao(id, true);
	}

	@PostMapping("/{id}/anonimizar")
	@PreAuthorize("hasRole('ADMINISTRADOR')")
	public ClienteDetalhe anonimizar(@PathVariable Long id) {
		return clienteService.anonimizar(id);
	}

	/** Registra o aceite (RF28). Corpo opcional: {"data": "..."}; sem data = agora. */
	@PostMapping("/{id}/consentimentos")
	@ResponseStatus(HttpStatus.CREATED)
	public ClienteDetalhe registrarAceite(@PathVariable Long id,
			@Valid @RequestBody(required = false) ConsentimentoRequest request) {
		consentimentoService.registrarAceite(id, request == null ? null : request.data());
		return clienteService.detalhar(id);
	}

	/** Revoga o consentimento ativo (RF29). Corpo opcional: {"data": "..."}; sem data = agora. */
	@PatchMapping("/{id}/consentimentos/revogar")
	public ClienteDetalhe revogar(@PathVariable Long id,
			@Valid @RequestBody(required = false) ConsentimentoRequest request) {
		consentimentoService.revogar(id, request == null ? null : request.data());
		return clienteService.detalhar(id);
	}

}
