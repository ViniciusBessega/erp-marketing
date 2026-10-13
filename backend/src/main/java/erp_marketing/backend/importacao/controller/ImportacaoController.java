package erp_marketing.backend.importacao.controller;

import java.nio.charset.StandardCharsets;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import erp_marketing.backend.importacao.dto.ImportacaoDetalhe;
import erp_marketing.backend.importacao.dto.ImportacaoResumo;
import erp_marketing.backend.importacao.entity.StatusImportacao;
import erp_marketing.backend.importacao.entity.TipoImportacao;
import erp_marketing.backend.importacao.service.ImportacaoService;

/** Importação de dados por CSV (RF35, RF36). Só o Administrador: é a carga inicial da empresa. */
@RestController
@RequestMapping("/api/importacoes")
@PreAuthorize("hasRole('ADMINISTRADOR')")
public class ImportacaoController {

	private final ImportacaoService importacaoService;

	public ImportacaoController(ImportacaoService importacaoService) {
		this.importacaoService = importacaoService;
	}

	@GetMapping
	public Page<ImportacaoResumo> listar(@RequestParam(required = false) TipoImportacao tipo,
			@RequestParam(required = false) StatusImportacao status,
			@PageableDefault(size = 20, sort = "criadaEm", direction = Sort.Direction.DESC) Pageable pageable) {
		return importacaoService.listar(tipo, status, pageable);
	}

	@GetMapping("/{id}")
	public ImportacaoDetalhe detalhar(@PathVariable Long id) {
		return importacaoService.detalhar(id);
	}

	/** Arquivo CSV modelo do tipo, com o cabeçalho e uma linha de exemplo. */
	@GetMapping("/modelos/{tipo}")
	public ResponseEntity<byte[]> modelo(@PathVariable TipoImportacao tipo) {
		String nome = "modelo-" + tipo.name().toLowerCase() + ".csv";
		return ResponseEntity.ok()
				.contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
				.header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(nome).build().toString())
				.body(importacaoService.modelo(tipo));
	}

	/** Passo 1: valida o arquivo e devolve o relatório de erros por linha. Ainda não grava os dados. */
	@PostMapping(value = "/validar", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	@ResponseStatus(HttpStatus.CREATED)
	public ImportacaoDetalhe validar(@RequestParam TipoImportacao tipo, @RequestParam("arquivo") MultipartFile arquivo) {
		return importacaoService.validar(tipo, arquivo);
	}

	/** Passo 2: reenvia o mesmo arquivo; se continuar sem erros, grava tudo numa transação só. */
	@PostMapping(value = "/{id}/confirmar", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	public ImportacaoDetalhe confirmar(@PathVariable Long id, @RequestParam("arquivo") MultipartFile arquivo) {
		return importacaoService.confirmar(id, arquivo);
	}

	/**
	 * Validada: descarta sem gravar nada. Confirmada: desfaz os dados que ela gravou (clientes, categorias,
	 * produtos e vendas são excluídos; o saldo importado sai do estoque), ou recusa se algo já foi usado depois.
	 */
	@PostMapping("/{id}/descartar")
	public ImportacaoDetalhe descartar(@PathVariable Long id) {
		return importacaoService.descartar(id);
	}

}
