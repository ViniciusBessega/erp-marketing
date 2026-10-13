package erp_marketing.backend.importacao.service.importador;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Component;

import erp_marketing.backend.cliente.dto.ClienteRequest;
import erp_marketing.backend.cliente.entity.Genero;
import erp_marketing.backend.cliente.entity.TipoPessoa;
import erp_marketing.backend.cliente.repository.ClienteRepository;
import erp_marketing.backend.cliente.service.ClienteService;
import erp_marketing.backend.cliente.service.ConsentimentoService;
import erp_marketing.backend.cliente.service.ValidadorCnpj;
import erp_marketing.backend.cliente.service.ValidadorCpf;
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
 * Importa clientes pessoa física ou empresa (RF27). Se a coluna consentimento_lgpd_em vier preenchida,
 * registra também o aceite LGPD nessa data (RF28): quem importa declara que o aceite existe.
 */
@Component
public class ImportadorClientes implements ImportadorCsv<ImportadorClientes.ClienteImportado> {

	static final String TIPO_PESSOA = "tipo_pessoa";
	static final String NOME = "nome";
	static final String CPF = "cpf";
	static final String CNPJ = "cnpj";
	static final String INSCRICAO_ESTADUAL = "inscricao_estadual";
	static final String NOME_FANTASIA = "nome_fantasia";
	static final String EMAIL = "email";
	static final String TELEFONE = "telefone";
	static final String DATA_NASCIMENTO = "data_nascimento";
	static final String GENERO = "genero";
	static final String CIDADE = "cidade";
	static final String UF = "uf";
	static final String PAIS = "pais";
	static final String CONSENTIMENTO = "consentimento_lgpd_em";

	private static final Map<String, TipoPessoa> APELIDOS_TIPO = Map.of("F", TipoPessoa.FISICA,
			"PF", TipoPessoa.FISICA, "PESSOA_FISICA", TipoPessoa.FISICA, "J", TipoPessoa.JURIDICA,
			"PJ", TipoPessoa.JURIDICA, "PESSOA_JURIDICA", TipoPessoa.JURIDICA, "EMPRESA", TipoPessoa.JURIDICA);

	private static final Map<String, Genero> APELIDOS_GENERO = Map.of("F", Genero.FEMININO,
			"M", Genero.MASCULINO, "PREFIRO_NAO_INFORMAR", Genero.NAO_INFORMADO,
			"NAO_INFORMAR", Genero.NAO_INFORMADO);

	private static final Map<String, String> COLUNA_DO_CAMPO = Map.ofEntries(Map.entry("tipoPessoa", TIPO_PESSOA),
			Map.entry("nome", NOME), Map.entry("cpf", CPF), Map.entry("cnpj", CNPJ),
			Map.entry("inscricaoEstadual", INSCRICAO_ESTADUAL), Map.entry("nomeFantasia", NOME_FANTASIA),
			Map.entry("email", EMAIL), Map.entry("telefone", TELEFONE), Map.entry("dataNascimento", DATA_NASCIMENTO),
			Map.entry("genero", GENERO), Map.entry("cidade", CIDADE), Map.entry("uf", UF), Map.entry("pais", PAIS));

	/** Linha validada: o cadastro e, se houver, a data do aceite LGPD. */
	public record ClienteImportado(int linha, ClienteRequest request, LocalDate consentimentoEm) {
	}

	private final ClienteRepository clienteRepository;
	private final ClienteService clienteService;
	private final ConsentimentoService consentimentoService;
	private final Validator validator;
	private final RastroImportacao rastro;

	public ImportadorClientes(ClienteRepository clienteRepository, ClienteService clienteService,
			ConsentimentoService consentimentoService, Validator validator, RastroImportacao rastro) {
		this.clienteRepository = clienteRepository;
		this.clienteService = clienteService;
		this.consentimentoService = consentimentoService;
		this.validator = validator;
		this.rastro = rastro;
	}

	@Override
	public TipoImportacao tipo() {
		return TipoImportacao.CLIENTES;
	}

	@Override
	public List<String> colunas() {
		return List.of(TIPO_PESSOA, NOME, CPF, CNPJ, INSCRICAO_ESTADUAL, NOME_FANTASIA, EMAIL, TELEFONE,
				DATA_NASCIMENTO, GENERO, CIDADE, UF, PAIS, CONSENTIMENTO);
	}

	@Override
	public List<String> obrigatorias() {
		return List.of(NOME);
	}

	@Override
	public List<String> exemplo() {
		return List.of("FISICA", "Maria da Silva", "529.982.247-25", "", "", "", "maria@exemplo.com",
				"(51) 99999-0000", "15/03/1990", "FEMININO", "Porto Alegre", "RS", "Brasil", "10/01/2026");
	}

	@Override
	public List<ClienteImportado> validar(List<LinhaCsv> linhas, ErrosImportacao erros) {
		Map<String, Integer> documentosNoArquivo = new HashMap<>(); // CPF ou CNPJ → linha em que apareceu

		List<ClienteImportado> validos = new ArrayList<>();
		for (LinhaCsv linha : linhas) {
			CamposDaLinha campos = new CamposDaLinha(linha, erros);
			TipoPessoa tipo = campos.opcao(TIPO_PESSOA, false, TipoPessoa.class, APELIDOS_TIPO);
			if (tipo == null) {
				tipo = TipoPessoa.FISICA;
			}
			String nome = campos.texto(NOME, true, 150);
			String cpf = campos.texto(CPF, false, 20);
			String cnpj = campos.texto(CNPJ, false, 20);
			String inscricaoEstadual = campos.texto(INSCRICAO_ESTADUAL, false, 20);
			String nomeFantasia = campos.texto(NOME_FANTASIA, false, 150);
			String email = campos.texto(EMAIL, false, 150);
			String telefone = campos.texto(TELEFONE, false, 20);
			LocalDate nascimento = campos.data(DATA_NASCIMENTO, false);
			Genero genero = campos.opcao(GENERO, false, Genero.class, APELIDOS_GENERO);
			String cidade = campos.texto(CIDADE, false, 100);
			String uf = campos.texto(UF, false, 2);
			String pais = campos.texto(PAIS, false, 60);
			LocalDate consentimento = campos.data(CONSENTIMENTO, false);

			if (tipo == TipoPessoa.FISICA) {
				naoSeAplica(campos, "pessoa física", CNPJ, cnpj, INSCRICAO_ESTADUAL, inscricaoEstadual,
						NOME_FANTASIA, nomeFantasia);
				if (cpf != null) {
					cpf = documento(campos, CPF, cpf, ValidadorCpf.valido(ConversorCampos.documento(cpf)),
							clienteRepository::existsByCpf, documentosNoArquivo);
				}
			} else {
				naoSeAplica(campos, "empresa", CPF, cpf, DATA_NASCIMENTO, nascimento, GENERO, genero,
						CONSENTIMENTO, consentimento);
				if (cnpj == null) {
					campos.erro(CNPJ, "Empresa precisa do CNPJ.");
				} else {
					cnpj = documento(campos, CNPJ, cnpj, ValidadorCnpj.valido(ConversorCampos.documento(cnpj)),
							clienteRepository::existsByCnpj, documentosNoArquivo);
				}
			}
			if (uf != null && !uf.matches("[A-Za-z]{2}")) {
				campos.erro(UF, "Informe a UF com 2 letras, ex.: RS.");
			}
			if (consentimento != null && consentimento.isAfter(LocalDate.now())) {
				campos.erro(CONSENTIMENTO, "A data do consentimento não pode ser futura.");
			}
			if (campos.temErro()) {
				continue;
			}

			ClienteRequest request = new ClienteRequest(tipo, nome, cpf, cnpj, inscricaoEstadual, nomeFantasia,
					email, telefone, nascimento, genero, cidade, uf, pais);
			erros.adicionarViolacoes(linha.numero(), validator.validate(request), COLUNA_DO_CAMPO);
			if (!campos.temErro()) {
				validos.add(new ClienteImportado(linha.numero(), request, consentimento));
			}
		}
		return validos;
	}

	@Override
	public void gravar(List<ClienteImportado> clientes, Importacao importacao) {
		for (ClienteImportado c : clientes) {
			ImportadorCsv.naLinha(c.linha(), () -> {
				Long id = clienteService.criar(c.request()).id();
				rastro.marcar(RastroImportacao.Tabela.CLIENTE, id, importacao);
				if (c.consentimentoEm() != null) {
					consentimentoService.registrarAceite(id, c.consentimentoEm().atStartOfDay());
				}
			});
		}
	}

	/**
	 * CPF ou CNPJ: dígitos verificadores válidos, sem cliente no banco e sem repetir no arquivo.
	 * Devolve o documento sem pontuação, ou null se houver erro.
	 */
	private static String documento(CamposDaLinha campos, String coluna, String informado, boolean valido,
			java.util.function.Predicate<String> existeNoBanco, Map<String, Integer> noArquivo) {
		String documento = ConversorCampos.documento(informado);
		String nome = coluna.toUpperCase();
		if (!valido) {
			campos.erro(coluna, nome + " inválido. Confira os números digitados.");
			return null;
		}
		if (existeNoBanco.test(documento)) {
			campos.erro(coluna, "Já existe um cliente com este " + nome + ".");
			return null;
		}
		Integer linhaAnterior = noArquivo.putIfAbsent(documento, campos.numero());
		if (linhaAnterior != null) {
			campos.erro(coluna, nome + " repetido no arquivo (igual ao da linha " + linhaAnterior + ").");
			return null;
		}
		return documento;
	}

	/** Pares coluna/valor que precisam estar vazios para este tipo de cliente. */
	private static void naoSeAplica(CamposDaLinha campos, String tipo, Object... colunaEValor) {
		for (int i = 0; i < colunaEValor.length; i += 2) {
			if (colunaEValor[i + 1] != null) {
				campos.erro((String) colunaEValor[i], "Este campo não se aplica a " + tipo + ". Deixe-o vazio.");
			}
		}
	}

}
