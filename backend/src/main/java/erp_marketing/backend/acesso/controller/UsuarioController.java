package erp_marketing.backend.acesso.controller;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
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

import erp_marketing.backend.acesso.dto.RedefinirSenhaRequest;
import erp_marketing.backend.acesso.dto.UsuarioCriacaoRequest;
import erp_marketing.backend.acesso.dto.UsuarioEdicaoRequest;
import erp_marketing.backend.acesso.dto.UsuarioResponse;
import erp_marketing.backend.acesso.entity.Perfil;
import erp_marketing.backend.acesso.service.UsuarioService;
import jakarta.validation.Valid;

/** Cadastro de usuários (RF02, RF05) — só Administrador. */
@RestController
@RequestMapping("/api/usuarios")
@PreAuthorize("hasRole('ADMINISTRADOR')")
public class UsuarioController {

	private final UsuarioService usuarioService;

	public UsuarioController(UsuarioService usuarioService) {
		this.usuarioService = usuarioService;
	}

	@GetMapping
	public Page<UsuarioResponse> listar(@RequestParam(required = false) String nome,
			@RequestParam(required = false) Perfil perfil, @RequestParam(required = false) Boolean ativo,
			@PageableDefault(size = 20, sort = "nome", direction = Sort.Direction.ASC) Pageable pageable) {
		return usuarioService.listar(nome, perfil, ativo, pageable);
	}

	@GetMapping("/{id}")
	public UsuarioResponse buscar(@PathVariable Long id) {
		return usuarioService.buscar(id);
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	public UsuarioResponse criar(@Valid @RequestBody UsuarioCriacaoRequest request) {
		return usuarioService.criar(request);
	}

	@PutMapping("/{id}")
	public UsuarioResponse editar(@PathVariable Long id, @Valid @RequestBody UsuarioEdicaoRequest request) {
		return usuarioService.editar(id, request);
	}

	@PatchMapping("/{id}/desativar")
	public UsuarioResponse desativar(@PathVariable Long id) {
		return usuarioService.desativar(id);
	}

	@PatchMapping("/{id}/ativar")
	public UsuarioResponse ativar(@PathVariable Long id) {
		return usuarioService.ativar(id);
	}

	@PutMapping("/{id}/senha")
	public ResponseEntity<Void> redefinirSenha(@PathVariable Long id,
			@Valid @RequestBody RedefinirSenhaRequest request) {
		usuarioService.redefinirSenha(id, request.novaSenha());
		return ResponseEntity.noContent().build();
	}

}
