package erp_marketing.backend.importacao.service.importador;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.stereotype.Component;

import erp_marketing.backend.catalogo.entity.Produto;
import erp_marketing.backend.catalogo.repository.ProdutoRepository;
import erp_marketing.backend.estoque.entity.Estoque;
import erp_marketing.backend.estoque.entity.EstoqueId;
import erp_marketing.backend.estoque.entity.TipoMovimentacao;
import erp_marketing.backend.estoque.repository.EstoqueRepository;
import erp_marketing.backend.estoque.service.EstoqueService;
import erp_marketing.backend.importacao.entity.Importacao;
import erp_marketing.backend.importacao.entity.TipoImportacao;
import erp_marketing.backend.importacao.service.CamposDaLinha;
import erp_marketing.backend.importacao.service.ErrosImportacao;
import erp_marketing.backend.importacao.service.ImportadorCsv;
import erp_marketing.backend.importacao.service.IndicePorNome;
import erp_marketing.backend.importacao.service.LinhaCsv;
import erp_marketing.backend.importacao.service.RastroImportacao;
import erp_marketing.backend.loja.entity.Loja;
import erp_marketing.backend.loja.repository.LojaRepository;

/**
 * Importa o saldo inicial de estoque por produto e loja (RF21, RF22). O saldo entra como uma movimentação de
 * ENTRADA (RF23), para ficar no histórico. Par produto-loja que já tem saldo é recusado: a importação não soma
 * saldo em cima de saldo; para corrigir, use o ajuste na tela de estoque.
 */
@Component
public class ImportadorEstoque implements ImportadorCsv<ImportadorEstoque.SaldoImportado> {

	static final String LOJA = "loja";
	static final String PRODUTO = "produto";
	static final String QUANTIDADE = "quantidade";
	static final String ESTOQUE_MINIMO = "estoque_minimo";

	/** Linha validada. estoqueMinimo nulo = não altera o mínimo. */
	public record SaldoImportado(int linha, Long produtoId, Long lojaId, int quantidade, Integer estoqueMinimo) {
	}

	private final LojaRepository lojaRepository;
	private final ProdutoRepository produtoRepository;
	private final EstoqueRepository estoqueRepository;
	private final EstoqueService estoqueService;
	private final RastroImportacao rastro;

	public ImportadorEstoque(LojaRepository lojaRepository, ProdutoRepository produtoRepository,
			EstoqueRepository estoqueRepository, EstoqueService estoqueService, RastroImportacao rastro) {
		this.lojaRepository = lojaRepository;
		this.produtoRepository = produtoRepository;
		this.estoqueRepository = estoqueRepository;
		this.estoqueService = estoqueService;
		this.rastro = rastro;
	}

	@Override
	public TipoImportacao tipo() {
		return TipoImportacao.ESTOQUE;
	}

	@Override
	public List<String> colunas() {
		return List.of(LOJA, PRODUTO, QUANTIDADE, ESTOQUE_MINIMO);
	}

	@Override
	public List<String> obrigatorias() {
		return List.of(LOJA, PRODUTO, QUANTIDADE);
	}

	@Override
	public List<String> exemplo() {
		return List.of("Loja Centro", "Vestido floral", "20", "5");
	}

	@Override
	public List<SaldoImportado> validar(List<LinhaCsv> linhas, ErrosImportacao erros) {
		IndicePorNome<Loja> lojas = new IndicePorNome<>(lojaRepository.findAll(), Loja::getNome);
		IndicePorNome<Produto> produtos = new IndicePorNome<>(produtoRepository.findAll(), Produto::getNome);
		Map<EstoqueId, Integer> paresNoArquivo = new HashMap<>();

		List<SaldoImportado> validos = new ArrayList<>();
		for (LinhaCsv linha : linhas) {
			CamposDaLinha campos = new CamposDaLinha(linha, erros);
			Loja loja = lojas.buscar(campos, LOJA, "loja");
			Produto produto = produtos.buscar(campos, PRODUTO, "produto");
			Integer quantidade = campos.inteiro(QUANTIDADE, true);
			Integer minimo = campos.inteiro(ESTOQUE_MINIMO, false);

			// "inativo não movimenta" (mesma regra das entradas pela tela)
			if (loja != null && !loja.isAtivo()) {
				campos.erro(LOJA, "A loja \"" + loja.getNome() + "\" está inativa.");
			}
			if (produto != null && !produto.isAtivo()) {
				campos.erro(PRODUTO, "O produto \"" + produto.getNome() + "\" está inativo.");
			}
			if (quantidade != null && quantidade < 0) {
				campos.erro(QUANTIDADE, "A quantidade não pode ser negativa.");
			}
			if (minimo != null && minimo < 0) {
				campos.erro(ESTOQUE_MINIMO, "O estoque mínimo não pode ser negativo.");
			}
			if (quantidade != null && quantidade == 0 && minimo == null) {
				campos.erro(QUANTIDADE, "Quantidade zero e sem estoque mínimo: não há nada para importar.");
			}
			if (campos.temErro()) {
				continue;
			}

			EstoqueId par = new EstoqueId(produto.getId(), loja.getId());
			Integer linhaAnterior = paresNoArquivo.putIfAbsent(par, linha.numero());
			if (linhaAnterior != null) {
				campos.erro(PRODUTO, "Produto e loja repetidos no arquivo (iguais aos da linha " + linhaAnterior + ").");
				continue;
			}
			Optional<Estoque> atual = estoqueRepository.findById(par);
			if (quantidade > 0 && atual.isPresent() && atual.get().getQuantidade() > 0) {
				campos.erro(QUANTIDADE, "O produto já tem saldo " + atual.get().getQuantidade()
						+ " nesta loja. Para corrigir, use o ajuste na tela de estoque.");
				continue;
			}
			validos.add(new SaldoImportado(linha.numero(), produto.getId(), loja.getId(), quantidade, minimo));
		}
		return validos;
	}

	@Override
	public void gravar(List<SaldoImportado> saldos, Importacao importacao) {
		String observacao = "Saldo inicial – importação nº " + importacao.getId();
		for (SaldoImportado s : saldos) {
			ImportadorCsv.naLinha(s.linha(), () -> {
				if (s.quantidade() > 0) {
					Long movimentacaoId = estoqueService.movimentar(s.produtoId(), s.lojaId(), TipoMovimentacao.ENTRADA,
							s.quantidade(), null, observacao).getId();
					rastro.marcar(RastroImportacao.Tabela.MOVIMENTACAO_ESTOQUE, movimentacaoId, importacao);
				}
				if (s.estoqueMinimo() != null) {
					estoqueService.definirMinimo(s.produtoId(), s.lojaId(), s.estoqueMinimo());
				}
			});
		}
	}

}
