package erp_marketing.backend.empresa.controller;

import java.util.List;
import java.util.Set;

import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.request.WebRequest;

import com.fasterxml.jackson.annotation.JsonProperty;

import erp_marketing.backend.comum.erro.RecursoNaoEncontradoException;
import erp_marketing.backend.empresa.service.IconeService;
import erp_marketing.backend.empresa.service.IconeService.Marca;

/**
 * Ícones do site e manifest, gerados a partir do logo da empresa. Rotas PÚBLICAS (sem token): o navegador busca
 * o ícone sozinho, antes do login, e não envia o cabeçalho Authorization. Só expõem o que já é público
 * (logo, nome e cor da marca).
 * <p>
 * Cache: o ETag muda quando o logo, o nome ou a cor mudam. O navegador pergunta "mudou?" a cada uso
 * (no-cache) e, se não mudou, recebe 304 sem o arquivo.
 */
@RestController
@RequestMapping("/api/publico")
public class IconeController {

	/** 32 e 48: favicon das abas; 192 e 512: Android (manifest). */
	private static final Set<Integer> TAMANHOS = Set.of(32, 48, 192, 512);
	/** Tamanho recomendado pela Apple para iPhone e iPad. */
	private static final int TAMANHO_APPLE = 180;

	private final IconeService iconeService;

	public IconeController(IconeService iconeService) {
		this.iconeService = iconeService;
	}

	/** Favicon e ícones do Android: /api/publico/icone-32.png, -48, -192, -512. */
	@GetMapping("/icone-{tamanho}.png")
	public ResponseEntity<byte[]> icone(@PathVariable int tamanho, WebRequest requisicao) {
		if (!TAMANHOS.contains(tamanho)) {
			throw new RecursoNaoEncontradoException("Tamanho de ícone não disponível.");
		}
		return png(tamanho, false, requisicao);
	}

	/** Ícone da tela de início do iPhone/iPad (fundo opaco; o iOS arredonda os cantos). */
	@GetMapping("/apple-touch-icon.png")
	public ResponseEntity<byte[]> iconeApple(WebRequest requisicao) {
		return png(TAMANHO_APPLE, true, requisicao);
	}

	/** Web App Manifest: nome e ícones usados pelo Android ao "Adicionar à tela inicial". */
	@GetMapping(value = "/manifest.webmanifest", produces = "application/manifest+json")
	public ResponseEntity<Manifest> manifest() {
		Marca marca = iconeService.marca();
		List<IconeManifest> icones = List.of(
				new IconeManifest("/api/publico/icone-192.png", "192x192", "image/png"),
				new IconeManifest("/api/publico/icone-512.png", "512x512", "image/png"));
		return ResponseEntity.ok()
				.cacheControl(CacheControl.noCache())
				.body(new Manifest(marca.nome(), marca.nome(), "/", "standalone", "#ffffff", marca.corPrimaria(),
						icones));
	}

	private ResponseEntity<byte[]> png(int tamanho, boolean apple, WebRequest requisicao) {
		Marca marca = iconeService.marca();
		String etag = "\"" + marca.versao() + "-" + tamanho + (apple ? "-apple" : "") + "\"";
		// Se o navegador já tem esta versão, responde 304 sem desenhar de novo
		if (requisicao.checkNotModified(etag)) {
			return null;
		}
		return ResponseEntity.ok()
				.contentType(MediaType.IMAGE_PNG)
				.cacheControl(CacheControl.noCache())
				.eTag(etag)
				.body(iconeService.desenhar(marca, tamanho, apple));
	}

	/** Campos com os nomes exigidos pela especificação do manifest. */
	public record Manifest(String name, @JsonProperty("short_name") String nomeCurto,
			@JsonProperty("start_url") String inicio, String display,
			@JsonProperty("background_color") String corFundo, @JsonProperty("theme_color") String corTema,
			List<IconeManifest> icons) {
	}

	public record IconeManifest(String src, String sizes, String type) {
	}

}
