package erp_marketing.backend.configuracao.controller;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import erp_marketing.backend.configuracao.dto.ConfiguracaoRequest;
import erp_marketing.backend.configuracao.dto.ConfiguracaoResponse;
import erp_marketing.backend.configuracao.service.ConfiguracaoService;
import jakarta.validation.Valid;

/** Tela de configurações: só Administrador (RF06, RN29). */
@RestController
@RequestMapping("/api/configuracoes")
@PreAuthorize("hasRole('ADMINISTRADOR')")
public class ConfiguracaoController {

	private final ConfiguracaoService configuracaoService;

	public ConfiguracaoController(ConfiguracaoService configuracaoService) {
		this.configuracaoService = configuracaoService;
	}

	@GetMapping
	public ConfiguracaoResponse consultar() {
		return configuracaoService.consultar();
	}

	@PutMapping
	public ConfiguracaoResponse atualizar(@Valid @RequestBody ConfiguracaoRequest request) {
		return configuracaoService.atualizar(request);
	}

}
