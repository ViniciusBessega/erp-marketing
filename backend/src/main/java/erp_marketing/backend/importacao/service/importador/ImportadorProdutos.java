package erp_marketing.backend.importacao.service.importador;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import org.springframework.stereotype.Component;

import erp_marketing.backend.catalogo.dto.ProdutoRequest;
import erp_marketing.backend.catalogo.entity.Categoria;
import erp_marketing.backend.catalogo.repository.CategoriaRepository;
import erp_marketing.backend.catalogo.repository.ProdutoRepository;
import erp_marketing.backend.catalogo.service.ProdutoService;
import erp_marketing.backend.importacao.entity.Importacao;
import erp_marketing.backend.importacao.entity.TipoImportacao;
import erp_marketing.backend.importacao.service.CamposDaLinha;
import erp_marketing.backend.importacao.service.ConversorCampos;
import erp_marketing.backend.importacao.service.ErrosImportacao;
import erp_marketing.backend.importacao.service.ImportadorCsv;
import erp_marketing.backend.importacao.service.LinhaCsv;
import erp_marketing.backend.importacao.service.RastroImportacao;
import jakarta.validation.Validator;

/**
 * Importa produtos (RF18). A categoria é o nome dela (um nível) ou o caminho completo (subcategoria) e
 * precisa ser do último nível (RN08).
 */
@Component
public class ImportadorProdutos implements ImportadorCsv<ImportadorProdutos.ProdutoImportado> {

	static final String NOME = "nome";
	static final String CATEGORIA = "categoria";
	static final String DESCRICAO = "descricao";
	static final String PRECO = "preco";
	static final String PRECO_PROMOCIONAL = "preco_promocional";
	static final String PROMOCAO_INICIO = "promocao_inicio";
	static final String PROMOCAO_FIM = "promocao_fim";

	/** Coluna do CSV para cada campo do ProdutoRequest (nas mensagens de Bean Validation). */
	private static final Map<String, String> COLUNA_DO_CAMPO = Map.of("categoriaId", CATEGORIA, "nome", NOME,
			"descricao", DESCRICAO, "preco", PRECO, "precoPromocional", PRECO_PROMOCIONAL,
			"promocaoInicio", PROMOCAO_INICIO, "promocaoFim", PROMOCAO_FIM);

	public record ProdutoImportado(int linha, ProdutoRequest request) {
	}

	private final CategoriaRepository categoriaRepository;
	private final ProdutoRepository produtoRepository;
	private final ProdutoService produtoService;
	private final Validator validator;
	private final RastroImportacao rastro;

	public ImportadorProdutos(CategoriaRepository categoriaRepository, ProdutoRepository produtoRepository,
			ProdutoService produtoService, Validator validator, RastroImportacao rastro) {
		this.categoriaRepository = categoriaRepository;
		this.produtoRepository = produtoRepository;
		this.produtoService = produtoService;
		this.validator = validator;
		this.rastro = rastro;
	}

	@Override
	public TipoImportacao tipo() {
		return TipoImportacao.PRODUTOS;
	}

	@Override
	public List<String> colunas() {
		return List.of(NOME, CATEGORIA, DESCRICAO, PRECO, PRECO_PROMOCIONAL, PROMOCAO_INICIO, PROMOCAO_FIM);
	}

	@Override
	public List<String> obrigatorias() {
		return List.of(NOME, CATEGORIA, PRECO);
	}

	@Override
	public List<String> exemplo() {
		return List.of("Vestido floral", "Vestidos", "Vestido de viscose, comprimento midi",
				"149,90", "129,90", "01/11/2026", "30/11/2026");
	}

	@Override
	public List<ProdutoImportado> validar(List<LinhaCsv> linhas, ErrosImportacao erros) {
		List<Categoria> todas = categoriaRepository.findAllComPai();
		Map<String, Categoria> categorias = CaminhosCategoria.indexar(todas);
		Set<Long> comSubcategorias = new HashSet<>();
		todas.stream().filter(c -> c.getCategoriaPai() != null).forEach(c -> comSubcategorias.add(c.getCategoriaPai().getId()));

		// "nome normalizado|id da categoria" de cada produto: os do banco e os já lidos no arquivo
		Set<String> noBanco = new HashSet<>();
		for (Object[] p : produtoRepository.listarNomesECategorias()) {
			noBanco.add(chave((String) p[0], (Long) p[1]));
		}
		Map<String, Integer> noArquivo = new HashMap<>();

		List<ProdutoImportado> validos = new ArrayList<>();
		for (LinhaCsv linha : linhas) {
			CamposDaLinha campos = new CamposDaLinha(linha, erros);
			String nome = campos.texto(NOME, true, 150);
			Categoria categoria = categoria(campos, categorias, comSubcategorias);
			String descricao = campos.texto(DESCRICAO, false, 5000);
			BigDecimal preco = campos.decimal(PRECO, true);
			BigDecimal precoPromocional = campos.decimal(PRECO_PROMOCIONAL, false);
			LocalDate inicio = campos.data(PROMOCAO_INICIO, false);
			LocalDate fim = campos.data(PROMOCAO_FIM, false);
			if (campos.temErro()) {
				continue;
			}
			verificarPromocao(campos, preco, precoPromocional, inicio, fim);

			String chave = chave(nome, categoria.getId());
			if (noBanco.contains(chave)) {
				campos.erro(NOME, "Já existe um produto com este nome nesta categoria.");
			} else if (noArquivo.containsKey(chave)) {
				campos.erro(NOME, "Produto repetido no arquivo (igual ao da linha " + noArquivo.get(chave) + ").");
			}
			noArquivo.putIfAbsent(chave, linha.numero());

			ProdutoRequest request = new ProdutoRequest(categoria.getId(), nome, descricao, preco, precoPromocional,
					inicio, fim);
			if (!campos.temErro()) {
				erros.adicionarViolacoes(linha.numero(), validator.validate(request), COLUNA_DO_CAMPO);
			}
			if (!campos.temErro()) {
				validos.add(new ProdutoImportado(linha.numero(), request));
			}
		}
		return validos;
	}

	@Override
	public void gravar(List<ProdutoImportado> produtos, Importacao importacao) {
		for (ProdutoImportado p : produtos) {
			ImportadorCsv.naLinha(p.linha(), () -> {
				Long id = produtoService.criar(p.request()).id();
				rastro.marcar(RastroImportacao.Tabela.PRODUTO, id, importacao);
			});
		}
	}

	/** A categoria precisa existir, estar ativa e ser do último nível (RN08). */
	private static Categoria categoria(CamposDaLinha campos, Map<String, Categoria> categorias,
			Set<Long> comSubcategorias) {
		String caminho = campos.texto(CATEGORIA, true, 400);
		if (caminho == null) {
			return null;
		}
		Categoria categoria = categorias.get(CaminhosCategoria.chave(CaminhosCategoria.niveis(caminho)));
		if (categoria == null) {
			campos.erro(CATEGORIA, "Categoria \"" + caminho + "\" não encontrada. Escreva o nome da categoria "
					+ "(ex.: Vestidos) ou, se for subcategoria, o caminho completo (ex.: Vestuário > Feminino > Vestidos).");
		} else if (!categoria.isAtivo()) {
			campos.erro(CATEGORIA, "A categoria \"" + caminho + "\" está inativa.");
		} else if (comSubcategorias.contains(categoria.getId())) {
			campos.erro(CATEGORIA, "A categoria \"" + caminho + "\" tem subcategorias. "
					+ "Use uma categoria do último nível.");
		}
		return categoria;
	}

	/** RN12: os três campos de promoção juntos, preço promocional menor que o preço e fim depois do início. */
	private static void verificarPromocao(CamposDaLinha campos, BigDecimal preco, BigDecimal precoPromocional,
			LocalDate inicio, LocalDate fim) {
		long preenchidos = Stream.of(precoPromocional, inicio, fim).filter(v -> v != null).count();
		if (preenchidos == 0) {
			return;
		}
		if (preenchidos < 3) {
			campos.erro(PRECO_PROMOCIONAL, "Para ter promoção, preencha o preço promocional, o início e o fim.");
			return;
		}
		if (precoPromocional.compareTo(preco) >= 0) {
			campos.erro(PRECO_PROMOCIONAL, "O preço promocional deve ser menor que o preço.");
		}
		if (fim.isBefore(inicio)) {
			campos.erro(PROMOCAO_FIM, "O fim da promoção não pode ser antes do início.");
		}
	}

	private static String chave(String nome, Long categoriaId) {
		return ConversorCampos.normalizar(nome) + "|" + categoriaId;
	}

}
