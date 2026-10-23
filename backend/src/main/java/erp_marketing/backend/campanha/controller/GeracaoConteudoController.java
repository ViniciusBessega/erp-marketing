package erp_marketing.backend.campanha.controller;

import java.util.List;

import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import erp_marketing.backend.campanha.dto.CampanhaDetalhe;
import erp_marketing.backend.campanha.dto.ChamadaApiResumo;
import erp_marketing.backend.campanha.dto.GeracaoResumo;
import erp_marketing.backend.campanha.dto.LegendaRequest;
import erp_marketing.backend.campanha.dto.TarefaIa;
import erp_marketing.backend.campanha.service.GeracaoConteudoService;
import erp_marketing.backend.campanha.service.TarefasIaService;
import erp_marketing.backend.comum.seguranca.UsuarioLogado;
import erp_marketing.backend.configuracao.entity.PosicaoLogo;
import erp_marketing.backend.empresa.entity.VarianteLogo;
import jakarta.validation.Valid;

/**
 * Conteúdo da campanha pela IA externa (RF52–RF58): gerar, revisar, editar a legenda, aprovar e baixar.
 * Só o Administrador (RN14); o Operador recebe 403.
 */
@RestController
@RequestMapping("/api/campanhas/{id}")
@PreAuthorize("hasRole('ADMINISTRADOR')")
public class GeracaoConteudoController {

	private final GeracaoConteudoService geracaoService;
	private final TarefasIaService tarefasIa;

	public GeracaoConteudoController(GeracaoConteudoService geracaoService, TarefasIaService tarefasIa) {
		this.geracaoService = geracaoService;
		this.tarefasIa = tarefasIa;
	}

	/**
	 * RF52–RF54: gera (ou gera de novo) imagem e legenda, em segundo plano. Responde na hora (202) com a tarefa;
	 * a situação sai em GET /api/campanhas/tarefas-ia/{tarefaId}.
	 */
	@PostMapping("/geracoes")
	@ResponseStatus(HttpStatus.ACCEPTED)
	public TarefaIa gerar(@PathVariable Long id) {
		return tarefasIa.gerarConteudo(id, UsuarioLogado.id());
	}

	/** As versões geradas, sem os bytes das imagens (RNF09). */
	@GetMapping("/geracoes")
	public List<GeracaoResumo> listar(@PathVariable Long id) {
		return geracaoService.listar(id);
	}

	/** A imagem de uma versão, já com o logo, para mostrar na tela. */
	@GetMapping("/geracoes/{geracaoId}/imagem")
	public ResponseEntity<byte[]> imagem(@PathVariable Long id, @PathVariable Long geracaoId) {
		GeracaoConteudoService.Imagem imagem = geracaoService.imagem(id, geracaoId);
		// noCache: a imagem muda quando o Administrador ajusta o logo
		return ResponseEntity.ok()
				.contentType(MediaType.parseMediaType(imagem.mime()))
				.cacheControl(CacheControl.noCache())
				.body(imagem.bytes());
	}

	/**
	 * RF11: prévia do logo em outra posição, tamanho (% do lado menor da imagem, 10 a 40) ou versão, sem gravar.
	 * Ex.: GET .../geracoes/5/previa-logo?posicao=SUP_DIR&tamanho=25&variante=ALTERNATIVO
	 */
	@GetMapping("/geracoes/{geracaoId}/previa-logo")
	public ResponseEntity<byte[]> previaLogo(@PathVariable Long id, @PathVariable Long geracaoId,
			@RequestParam PosicaoLogo posicao, @RequestParam short tamanho, @RequestParam VarianteLogo variante) {
		byte[] previa = geracaoService.previaLogo(id, geracaoId,
				new GeracaoConteudoService.AjusteLogo(posicao, tamanho, variante));
		return ResponseEntity.ok().contentType(MediaType.IMAGE_PNG).cacheControl(CacheControl.noStore()).body(previa);
	}

	/** RF11: grava o ajuste do logo (a imagem da versão é refeita, sem chamar a IA). */
	@PatchMapping("/geracoes/{geracaoId}/logo")
	public CampanhaDetalhe ajustarLogo(@PathVariable Long id, @PathVariable Long geracaoId,
			@RequestBody GeracaoConteudoService.AjusteLogo ajuste) {
		return geracaoService.ajustarLogo(id, geracaoId, ajuste);
	}

	/** Volta para uma versão anterior. */
	@PatchMapping("/geracoes/{geracaoId}/selecionar")
	public CampanhaDetalhe selecionar(@PathVariable Long id, @PathVariable Long geracaoId) {
		return geracaoService.selecionar(id, geracaoId);
	}

	/** RF54: grava a legenda editada. */
	@PatchMapping("/legenda")
	public CampanhaDetalhe salvarLegenda(@PathVariable Long id, @Valid @RequestBody LegendaRequest request) {
		return geracaoService.salvarLegenda(id, request.legenda());
	}

	/** RF55: aprova (RN14), se a legenda não tiver termo proibido (RN21) nem promoção fora do período (RN12). */
	@PatchMapping("/aprovar")
	public CampanhaDetalhe aprovar(@PathVariable Long id) {
		return geracaoService.aprovar(id, UsuarioLogado.id());
	}

	/** RF56: download da imagem aprovada, para publicar manualmente. */
	@GetMapping("/imagem")
	public ResponseEntity<byte[]> baixar(@PathVariable Long id) {
		GeracaoConteudoService.Imagem imagem = geracaoService.imagemAprovada(id);
		String extensao = switch (imagem.mime()) {
			case "image/jpeg" -> "jpg";
			case "image/webp" -> "webp";
			default -> "png";
		};
		return ResponseEntity.ok()
				.contentType(MediaType.parseMediaType(imagem.mime()))
				.header(HttpHeaders.CONTENT_DISPOSITION,
						ContentDisposition.attachment().filename("campanha-" + id + "." + extensao).build().toString())
				.body(imagem.bytes());
	}

	/** RF58: as chamadas à IA externa desta campanha, com duração, sucesso ou erro. */
	@GetMapping("/chamadas-api")
	public List<ChamadaApiResumo> chamadas(@PathVariable Long id) {
		return geracaoService.chamadas(id);
	}

}
