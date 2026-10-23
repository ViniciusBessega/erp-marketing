package erp_marketing.backend.empresa.controller;

import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import erp_marketing.backend.empresa.dto.EmpresaDadosRequest;
import erp_marketing.backend.empresa.dto.EmpresaResponse;
import erp_marketing.backend.empresa.dto.IdentidadeVisualRequest;
import erp_marketing.backend.empresa.dto.TermoProibidoRequest;
import erp_marketing.backend.empresa.dto.TermoProibidoResponse;
import erp_marketing.backend.empresa.service.EmpresaService;
import erp_marketing.backend.empresa.entity.VarianteLogo;
import erp_marketing.backend.empresa.service.EmpresaService.Logo;
import jakarta.validation.Valid;

/**
 * Dados da empresa e identidade visual (RF07–RF10).
 * Leitura liberada a qualquer usuário autenticado; alterações só para Administrador.
 */
@RestController
@RequestMapping("/api/empresa")
public class EmpresaController {

	private final EmpresaService empresaService;

	public EmpresaController(EmpresaService empresaService) {
		this.empresaService = empresaService;
	}

	/** 200 com os dados, ou 204 se a empresa ainda não foi cadastrada. */
	@GetMapping
	public ResponseEntity<EmpresaResponse> consultar() {
		return empresaService.consultar()
				.map(ResponseEntity::ok)
				.orElseGet(() -> ResponseEntity.noContent().build());
	}

	@PutMapping
	@PreAuthorize("hasRole('ADMINISTRADOR')")
	public EmpresaResponse salvarDados(@Valid @RequestBody EmpresaDadosRequest request) {
		return empresaService.salvarDados(request);
	}

	@PutMapping("/identidade-visual")
	@PreAuthorize("hasRole('ADMINISTRADOR')")
	public EmpresaResponse salvarIdentidadeVisual(@Valid @RequestBody IdentidadeVisualRequest request) {
		return empresaService.salvarIdentidadeVisual(request);
	}

	@PostMapping("/termos-proibidos")
	@PreAuthorize("hasRole('ADMINISTRADOR')")
	@ResponseStatus(HttpStatus.CREATED)
	public TermoProibidoResponse adicionarTermo(@Valid @RequestBody TermoProibidoRequest request) {
		return empresaService.adicionarTermo(request.termo());
	}

	@DeleteMapping("/termos-proibidos/{id}")
	@PreAuthorize("hasRole('ADMINISTRADOR')")
	public ResponseEntity<Void> removerTermo(@PathVariable Long id) {
		empresaService.removerTermo(id);
		return ResponseEntity.noContent().build();
	}

	/** Devolve os bytes do logo com o Content-Type real da imagem. */
	@GetMapping("/logo")
	public ResponseEntity<byte[]> obterLogo() {
		return bytes(empresaService.obterLogo(VarianteLogo.PRINCIPAL));
	}

	@PutMapping(path = "/logo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	@PreAuthorize("hasRole('ADMINISTRADOR')")
	public ResponseEntity<Void> salvarLogo(@RequestParam("arquivo") MultipartFile arquivo) {
		empresaService.salvarLogo(arquivo, VarianteLogo.PRINCIPAL);
		return ResponseEntity.noContent().build();
	}

	@DeleteMapping("/logo")
	@PreAuthorize("hasRole('ADMINISTRADOR')")
	public ResponseEntity<Void> removerLogo() {
		empresaService.removerLogo(VarianteLogo.PRINCIPAL);
		return ResponseEntity.noContent().build();
	}

	/** Logo alternativo: o mesmo logo em outra cor, para trocar na imagem da campanha quando o principal some. */
	@GetMapping("/logo-alternativo")
	public ResponseEntity<byte[]> obterLogoAlternativo() {
		return bytes(empresaService.obterLogo(VarianteLogo.ALTERNATIVO));
	}

	@PutMapping(path = "/logo-alternativo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	@PreAuthorize("hasRole('ADMINISTRADOR')")
	public ResponseEntity<Void> salvarLogoAlternativo(@RequestParam("arquivo") MultipartFile arquivo) {
		empresaService.salvarLogo(arquivo, VarianteLogo.ALTERNATIVO);
		return ResponseEntity.noContent().build();
	}

	@DeleteMapping("/logo-alternativo")
	@PreAuthorize("hasRole('ADMINISTRADOR')")
	public ResponseEntity<Void> removerLogoAlternativo() {
		empresaService.removerLogo(VarianteLogo.ALTERNATIVO);
		return ResponseEntity.noContent().build();
	}

	private static ResponseEntity<byte[]> bytes(Logo logo) {
		return ResponseEntity.ok()
				.contentType(MediaType.parseMediaType(logo.mime()))
				.cacheControl(CacheControl.noCache())
				.body(logo.bytes());
	}

}
