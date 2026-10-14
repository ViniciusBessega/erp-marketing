package erp_marketing.backend.slm.service;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import erp_marketing.backend.acesso.repository.UsuarioRepository;
import erp_marketing.backend.configuracao.service.ConfiguracaoService;
import erp_marketing.backend.slm.cliente.FalhaSlmException;
import erp_marketing.backend.slm.cliente.ModeloLinguagem;
import erp_marketing.backend.slm.cliente.PedidoModelo;
import erp_marketing.backend.slm.cliente.RespostaModelo;
import erp_marketing.backend.slm.config.PropriedadesSlm;
import erp_marketing.backend.slm.entity.ContextoSlm;
import erp_marketing.backend.slm.entity.FinalidadeContexto;
import erp_marketing.backend.slm.entity.TipoContexto;
import erp_marketing.backend.slm.repository.ContextoSlmRepository;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/**
 * O envio à SLM, usado pela carga inicial, pelas sugestões e pelo briefing:
 * <ol>
 * <li>grava em contexto_slm exatamente o que vai ser enviado (rastreabilidade);</li>
 * <li>chama o modelo configurado em configuracao.modelo_slm;</li>
 * <li>valida o JSON devolvido; se for recusado, faz UMA nova tentativa dizendo ao modelo o que corrigir;</li>
 * <li>grava a resposta, o erro, a duração e os tokens de entrada de cada tentativa.</li>
 * </ol>
 * Não é @Transactional de propósito: cada linha de contexto_slm é gravada na hora (e fica gravada mesmo que o
 * envio falhe), e nenhuma transação do banco fica aberta enquanto o modelo pensa.
 */
@Service
public class SlmService {

	private static final Logger log = LoggerFactory.getLogger(SlmService.class);
	private static final int TENTATIVAS = 2;
	/** Acima de 90% do num_ctx o Ollama pode ter cortado o início do contexto sem avisar. */
	private static final double LIMITE_ALERTA_CONTEXTO = 0.9;

	/**
	 * Um envio.
	 *
	 * @param longo true na carga inicial: usa o tempo limite longo, que inclui carregar o modelo na memória
	 */
	public record Envio(FinalidadeContexto finalidade, String mensagem, Map<String, Object> esquema,
			LocalDate periodoInicio, LocalDate periodoFim, Long usuarioId, boolean longo) {
	}

	/** Resposta aceita e o envio (contexto_slm) que a produziu. */
	public record Resultado<T>(T resposta, ContextoSlm contexto) {
	}

	private final ModeloLinguagem modelo;
	private final ContextoSlmRepository contextoRepository;
	private final UsuarioRepository usuarioRepository;
	private final ConfiguracaoService configuracaoService;
	private final PropriedadesSlm propriedades;
	private final JsonMapper jsonMapper;

	public SlmService(ModeloLinguagem modelo, ContextoSlmRepository contextoRepository,
			UsuarioRepository usuarioRepository, ConfiguracaoService configuracaoService,
			PropriedadesSlm propriedades, JsonMapper jsonMapper) {
		this.modelo = modelo;
		this.contextoRepository = contextoRepository;
		this.usuarioRepository = usuarioRepository;
		this.configuracaoService = configuracaoService;
		this.propriedades = propriedades;
		this.jsonMapper = jsonMapper;
	}

	/**
	 * Envia e devolve a resposta já convertida para o tipo pedido e aprovada pela função de validação.
	 *
	 * @param validar devolve a lista de problemas da resposta (vazia = aceita)
	 */
	public <T> Resultado<T> enviar(Envio envio, Class<T> tipo, Function<T, List<String>> validar) {
		String nomeModelo = configuracaoService.obter().getModeloSlm();
		String mensagem = envio.mensagem();
		List<String> problemas = List.of();

		for (int tentativa = 1; tentativa <= TENTATIVAS; tentativa++) {
			PedidoModelo pedido = new PedidoModelo(nomeModelo, PromptsSlm.INSTRUCOES, mensagem, envio.esquema(),
					propriedades.temperatura(), propriedades.numCtx(), null, propriedades.keepAlive(),
					envio.longo() ? propriedades.timeoutLongo() : propriedades.timeout());
			ContextoSlm contexto = registrarEnvio(envio, pedido, tentativa);

			RespostaModelo resposta;
			try {
				resposta = modelo.conversar(pedido);
			} catch (FalhaSlmException e) {
				// Falha de comunicação não adianta repetir na hora: registra e avisa o usuário
				contexto.setErro(e.getMessage());
				contextoRepository.save(contexto);
				throw e;
			}

			Interpretacao<T> interpretacao = interpretar(resposta.conteudo(), tipo, validar);
			problemas = interpretacao.problemas();
			contexto.setResposta(resposta.conteudo());
			contexto.setDuracaoMs((int) resposta.duracaoMs());
			contexto.setTokensEntrada(resposta.tokensEntrada());
			contexto.setErro(problemas.isEmpty() ? null : "Resposta recusada: " + String.join("; ", problemas));
			contextoRepository.save(contexto);
			if (alertaContexto(resposta.tokensEntrada(), propriedades.numCtx())) {
				log.warn("Envio {} usou {} tokens de entrada, mais de 90% do num_ctx ({}): o Ollama pode ter "
						+ "cortado o início do contexto.", contexto.getId(), resposta.tokensEntrada(),
						propriedades.numCtx());
			}

			if (problemas.isEmpty()) {
				return new Resultado<>(interpretacao.valor(), contexto);
			}
			log.info("Resposta da SLM recusada na tentativa {}: {}", tentativa, problemas);
			mensagem = PromptsSlm.correcao(envio.mensagem(), problemas);
		}
		throw new FalhaSlmException(HttpStatus.BAD_GATEWAY, "A IA interna devolveu duas respostas fora do "
				+ "formato esperado (" + String.join("; ", problemas) + "). Tente de novo; se continuar, troque "
				+ "o modelo em Configurações.");
	}

	/** Resultado de ler e validar o texto devolvido pelo modelo. */
	public record Interpretacao<T>(T valor, List<String> problemas) {
	}

	/** Converte o texto em JSON para o record e roda a validação. Usado também pela comparação de modelos. */
	public <T> Interpretacao<T> interpretar(String texto, Class<T> tipo, Function<T, List<String>> validar) {
		T valor;
		try {
			valor = jsonMapper.readValue(texto, tipo);
		} catch (JacksonException e) {
			return new Interpretacao<>(null, List.of("a resposta não é um JSON válido no formato pedido"));
		}
		if (valor == null) {
			return new Interpretacao<>(null, List.of("a resposta veio vazia"));
		}
		return new Interpretacao<>(valor, validar.apply(valor));
	}

	/** Lê de volta um JSON gravado (briefing, diagnóstico), sem validar. */
	public <T> T ler(String json, Class<T> tipo) {
		return json == null ? null : jsonMapper.readValue(json, tipo);
	}

	/** Objeto → JSON (para gravar no banco ou montar a mensagem). */
	public String json(Object objeto) {
		return jsonMapper.writeValueAsString(objeto);
	}

	public static boolean alertaContexto(Integer tokensEntrada, int numCtx) {
		return tokensEntrada != null && tokensEntrada > numCtx * LIMITE_ALERTA_CONTEXTO;
	}

	private ContextoSlm registrarEnvio(Envio envio, PedidoModelo pedido, int tentativa) {
		ContextoSlm c = new ContextoSlm();
		// A primeira carga de conhecimento é CARGA_INICIAL; todo o resto é atualização (RF46, RF47)
		c.setTipo(envio.finalidade() == FinalidadeContexto.CARGA_INICIAL ? TipoContexto.CARGA_INICIAL
				: TipoContexto.ATUALIZACAO);
		c.setFinalidade(envio.finalidade());
		c.setTentativa((short) tentativa);
		if (envio.usuarioId() != null) {
			c.setUsuario(usuarioRepository.getReferenceById(envio.usuarioId()));
		}
		c.setModeloSlm(pedido.modelo());
		c.setTemperatura(pedido.temperatura());
		c.setNumCtx(pedido.numCtx());
		c.setPeriodoInicio(envio.periodoInicio());
		c.setPeriodoFim(envio.periodoFim());
		c.setConteudo(json(pedido.corpoOllama()));
		return contextoRepository.save(c);
	}

}
