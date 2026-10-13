package erp_marketing.backend.importacao.service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import erp_marketing.backend.acesso.repository.UsuarioRepository;
import erp_marketing.backend.comum.erro.NegocioException;
import erp_marketing.backend.comum.erro.RecursoNaoEncontradoException;
import erp_marketing.backend.comum.seguranca.UsuarioLogado;
import erp_marketing.backend.importacao.dto.ImportacaoDetalhe;
import erp_marketing.backend.importacao.dto.ImportacaoResumo;
import erp_marketing.backend.importacao.entity.Importacao;
import erp_marketing.backend.importacao.entity.ImportacaoErro;
import erp_marketing.backend.importacao.entity.StatusImportacao;
import erp_marketing.backend.importacao.entity.TipoImportacao;
import erp_marketing.backend.importacao.repository.ImportacaoRepository;

/**
 * Importação CSV em dois passos (RF35, RF36):
 * <ol>
 * <li><b>validar</b>: lê o arquivo, confere cada linha e grava a importação (VALIDADA) com o relatório de erros.
 * Nada do conteúdo é gravado ainda.</li>
 * <li><b>confirmar</b>: o arquivo é enviado de novo (o banco não guarda o conteúdo), validado outra vez contra
 * os dados atuais e gravado inteiro numa transação só. Só é aceita se não houver nenhum erro: tudo ou nada.
 * Ou <b>descartar</b>, que só muda o status.</li>
 * </ol>
 * Uma importação já confirmada também pode ser descartada: aí os dados que ela gravou são desfeitos
 * ({@link DesfazerImportacao}).
 */
@Service
public class ImportacaoService {

	private final ImportacaoRepository importacaoRepository;
	private final UsuarioRepository usuarioRepository;
	private final DesfazerImportacao desfazerImportacao;
	private final Map<TipoImportacao, ImportadorCsv<?>> importadores = new EnumMap<>(TipoImportacao.class);

	/** O Spring injeta todas as implementações de ImportadorCsv; ficam num mapa pelo tipo. */
	public ImportacaoService(ImportacaoRepository importacaoRepository, UsuarioRepository usuarioRepository,
			DesfazerImportacao desfazerImportacao, List<ImportadorCsv<?>> importadores) {
		this.importacaoRepository = importacaoRepository;
		this.usuarioRepository = usuarioRepository;
		this.desfazerImportacao = desfazerImportacao;
		importadores.forEach(i -> this.importadores.put(i.tipo(), i));
	}

	@Transactional
	public ImportacaoDetalhe validar(TipoImportacao tipo, MultipartFile arquivo) {
		ImportadorCsv<?> importador = importador(tipo);
		List<LinhaCsv> linhas = LeitorCsv.ler(conteudo(arquivo), importador.colunas(), importador.obrigatorias());
		ErrosImportacao erros = new ErrosImportacao();
		importador.validar(linhas, erros);

		Importacao importacao = new Importacao();
		importacao.setUsuario(usuarioRepository.getReferenceById(UsuarioLogado.id()));
		importacao.setTipo(tipo);
		importacao.setArquivoNome(nomeDoArquivo(arquivo));
		importacao.setStatus(StatusImportacao.VALIDADA);
		importacao.setTotalLinhas(linhas.size());
		importacao.setLinhasComErro(erros.linhasComErro());
		for (ErrosImportacao.Erro e : erros.emOrdem()) {
			ImportacaoErro erro = new ImportacaoErro();
			erro.setImportacao(importacao);
			erro.setLinha(e.linha());
			erro.setCampo(e.campo());
			erro.setMensagem(e.mensagem());
			importacao.getErros().add(erro);
		}
		importacaoRepository.save(importacao);
		return ImportacaoDetalhe.de(importacao);
	}

	@Transactional
	public ImportacaoDetalhe confirmar(Long id, MultipartFile arquivo) {
		Importacao importacao = importacaoRepository.buscarParaAtualizar(id).orElseThrow(() -> naoEncontrada(id));
		exigirValidada(importacao);
		if (importacao.getLinhasComErro() > 0) {
			throw new NegocioException("O arquivo validado tem " + importacao.getLinhasComErro()
					+ " linha(s) com erro. Corrija o arquivo e valide de novo.");
		}
		ImportadorCsv<?> importador = importador(importacao.getTipo());
		List<LinhaCsv> linhas = LeitorCsv.ler(conteudo(arquivo), importador.colunas(), importador.obrigatorias());
		if (!importacao.getArquivoNome().equals(nomeDoArquivo(arquivo)) || linhas.size() != importacao.getTotalLinhas()) {
			throw new NegocioException("O arquivo enviado não é o mesmo que foi validado (\""
					+ importacao.getArquivoNome() + "\", " + importacao.getTotalLinhas() + " linhas).");
		}
		gravar(importador, linhas, importacao);
		importacao.setStatus(StatusImportacao.CONFIRMADA);
		importacao.setOrigemRegistrada(true); // os registros gravados acima guardam importacao_id
		return ImportacaoDetalhe.de(importacao);
	}

	/**
	 * Validada: só muda o status (nada tinha sido gravado). Confirmada: desfaz os dados gravados por ela e muda
	 * o status, na mesma transação; se algo já foi usado depois, recusa e nada muda.
	 */
	@Transactional
	public ImportacaoDetalhe descartar(Long id) {
		Importacao importacao = importacaoRepository.buscarParaAtualizar(id).orElseThrow(() -> naoEncontrada(id));
		switch (importacao.getStatus()) {
			case VALIDADA -> importacao.setStatus(StatusImportacao.DESCARTADA);
			case CONFIRMADA -> {
				if (!importacao.isOrigemRegistrada()) {
					throw new NegocioException("Esta importação foi confirmada antes de o sistema guardar a origem "
							+ "dos dados e não pode ser desfeita automaticamente. Desative os registros pelas telas.");
				}
				desfazerImportacao.desfazer(importacao);
				importacao.setStatus(StatusImportacao.DESCARTADA);
				importacao.setDesfeitaEm(LocalDateTime.now());
			}
			case DESCARTADA -> throw new NegocioException("Esta importação já foi descartada.");
		}
		return ImportacaoDetalhe.de(importacao);
	}

	@Transactional(readOnly = true)
	public Page<ImportacaoResumo> listar(TipoImportacao tipo, StatusImportacao status, Pageable pageable) {
		return importacaoRepository.listar(tipo, status, pageable).map(ImportacaoResumo::de);
	}

	@Transactional(readOnly = true)
	public ImportacaoDetalhe detalhar(Long id) {
		return ImportacaoDetalhe.de(importacaoRepository.findById(id).orElseThrow(() -> naoEncontrada(id)));
	}

	/** Arquivo modelo: cabeçalho e uma linha de exemplo, separados por ";", com BOM para o Excel ler os acentos. */
	public byte[] modelo(TipoImportacao tipo) {
		ImportadorCsv<?> importador = importador(tipo);
		String csv = "﻿" + String.join(";", importador.colunas()) + "\r\n"
				+ String.join(";", importador.exemplo()) + "\r\n";
		return csv.getBytes(StandardCharsets.UTF_8);
	}

	/**
	 * Valida de novo (os dados podem ter mudado desde a validação, ex.: alguém cadastrou o mesmo CPF) e grava.
	 * O tipo genérico T liga o que o validar devolve ao que o gravar recebe.
	 */
	private <T> void gravar(ImportadorCsv<T> importador, List<LinhaCsv> linhas, Importacao importacao) {
		ErrosImportacao erros = new ErrosImportacao();
		List<T> registros = importador.validar(linhas, erros);
		if (!erros.vazio()) {
			ErrosImportacao.Erro primeiro = erros.emOrdem().getFirst();
			throw new NegocioException("Os dados do sistema mudaram desde a validação e agora " + erros.linhasComErro()
					+ " linha(s) têm erro (ex.: linha " + primeiro.linha() + ": " + primeiro.mensagem()
					+ "). Valide o arquivo de novo.");
		}
		importador.gravar(registros, importacao);
	}

	private ImportadorCsv<?> importador(TipoImportacao tipo) {
		ImportadorCsv<?> importador = importadores.get(tipo);
		if (importador == null) {
			throw new IllegalStateException("Nenhum importador para o tipo " + tipo);
		}
		return importador;
	}

	private static void exigirValidada(Importacao importacao) {
		if (importacao.getStatus() != StatusImportacao.VALIDADA) {
			throw new NegocioException("Esta importação já foi "
					+ (importacao.getStatus() == StatusImportacao.CONFIRMADA ? "confirmada." : "descartada."));
		}
	}

	private static byte[] conteudo(MultipartFile arquivo) {
		if (arquivo == null || arquivo.isEmpty()) {
			throw new NegocioException("Escolha o arquivo CSV.");
		}
		try {
			return arquivo.getBytes();
		} catch (IOException e) {
			throw new NegocioException("Não foi possível ler o arquivo enviado.");
		}
	}

	private static String nomeDoArquivo(MultipartFile arquivo) {
		String nome = arquivo.getOriginalFilename();
		if (nome == null || nome.isBlank()) {
			return "arquivo.csv";
		}
		return nome.length() > 255 ? nome.substring(0, 255) : nome;
	}

	private static RecursoNaoEncontradoException naoEncontrada(Long id) {
		return new RecursoNaoEncontradoException("Importação " + id + " não encontrada.");
	}

}
