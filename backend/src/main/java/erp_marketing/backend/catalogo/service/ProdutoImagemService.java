package erp_marketing.backend.catalogo.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import erp_marketing.backend.catalogo.dto.ProdutoImagemResponse;
import erp_marketing.backend.catalogo.entity.Produto;
import erp_marketing.backend.catalogo.entity.ProdutoImagem;
import erp_marketing.backend.catalogo.repository.ProdutoImagemRepository;
import erp_marketing.backend.comum.erro.NegocioException;
import erp_marketing.backend.comum.erro.RecursoNaoEncontradoException;
import erp_marketing.backend.comum.imagem.RedimensionadorImagem;
import erp_marketing.backend.comum.imagem.ValidadorImagem;
import erp_marketing.backend.comum.imagem.ValidadorImagem.ImagemValidada;

/** Imagens do produto (RF19, RNF08, RNF09): até 10 por produto, uma delas a principal. */
@Service
public class ProdutoImagemService {

	private final ProdutoImagemRepository imagemRepository;
	private final ProdutoService produtoService;
	private final ValidadorImagem validadorImagem;
	private final RedimensionadorImagem redimensionador;

	public ProdutoImagemService(ProdutoImagemRepository imagemRepository, ProdutoService produtoService,
			ValidadorImagem validadorImagem, RedimensionadorImagem redimensionador) {
		this.imagemRepository = imagemRepository;
		this.produtoService = produtoService;
		this.validadorImagem = validadorImagem;
		this.redimensionador = redimensionador;
	}

	/** Lado máximo, em pixels, das miniaturas mostradas nas listas. */
	public static final int LADO_MINIATURA = 96;

	/** Bytes e tipo de uma imagem, para devolver com o Content-Type correto. */
	public record Arquivo(byte[] bytes, String mime) {
	}

	@Transactional(readOnly = true)
	public List<ProdutoImagemResponse> listar(Long produtoId) {
		produtoService.obter(produtoId);
		return imagemRepository.listarSemConteudo(produtoId);
	}

	@Transactional(readOnly = true)
	public Arquivo arquivo(Long produtoId, Long imagemId) {
		ProdutoImagem imagem = obter(produtoId, imagemId);
		return new Arquivo(imagem.getConteudo(), imagem.getMimeType());
	}

	/**
	 * Miniatura em PNG (até 96 px), gerada na hora a partir da imagem original.
	 * Evita que as listas baixem as fotos originais, que podem ter até 5 MB cada.
	 */
	@Transactional(readOnly = true)
	public Arquivo miniatura(Long produtoId, Long imagemId) {
		ProdutoImagem imagem = obter(produtoId, imagemId);
		return new Arquivo(redimensionador.reduzirParaPng(imagem.getConteudo(), LADO_MINIATURA), "image/png");
	}

	/** A primeira imagem do produto vira a principal automaticamente. */
	@Transactional
	public ProdutoImagemResponse adicionar(Long produtoId, MultipartFile arquivo) {
		Produto produto = produtoService.obter(produtoId);
		long quantidade = imagemRepository.countByProdutoId(produtoId);
		if (quantidade >= ProdutoImagem.MAXIMO_POR_PRODUTO) {
			throw new NegocioException("Este produto já tem " + ProdutoImagem.MAXIMO_POR_PRODUTO
					+ " imagens, o máximo permitido. Exclua uma imagem antes de enviar outra.");
		}
		ImagemValidada validada = validadorImagem.validar(arquivo);

		ProdutoImagem imagem = new ProdutoImagem();
		imagem.setProduto(produto);
		imagem.setConteudo(validada.bytes());
		imagem.setMimeType(validada.mime());
		imagem.setPrincipal(quantidade == 0);
		imagemRepository.saveAndFlush(imagem);
		return resposta(imagem);
	}

	/**
	 * Troca a imagem principal. O índice único parcial só permite uma principal por produto,
	 * então a anterior é desmarcada e gravada (flush) ANTES de marcar a nova, tudo na mesma transação.
	 */
	@Transactional
	public ProdutoImagemResponse definirPrincipal(Long produtoId, Long imagemId) {
		ProdutoImagem nova = obter(produtoId, imagemId);
		if (!nova.isPrincipal()) {
			imagemRepository.findByProdutoIdAndPrincipalTrue(produtoId).ifPresent(atual -> {
				atual.setPrincipal(false);
				imagemRepository.flush();
			});
			nova.setPrincipal(true);
		}
		return resposta(nova);
	}

	/** Se a imagem excluída era a principal, a mais antiga que sobrar assume o lugar. */
	@Transactional
	public void excluir(Long produtoId, Long imagemId) {
		ProdutoImagem imagem = obter(produtoId, imagemId);
		boolean eraPrincipal = imagem.isPrincipal();
		imagemRepository.delete(imagem);
		imagemRepository.flush();
		if (eraPrincipal) {
			Long proxima = imagemRepository.idMaisAntiga(produtoId);
			if (proxima != null) {
				imagemRepository.findById(proxima).ifPresent(i -> i.setPrincipal(true));
			}
		}
	}

	private ProdutoImagem obter(Long produtoId, Long imagemId) {
		return imagemRepository.findByIdAndProdutoId(imagemId, produtoId)
				.orElseThrow(() -> new RecursoNaoEncontradoException("Imagem " + imagemId + " não encontrada."));
	}

	private static ProdutoImagemResponse resposta(ProdutoImagem i) {
		return new ProdutoImagemResponse(i.getId(), i.getMimeType(), i.isPrincipal(), i.getCriadoEm());
	}

}
