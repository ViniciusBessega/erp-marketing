package erp_marketing.backend.importacao.service.importador;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

import org.springframework.stereotype.Component;

import erp_marketing.backend.acesso.entity.Usuario;
import erp_marketing.backend.catalogo.entity.Produto;
import erp_marketing.backend.catalogo.repository.ProdutoRepository;
import erp_marketing.backend.cliente.entity.Cliente;
import erp_marketing.backend.cliente.repository.ClienteRepository;
import erp_marketing.backend.comum.seguranca.UsuarioLogado;
import erp_marketing.backend.importacao.entity.Importacao;
import erp_marketing.backend.importacao.entity.TipoImportacao;
import erp_marketing.backend.importacao.service.CamposDaLinha;
import erp_marketing.backend.importacao.service.ConversorCampos;
import erp_marketing.backend.importacao.service.ErrosImportacao;
import erp_marketing.backend.importacao.service.ImportadorCsv;
import erp_marketing.backend.importacao.service.IndicePorNome;
import erp_marketing.backend.importacao.service.LinhaCsv;
import erp_marketing.backend.importacao.service.RastroImportacao;
import erp_marketing.backend.loja.entity.Loja;
import erp_marketing.backend.loja.entity.PlataformaOnline;
import erp_marketing.backend.loja.repository.LojaRepository;
import erp_marketing.backend.venda.dto.ItemVendaRequest;
import erp_marketing.backend.venda.entity.CanalVenda;
import erp_marketing.backend.venda.entity.FormaPagamento;
import erp_marketing.backend.venda.entity.ItemVenda;
import erp_marketing.backend.venda.entity.Venda;
import erp_marketing.backend.venda.repository.VendaRepository;
import erp_marketing.backend.venda.service.CalculadoraVenda;
import jakarta.persistence.EntityManager;

/**
 * Importa vendas antigas (RF35), que alimentam as análises. Cada linha do arquivo é um item; as linhas
 * seguidas com o mesmo codigo_venda formam uma venda e repetem os dados de cabeçalho (data, loja, canal...).
 * <ul>
 * <li>São histórico: <b>não baixam o estoque</b> (o saldo atual vem da importação de estoque) e por isso
 * não passam pela RN18. Aceitam produto e loja hoje inativos.</li>
 * <li>O código vai para venda.codigo_importacao: a mesma venda não é importada duas vezes (V4).</li>
 * <li>Valem as demais regras da venda: canal × tipo da loja (RN16), plataforma da loja, desconto
 * até o valor da linha e total calculado no back (RF32).</li>
 * </ul>
 */
@Component
public class ImportadorVendas implements ImportadorCsv<ImportadorVendas.VendaImportada> {

	static final String CODIGO = "codigo_venda";
	static final String DATA_HORA = "data_hora";
	static final String LOJA = "loja";
	static final String CANAL = "canal";
	static final String PLATAFORMA = "plataforma";
	static final String FORMA_PAGAMENTO = "forma_pagamento";
	static final String CLIENTE = "cliente_documento";
	static final String PRODUTO = "produto";
	static final String QUANTIDADE = "quantidade";
	static final String PRECO_UNITARIO = "preco_unitario";
	static final String DESCONTO = "desconto";

	private static final Map<String, CanalVenda> APELIDOS_CANAL = Map.of("LOJA", CanalVenda.BALCAO,
			"LOJA_FISICA", CanalVenda.BALCAO, "PRESENCIAL", CanalVenda.BALCAO, "INTERNET", CanalVenda.ONLINE,
			"SITE", CanalVenda.ONLINE);

	private static final Map<String, FormaPagamento> APELIDOS_PAGAMENTO = Map.of(
			"CARTAO_DE_CREDITO", FormaPagamento.CREDITO, "CARTAO_CREDITO", FormaPagamento.CREDITO,
			"CARTAO_DE_DEBITO", FormaPagamento.DEBITO, "CARTAO_DEBITO", FormaPagamento.DEBITO,
			"ESPECIE", FormaPagamento.DINHEIRO);

	public record ItemImportado(Long produtoId, int quantidade, BigDecimal precoUnitario, BigDecimal desconto) {
	}

	/** Venda validada. linha = primeira linha da venda no arquivo. */
	public record VendaImportada(int linha, String codigo, LocalDateTime dataHora, Long lojaId, CanalVenda canal,
			Long plataformaId, FormaPagamento formaPagamento, Long clienteId, List<ItemImportado> itens) {
	}

	/** Dados de cabeçalho lidos de uma linha; todas as linhas da mesma venda precisam ter os mesmos. */
	private record Cabecalho(LocalDateTime dataHora, Loja loja, CanalVenda canal, Long plataformaId,
			FormaPagamento formaPagamento, Long clienteId) {
	}

	/** Venda sendo montada durante a validação, à medida que as linhas dela são lidas. */
	private static final class VendaEmMontagem {
		final String codigo;
		final int primeiraLinha;
		final Cabecalho cabecalho;
		final List<Integer> linhas = new ArrayList<>();
		final List<ItemImportado> itens = new ArrayList<>();
		final Map<Long, Integer> linhaDoProduto = new HashMap<>();

		VendaEmMontagem(String codigo, int primeiraLinha, Cabecalho cabecalho) {
			this.codigo = codigo;
			this.primeiraLinha = primeiraLinha;
			this.cabecalho = cabecalho;
		}
	}

	private final LojaRepository lojaRepository;
	private final ProdutoRepository produtoRepository;
	private final ClienteRepository clienteRepository;
	private final VendaRepository vendaRepository;
	private final EntityManager entityManager;
	private final RastroImportacao rastro;

	public ImportadorVendas(LojaRepository lojaRepository, ProdutoRepository produtoRepository,
			ClienteRepository clienteRepository, VendaRepository vendaRepository, EntityManager entityManager,
			RastroImportacao rastro) {
		this.lojaRepository = lojaRepository;
		this.produtoRepository = produtoRepository;
		this.clienteRepository = clienteRepository;
		this.vendaRepository = vendaRepository;
		this.entityManager = entityManager;
		this.rastro = rastro;
	}

	@Override
	public TipoImportacao tipo() {
		return TipoImportacao.VENDAS;
	}

	@Override
	public List<String> colunas() {
		return List.of(CODIGO, DATA_HORA, LOJA, CANAL, PLATAFORMA, FORMA_PAGAMENTO, CLIENTE, PRODUTO, QUANTIDADE,
				PRECO_UNITARIO, DESCONTO);
	}

	@Override
	public List<String> obrigatorias() {
		return List.of(CODIGO, DATA_HORA, LOJA, CANAL, FORMA_PAGAMENTO, PRODUTO, QUANTIDADE, PRECO_UNITARIO);
	}

	@Override
	public List<String> exemplo() {
		return List.of("V-0001", "05/09/2026 14:30", "Loja Centro", "BALCAO", "", "PIX", "529.982.247-25",
				"Vestido floral", "1", "149,90", "0,00");
	}

	@Override
	public List<VendaImportada> validar(List<LinhaCsv> linhas, ErrosImportacao erros) {
		IndicePorNome<Loja> lojas = new IndicePorNome<>(lojaRepository.findAll(), Loja::getNome);
		IndicePorNome<Produto> produtos = new IndicePorNome<>(produtoRepository.findAll(), Produto::getNome);
		Set<String> jaImportados = codigosJaImportados(linhas);
		Map<String, Optional<Long>> clientes = new HashMap<>(); // documento → id (cache das consultas)
		Map<String, Integer> primeiraLinhaDoCodigo = new HashMap<>();

		List<VendaImportada> validas = new ArrayList<>();
		VendaEmMontagem atual = null;
		for (LinhaCsv linha : linhas) {
			CamposDaLinha campos = new CamposDaLinha(linha, erros);
			String codigo = campos.texto(CODIGO, true, 60);
			Cabecalho cabecalho = lerCabecalho(campos, lojas, clientes);
			ItemImportado item = lerItem(campos, produtos);
			if (codigo == null) {
				continue;
			}

			if (atual != null && atual.codigo.equals(codigo)) {
				// mais um item da venda atual. Se a linha já tem erro, a comparação só repetiria o problema.
				if (!campos.temErro()) {
					compararCabecalho(campos, atual, cabecalho);
				}
			} else {
				// começa outra venda: fecha a anterior
				fechar(atual, erros, validas);
				atual = null;
				Integer usado = primeiraLinhaDoCodigo.putIfAbsent(codigo, linha.numero());
				if (usado != null) {
					campos.erro(CODIGO, "O código \"" + codigo + "\" já foi usado na linha " + usado + ". As linhas "
							+ "da mesma venda precisam ficar juntas, uma embaixo da outra; vendas diferentes "
							+ "precisam de códigos diferentes.");
					continue;
				}
				if (jaImportados.contains(codigo)) {
					campos.erro(CODIGO, "A venda com o código \"" + codigo + "\" já foi importada.");
				}
				atual = new VendaEmMontagem(codigo, linha.numero(), cabecalho);
			}

			atual.linhas.add(linha.numero());
			if (item != null) {
				Integer outraLinha = atual.linhaDoProduto.putIfAbsent(item.produtoId(), linha.numero());
				if (outraLinha != null) {
					campos.erro(PRODUTO, "O produto já aparece nesta venda na linha " + outraLinha
							+ ". Junte as quantidades num item só.");
				} else {
					atual.itens.add(item);
				}
			}
		}
		fechar(atual, erros, validas);
		return validas;
	}

	@Override
	public void gravar(List<VendaImportada> vendas, Importacao importacao) {
		Usuario usuario = entityManager.getReference(Usuario.class, UsuarioLogado.id());
		for (VendaImportada v : vendas) {
			ImportadorCsv.naLinha(v.linha(), () -> {
				Venda venda = new Venda();
				venda.setCodigoImportacao(v.codigo());
				venda.setDataHora(v.dataHora());
				venda.setLoja(entityManager.getReference(Loja.class, v.lojaId()));
				venda.setCanal(v.canal());
				venda.setPlataformaOnline(
						v.plataformaId() == null ? null : entityManager.getReference(PlataformaOnline.class, v.plataformaId()));
				venda.setFormaPagamento(v.formaPagamento());
				venda.setCliente(v.clienteId() == null ? null : entityManager.getReference(Cliente.class, v.clienteId()));
				venda.setUsuario(usuario);

				List<ItemVendaRequest> calculo = new ArrayList<>();
				for (ItemImportado i : v.itens()) {
					ItemVenda item = new ItemVenda();
					item.setProduto(entityManager.getReference(Produto.class, i.produtoId()));
					item.setQuantidade(i.quantidade());
					item.setPrecoUnitario(i.precoUnitario());
					item.setDesconto(i.desconto());
					venda.adicionarItem(item);
					calculo.add(new ItemVendaRequest(i.produtoId(), i.quantidade(), i.precoUnitario(), i.desconto()));
				}
				venda.setTotal(CalculadoraVenda.total(calculo)); // RF32
				vendaRepository.save(venda);
				rastro.marcar(RastroImportacao.Tabela.VENDA, venda.getId(), importacao);
			});
		}
	}

	/** Dados de cabeçalho da linha, com as regras da venda: data não futura, canal × loja (RN16), plataforma. */
	private Cabecalho lerCabecalho(CamposDaLinha campos, IndicePorNome<Loja> lojas,
			Map<String, Optional<Long>> clientes) {
		LocalDateTime dataHora = campos.dataHora(DATA_HORA, true);
		Loja loja = lojas.buscar(campos, LOJA, "loja");
		CanalVenda canal = campos.opcao(CANAL, true, CanalVenda.class, APELIDOS_CANAL);
		String plataforma = campos.texto(PLATAFORMA, false, 80);
		FormaPagamento forma = campos.opcao(FORMA_PAGAMENTO, true, FormaPagamento.class, APELIDOS_PAGAMENTO);
		String documento = campos.texto(CLIENTE, false, 20);

		if (dataHora != null && dataHora.isAfter(LocalDateTime.now())) {
			campos.erro(DATA_HORA, "A data da venda não pode ser futura.");
		}
		if (loja != null && canal != null && !canal.permitidoEm(loja.getTipo())) {
			campos.erro(CANAL, canal == CanalVenda.BALCAO
					? "A loja \"" + loja.getNome() + "\" é só online: use o canal ONLINE."
					: "A loja \"" + loja.getNome() + "\" é só física: use o canal BALCAO.");
		}
		Long plataformaId = plataforma(campos, loja, canal, plataforma);
		Long clienteId = null;
		if (documento != null) {
			String doc = ConversorCampos.documento(documento);
			Optional<Long> encontrado = clientes.computeIfAbsent(doc,
					d -> clienteRepository.findFirstByCpfOrCnpj(d, d).map(Cliente::getId));
			if (encontrado.isEmpty()) {
				campos.erro(CLIENTE, "Nenhum cliente com o CPF/CNPJ \"" + documento
						+ "\". Importe os clientes antes ou deixe vazio para venda anônima.");
			} else {
				clienteId = encontrado.get();
			}
		}
		return new Cabecalho(dataHora, loja, canal, plataformaId, forma, clienteId);
	}

	/** Venda online precisa de uma plataforma da própria loja; no balcão, a coluna fica vazia. */
	private static Long plataforma(CamposDaLinha campos, Loja loja, CanalVenda canal, String nome) {
		if (canal == CanalVenda.BALCAO && nome != null) {
			campos.erro(PLATAFORMA, "Venda no balcão não tem plataforma. Deixe a coluna vazia.");
			return null;
		}
		if (canal != CanalVenda.ONLINE || loja == null || !canal.permitidoEm(loja.getTipo())) {
			return null; // canal incompatível com a loja já foi acusado; a plataforma não importa
		}
		if (nome == null) {
			campos.erro(PLATAFORMA, "Venda online precisa da plataforma, ex.: Mercado Livre.");
			return null;
		}
		String procurado = ConversorCampos.normalizar(nome);
		Optional<PlataformaOnline> encontrada = loja.getPlataformas().stream()
				.filter(p -> ConversorCampos.normalizar(p.getNome()).equals(procurado))
				.findFirst();
		if (encontrada.isEmpty()) {
			campos.erro(PLATAFORMA, "A loja \"" + loja.getNome() + "\" não tem a plataforma \"" + nome + "\".");
			return null;
		}
		return encontrada.get().getId();
	}

	private static ItemImportado lerItem(CamposDaLinha campos, IndicePorNome<Produto> produtos) {
		Produto produto = produtos.buscar(campos, PRODUTO, "produto");
		Integer quantidade = campos.inteiro(QUANTIDADE, true);
		BigDecimal preco = campos.decimal(PRECO_UNITARIO, true);
		BigDecimal desconto = campos.decimal(DESCONTO, false);
		if (desconto == null) {
			desconto = BigDecimal.ZERO;
		}
		if (quantidade != null && quantidade <= 0) {
			campos.erro(QUANTIDADE, "A quantidade deve ser maior que zero.");
		}
		if (preco != null && preco.signum() < 0) {
			campos.erro(PRECO_UNITARIO, "O preço unitário não pode ser negativo.");
		}
		if (desconto.signum() < 0) {
			campos.erro(DESCONTO, "O desconto não pode ser negativo.");
		}
		if (produto == null || quantidade == null || quantidade <= 0 || preco == null || preco.signum() < 0) {
			return null;
		}
		if (!CalculadoraVenda.descontoValido(quantidade, preco, desconto)) {
			campos.erro(DESCONTO, "O desconto é maior que o valor da linha (quantidade × preço).");
			return null;
		}
		return new ItemImportado(produto.getId(), quantidade, preco, desconto);
	}

	/** Linha seguinte da mesma venda: o cabeçalho precisa ser igual ao da primeira linha. */
	private static void compararCabecalho(CamposDaLinha campos, VendaEmMontagem venda, Cabecalho outro) {
		Cabecalho primeiro = venda.cabecalho;
		String sufixo = " está diferente da linha " + venda.primeiraLinha + ", onde começa a venda \"" + venda.codigo
				+ "\". As linhas da mesma venda precisam repetir os mesmos dados.";
		if (!Objects.equals(primeiro.dataHora(), outro.dataHora())) {
			campos.erro(DATA_HORA, "A data e hora" + sufixo);
		}
		if (!Objects.equals(primeiro.loja(), outro.loja())) {
			campos.erro(LOJA, "A loja" + sufixo);
		}
		if (!Objects.equals(primeiro.canal(), outro.canal())) {
			campos.erro(CANAL, "O canal" + sufixo);
		}
		if (!Objects.equals(primeiro.plataformaId(), outro.plataformaId())) {
			campos.erro(PLATAFORMA, "A plataforma" + sufixo);
		}
		if (!Objects.equals(primeiro.formaPagamento(), outro.formaPagamento())) {
			campos.erro(FORMA_PAGAMENTO, "A forma de pagamento" + sufixo);
		}
		if (!Objects.equals(primeiro.clienteId(), outro.clienteId())) {
			campos.erro(CLIENTE, "O cliente" + sufixo);
		}
	}

	/** Terminou de ler a venda: entra na lista só se nenhuma das linhas dela teve erro. */
	private static void fechar(VendaEmMontagem venda, ErrosImportacao erros, List<VendaImportada> validas) {
		if (venda == null || venda.linhas.stream().anyMatch(erros::temErro)) {
			return;
		}
		Cabecalho c = venda.cabecalho;
		validas.add(new VendaImportada(venda.primeiraLinha, venda.codigo, c.dataHora(), c.loja().getId(), c.canal(),
				c.plataformaId(), c.formaPagamento(), c.clienteId(), List.copyOf(venda.itens)));
	}

	/** Consulta em lotes de 1000, para não passar do limite de parâmetros do PostgreSQL. */
	private Set<String> codigosJaImportados(List<LinhaCsv> linhas) {
		List<String> codigos = linhas.stream().map(l -> l.valor(CODIGO)).filter(Objects::nonNull).distinct().toList();
		Set<String> encontrados = new HashSet<>();
		for (int i = 0; i < codigos.size(); i += 1000) {
			encontrados.addAll(vendaRepository.codigosJaImportados(codigos.subList(i, Math.min(i + 1000, codigos.size()))));
		}
		return encontrados;
	}

}
