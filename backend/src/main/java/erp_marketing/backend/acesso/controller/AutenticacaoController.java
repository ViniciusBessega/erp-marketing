package erp_marketing.backend.acesso.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import erp_marketing.backend.acesso.dto.LoginRequest;
import erp_marketing.backend.acesso.dto.LoginResponse;
import erp_marketing.backend.acesso.dto.TrocarSenhaRequest;
import erp_marketing.backend.acesso.dto.UsuarioResponse;
import erp_marketing.backend.acesso.service.AutenticacaoService;
import erp_marketing.backend.acesso.service.UsuarioService;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/auth")
public class AutenticacaoController {

	private final AutenticacaoService autenticacaoService;
	private final UsuarioService usuarioService;

	public AutenticacaoController(AutenticacaoService autenticacaoService, UsuarioService usuarioService) {
		this.autenticacaoService = autenticacaoService;
		this.usuarioService = usuarioService;
	}

	/** RF01 — rota pública (liberada no SegurancaConfig). */
	@PostMapping("/login")
	public LoginResponse login(@Valid @RequestBody LoginRequest request) {
		return autenticacaoService.login(request);
	}

	@GetMapping("/me")
	public UsuarioResponse me() {
		return usuarioService.usuarioLogado();
	}

	/** RF05 — qualquer usuário autenticado troca a própria senha. */
	@PutMapping("/minha-senha")
	public ResponseEntity<Void> trocarMinhaSenha(@Valid @RequestBody TrocarSenhaRequest request) {
		usuarioService.trocarPropriaSenha(request.senhaAtual(), request.novaSenha());
		return ResponseEntity.noContent().build();
	}

}
