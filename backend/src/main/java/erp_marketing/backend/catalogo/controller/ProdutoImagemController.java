package erp_marketing.backend.catalogo.controller;

import java.time.Duration;
import java.util.List;

import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import erp_marketing.backend.catalogo.dto.ProdutoImagemResponse;
import erp_marketing.backend.catalogo.service.ProdutoImagemService;
import erp_marketing.backend.catalogo.service.ProdutoImagemService.Arquivo;

/** Imagens do produto (RF19). Consulta para todos; envio, principal e exclusão só Administrador. */
@RestController
@RequestMapping("/api/produtos/{produtoId}/imagens")
public class ProdutoImagemController {

	private final ProdutoImagemService imagemService;

	public ProdutoImagemController(ProdutoImagemService imagemService) {
		this.imagemService = imagemService;
	}

	@GetMapping
	public List<ProdutoImagemResponse> listar(@PathVariable Long produtoId) {
		return imagemService.listar(produtoId);
	}

	/** Bytes da imagem com o Content-Type real (detectado no envio, não o informado pelo navegador). */
	@GetMapping("/{imagemId}")
	public ResponseEntity<byte[]> arquivo(@PathVariable Long produtoId, @PathVariable Long imagemId) {
		Arquivo arquivo = imagemService.arquivo(produtoId, imagemId);
		return ResponseEntity.ok()
				.contentType(MediaType.parseMediaType(arquivo.mime()))
				.cacheControl(CacheControl.noCache())
				.body(arquivo.bytes());
	}

	/**
	 * Miniatura (PNG, até 96 px) para as listas. Uma imagem nunca é alterada depois de enviada
	 * (só excluída), então o navegador pode guardar a miniatura em cache por um dia.
	 */
	@GetMapping("/{imagemId}/miniatura")
	public ResponseEntity<byte[]> miniatura(@PathVariable Long produtoId, @PathVariable Long imagemId) {
		Arquivo miniatura = imagemService.miniatura(produtoId, imagemId);
		return ResponseEntity.ok()
				.contentType(MediaType.IMAGE_PNG)
				.cacheControl(CacheControl.maxAge(Duration.ofDays(1)).cachePrivate())
				.body(miniatura.bytes());
	}

	@PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	@PreAuthorize("hasRole('ADMINISTRADOR')")
	@ResponseStatus(HttpStatus.CREATED)
	public ProdutoImagemResponse enviar(@PathVariable Long produtoId, @RequestParam("arquivo") MultipartFile arquivo) {
		return imagemService.adicionar(produtoId, arquivo);
	}

	@PatchMapping("/{imagemId}/principal")
	@PreAuthorize("hasRole('ADMINISTRADOR')")
	public ProdutoImagemResponse definirPrincipal(@PathVariable Long produtoId, @PathVariable Long imagemId) {
		return imagemService.definirPrincipal(produtoId, imagemId);
	}

	@DeleteMapping("/{imagemId}")
	@PreAuthorize("hasRole('ADMINISTRADOR')")
	public ResponseEntity<Void> excluir(@PathVariable Long produtoId, @PathVariable Long imagemId) {
		imagemService.excluir(produtoId, imagemId);
		return ResponseEntity.noContent().build();
	}

}
