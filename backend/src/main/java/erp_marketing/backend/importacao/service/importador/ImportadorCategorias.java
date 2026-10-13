package erp_marketing.backend.importacao.service.importador;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.stereotype.Component;

import erp_marketing.backend.catalogo.entity.Categoria;
import erp_marketing.backend.catalogo.repository.CategoriaRepository;
import erp_marketing.backend.catalogo.repository.ProdutoRepository;
import erp_marketing.backend.catalogo.service.CategoriaService;
import erp_marketing.backend.importacao.entity.Importacao;
import erp_marketing.backend.importacao.entity.TipoImportacao;
import erp_marketing.backend.importacao.service.CamposDaLinha;
import erp_marketing.backend.importacao.service.ErrosImportacao;
import erp_marketing.backend.importacao.service.ImportadorCsv;
import erp_marketing.backend.importacao.service.LinhaCsv;
import erp_marketing.backend.importacao.service.RastroImportacao;

/**
 * Importa a árvore de categorias (RF16, RN08). Cada linha é um caminho de 1 a 3 níveis: o comum é um nível só
 * (ex.: "Vestidos"); subcategorias são opcionais (ex.: "Vestuário > Feminino > Vestidos").
 * Os níveis que ainda não existem são criados; os que já existem são reaproveitados.
 */
@Component
public class ImportadorCategorias implements ImportadorCsv<ImportadorCategorias.CaminhoImportado> {

	static final String CAMINHO = "caminho";

	/** Linha validada: os nomes de cada nível. */
	public record CaminhoImportado(int linha, List<String> niveis) {
	}

	private final CategoriaRepository categoriaRepository;
	private final ProdutoRepository produtoRepository;
	private final CategoriaService categoriaService;
	private final RastroImportacao rastro;

	public ImportadorCategorias(CategoriaRepository categoriaRepository, ProdutoRepository produtoRepository,
			CategoriaService categoriaService, RastroImportacao rastro) {
		this.categoriaRepository = categoriaRepository;
		this.produtoRepository = produtoRepository;
		this.categoriaService = categoriaService;
		this.rastro = rastro;
	}

	@Override
	public TipoImportacao tipo() {
		return TipoImportacao.CATEGORIAS;
	}

	@Override
	public List<String> colunas() {
		return List.of(CAMINHO);
	}

	@Override
	public List<String> obrigatorias() {
		return List.of(CAMINHO);
	}

	@Override
	public List<String> exemplo() {
		return List.of("Vestidos");
	}

	@Override
	public List<CaminhoImportado> validar(List<LinhaCsv> linhas, ErrosImportacao erros) {
		Map<String, Categoria> existentes = CaminhosCategoria.indexar(categoriaRepository.findAllComPai());
		Set<Long> comProdutos = categoriasComProdutos();
		Map<String, Integer> linhaDoCaminho = new HashMap<>(); // caminhos completos já vistos no arquivo

		List<CaminhoImportado> validos = new ArrayList<>();
		for (LinhaCsv linha : linhas) {
			CamposDaLinha campos = new CamposDaLinha(linha, erros);
			String caminho = campos.texto(CAMINHO, true, 400);
			if (caminho == null) {
				continue;
			}
			List<String> niveis = CaminhosCategoria.niveis(caminho);
			if (niveis.stream().anyMatch(String::isEmpty)) {
				campos.erro(CAMINHO, "Caminho com nível vazio. Escreva só o nome (ex.: Vestidos) ou separe "
						+ "os níveis com \">\" (ex.: Vestuário > Feminino).");
				continue;
			}
			if (niveis.size() > Categoria.NIVEL_MAXIMO) {
				campos.erro(CAMINHO, "As categorias podem ter no máximo " + Categoria.NIVEL_MAXIMO + " níveis.");
				continue;
			}
			if (niveis.stream().anyMatch(n -> n.length() > 100)) {
				campos.erro(CAMINHO, "Cada nível pode ter no máximo 100 caracteres.");
				continue;
			}
			String chave = CaminhosCategoria.chave(niveis);
			Integer repetida = linhaDoCaminho.putIfAbsent(chave, linha.numero());
			if (repetida != null) {
				campos.erro(CAMINHO, "Caminho repetido no arquivo (igual ao da linha " + repetida + ").");
				continue;
			}
			if (existentes.containsKey(chave)) {
				campos.erro(CAMINHO, "Esta categoria já está cadastrada.");
				continue;
			}
			verificarNiveisExistentes(niveis, existentes, comProdutos, campos);
			if (!campos.temErro()) {
				validos.add(new CaminhoImportado(linha.numero(), niveis));
			}
		}
		return validos;
	}

	/**
	 * Os níveis do caminho que já existem vão ganhar uma subcategoria nova: precisam estar ativos e
	 * não podem ter produtos, porque produto só fica em categoria folha (RN08).
	 */
	private void verificarNiveisExistentes(List<String> niveis, Map<String, Categoria> existentes,
			Set<Long> comProdutos, CamposDaLinha campos) {
		for (int i = 1; i < niveis.size(); i++) {
			Categoria pai = existentes.get(CaminhosCategoria.chave(niveis.subList(0, i)));
			if (pai == null) {
				return; // daqui para baixo, tudo será criado
			}
			if (!pai.isAtivo()) {
				campos.erro(CAMINHO, "A categoria \"" + pai.getNome() + "\" está inativa.");
				return;
			}
			if (comProdutos.contains(pai.getId())) {
				campos.erro(CAMINHO, "\"" + pai.getNome() + "\" já tem produtos e por isso não pode ganhar "
						+ "subcategorias (produto só fica no último nível).");
				return;
			}
		}
	}

	@Override
	public void gravar(List<CaminhoImportado> caminhos, Importacao importacao) {
		// id de cada caminho já existente ou criado nesta importação
		Map<String, Long> ids = new HashMap<>();
		CaminhosCategoria.indexar(categoriaRepository.findAllComPai()).forEach((chave, c) -> ids.put(chave, c.getId()));

		for (CaminhoImportado caminho : caminhos) {
			ImportadorCsv.naLinha(caminho.linha(), () -> {
				Long paiId = null;
				for (int i = 1; i <= caminho.niveis().size(); i++) {
					String chave = CaminhosCategoria.chave(caminho.niveis().subList(0, i));
					Long id = ids.get(chave);
					if (id == null) {
						id = categoriaService.criar(caminho.niveis().get(i - 1), paiId).id();
						// Só as categorias criadas aqui são da importação; as reaproveitadas não
						rastro.marcar(RastroImportacao.Tabela.CATEGORIA, id, importacao);
						ids.put(chave, id);
					}
					paiId = id;
				}
			});
		}
	}

	private Set<Long> categoriasComProdutos() {
		Set<Long> ids = new HashSet<>();
		for (Object[] linha : produtoRepository.contarPorCategoria()) {
			ids.add((Long) linha[0]);
		}
		return ids;
	}

}
